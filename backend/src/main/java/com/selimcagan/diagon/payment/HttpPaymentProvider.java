package com.selimcagan.diagon.payment;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.net.http.HttpClient;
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
        Supplier<ChargeResult> call = () -> send(command);
        Supplier<ChargeResult> protectedCall =
                Retry.decorateSupplier(retry, CircuitBreaker.decorateSupplier(circuitBreaker, call));
        try {
            return protectedCall.get();
        } catch (CallNotPermittedException ex) {
            // Devre açık: sağlayıcı son çağrılarda çok hata verdi, bir süre istek gönderilmiyor.
            throw new PaymentProviderException("Ödeme sağlayıcısı geçici olarak kapalı (devre açık)", false, ex);
        }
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
            throw new PaymentProviderException("Ödeme sağlayıcısından cevap alınamadı: " + command.paymentId(),
                    true, ex);
        }

        if (response == null || response.status() == null) {
            throw new PaymentProviderException("Ödeme sağlayıcısı boş cevap döndü: " + command.paymentId(), false);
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
