package com.selimcagan.diagon.payment;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.net.http.HttpClient;

/**
 * PaymentProvider'ın HTTP ile çalışan hali; yerelde payment-simulator servisine istek atar.
 * Her istekte ödeme kimliği Idempotency-Key başlığıyla gider: aynı deneme tekrar gönderilirse
 * sağlayıcı yeni çekim yapmaz, ilk cevabı döner.
 */
@Component
@EnableConfigurationProperties(PaymentProperties.class)
public class HttpPaymentProvider implements PaymentProvider {

    static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

    private final RestClient restClient;

    public HttpPaymentProvider(PaymentProperties properties) {
        // Sağlayıcı cevap vermezse istek süre sınırında kesilir, kullanıcı sonsuza kadar beklemez.
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());

        this.restClient = RestClient.builder()
                .baseUrl(properties.providerUrl())
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public ChargeResult charge(ChargeCommand command) {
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
        } catch (RestClientException ex) {
            // Zaman aşımı, bağlantı hatası, 4xx ya da 5xx: kesin bir cevap yok.
            throw new PaymentProviderException("Ödeme sağlayıcısından cevap alınamadı: " + command.paymentId(), ex);
        }

        if (response == null || response.status() == null) {
            throw new PaymentProviderException("Ödeme sağlayıcısı boş cevap döndü: " + command.paymentId());
        }
        return switch (response.status()) {
            case "APPROVED" -> ChargeResult.approved(response.paymentId());
            case "DECLINED" -> ChargeResult.declined(response.paymentId(), response.declineReason());
            default -> throw new PaymentProviderException(
                    "Ödeme sağlayıcısı bilinmeyen durum döndü: " + response.status());
        };
    }

    record ProviderChargeRequest(String reference, BigDecimal amount, String currency, String cardNumber) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ProviderChargeResponse(String paymentId, String status, String declineReason) {
    }
}
