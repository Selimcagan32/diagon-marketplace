package com.selimcagan.diagon.payment;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.net.ConnectException;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/**
 * PaymentProvider'ın HTTP ile çalışan hali; yerelde payment-simulator servisine istek atar.
 *
 * Her istekte ödeme kimliği Idempotency-Key başlığıyla gider: aynı deneme tekrar gönderilirse
 * sağlayıcı yeni çekim yapmaz, ilk cevabı döner. Bu yüzden zaman aşımında güvenle tekrar denenir.
 *
 * Çağrı iki katmanla sarılır: dışta retry, içte devre kesici. Her deneme devre kesicide ayrı sayılır;
 * devre açıksa istek hiç gönderilmez ve tekrar da denenmez.
 */
@Component
@EnableConfigurationProperties(PaymentProperties.class)
public class HttpPaymentProvider implements PaymentProvider {

    static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

    private final RestClient restClient;
    private final Retry retry;
    private final CircuitBreaker circuitBreaker;

    public HttpPaymentProvider(PaymentProperties properties, Retry retry, CircuitBreaker circuitBreaker,
                               ObservationRegistry observationRegistry) {
        this.retry = retry;
        this.circuitBreaker = circuitBreaker;

        // Sağlayıcı cevap vermezse istek süre sınırında kesilir, kullanıcı sonsuza kadar beklemez.
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());

        // Her istek izde ayrı bir adım (span) olur ve iz kimliği "traceparent" başlığıyla sağlayıcıya gider.
        this.restClient = RestClient.builder()
                .baseUrl(properties.providerUrl())
                .requestFactory(requestFactory)
                .observationRegistry(observationRegistry)
                .build();
    }

    @Override
    public ChargeResult charge(ChargeCommand command) {
        // Denemelerden biri bile sağlayıcıya ulaşmış olabilirse sonuç belirsizdir.
        AtomicBoolean maybeReceived = new AtomicBoolean();
        Supplier<ChargeResult> call = () -> {
            try {
                return send(command);
            } catch (PaymentNotSentException ex) {
                throw ex;
            } catch (PaymentProviderException ex) {
                maybeReceived.set(true);
                throw ex;
            }
        };
        Supplier<ChargeResult> protectedCall =
                Retry.decorateSupplier(retry, CircuitBreaker.decorateSupplier(circuitBreaker, call));
        try {
            return protectedCall.get();
        } catch (CallNotPermittedException ex) {
            // Devre açık: sağlayıcı son çağrılarda çok hata verdi, bir süre istek gönderilmiyor.
            throw notCompleted("Ödeme sağlayıcısı geçici olarak kapalı (devre açık)", false, ex, maybeReceived.get());
        } catch (PaymentNotSentException ex) {
            throw notCompleted(ex.getMessage(), ex.isRetryable(), ex, maybeReceived.get());
        }
    }

    private static PaymentProviderException notCompleted(String message, boolean retryable, Throwable cause,
                                                         boolean maybeReceived) {
        return maybeReceived
                ? new PaymentProviderException(message, retryable, cause)
                : new PaymentNotSentException(message, retryable, cause);
    }

    /** Retry yoktur: sorgu zaten düzenli aralıklarla tekrarlanır (PaymentReconciliationJob). */
    @Override
    public Optional<ChargeResult> findCharge(UUID paymentId) {
        try {
            return circuitBreaker.executeSupplier(() -> query(paymentId));
        } catch (CallNotPermittedException ex) {
            throw new PaymentProviderException("Ödeme sağlayıcısı geçici olarak kapalı (devre açık)", false, ex);
        }
    }

    private Optional<ChargeResult> query(UUID paymentId) {
        ResponseEntity<ProviderChargeResponse> response;
        try {
            response = restClient.get()
                    .uri("/api/v1/charges/{key}", paymentId)
                    .retrieve()
                    .toEntity(ProviderChargeResponse.class);
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        } catch (HttpClientErrorException ex) {
            throw new PaymentProviderException("Ödeme sağlayıcısı sorguyu reddetti: " + ex.getStatusCode(), false, ex);
        } catch (RestClientException ex) {
            throw new PaymentProviderException("Ödeme sağlayıcısından cevap alınamadı: " + paymentId, true, ex);
        }
        if (response.getStatusCode().isSameCodeAs(HttpStatus.ACCEPTED)) {
            throw new PaymentProviderException("Ödeme sağlayıcıda hâlâ işleniyor: " + paymentId, false);
        }
        return Optional.of(toResult(response.getBody(), paymentId));
    }

    /** Tek bir HTTP isteği. */
    private ChargeResult send(ChargeCommand command) {
        ProviderChargeResponse response;
        try {
            response = restClient.post()
                    .uri("/api/v1/charges")
                    .header(IDEMPOTENCY_KEY_HEADER, command.paymentId().toString())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new ProviderChargeRequest(command.reference(), command.amount(), command.currency(),
                            command.cardNumber()))
                    .retrieve()
                    .body(ProviderChargeResponse.class);
        } catch (HttpClientErrorException ex) {
            // 4xx: istek hatalı; tekrar göndermek sonucu değiştirmez.
            throw new PaymentProviderException("Ödeme sağlayıcısı isteği reddetti: " + ex.getStatusCode(), false, ex);
        } catch (RestClientException ex) {
            // Zaman aşımı, bağlantı hatası ya da 5xx: geçici olabilir, tekrar denenir.
            if (isConnectFailure(ex)) {
                throw new PaymentNotSentException("Ödeme sağlayıcısına bağlanılamadı: " + command.paymentId(),
                        true, ex);
            }
            throw new PaymentProviderException("Ödeme sağlayıcısından cevap alınamadı: " + command.paymentId(),
                    true, ex);
        }

        return toResult(response, command.paymentId());
    }

    /** Bağlantı hiç kurulamadıysa istek gönderilmemiştir. */
    private static boolean isConnectFailure(Throwable ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConnectException || cause instanceof HttpConnectTimeoutException) {
                return true;
            }
        }
        return false;
    }

    private static ChargeResult toResult(ProviderChargeResponse response, UUID paymentId) {
        if (response == null || response.status() == null) {
            throw new PaymentProviderException("Ödeme sağlayıcısı boş cevap döndü: " + paymentId, false);
        }
        return switch (response.status()) {
            case "APPROVED" -> ChargeResult.approved(response.paymentId());
            case "DECLINED" -> ChargeResult.declined(response.paymentId(), response.declineReason());
            default -> throw new PaymentProviderException(
                    "Ödeme sağlayıcısı bilinmeyen durum döndü: " + response.status(), false);
        };
    }

    record ProviderChargeRequest(String reference, BigDecimal amount, String currency, String cardNumber) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ProviderChargeResponse(String paymentId, String status, String declineReason) {
    }
}
