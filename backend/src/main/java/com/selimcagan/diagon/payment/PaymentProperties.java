package com.selimcagan.diagon.payment;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Ödeme ayarları; değerler application.yaml'daki "diagon.payment" bölümünden gelir.
 *
 * @param providerUrl    ödeme sağlayıcısının adresi (yerelde payment-simulator)
 * @param connectTimeout bağlantı kurma süresi sınırı
 * @param readTimeout    cevap bekleme süresi sınırı
 */
@ConfigurationProperties(prefix = "diagon.payment")
public record PaymentProperties(String providerUrl, Duration connectTimeout, Duration readTimeout) {

    /** Eksik ya da yanlış ayarla uygulama hiç açılmaz. */
    public PaymentProperties {
        if (providerUrl == null || providerUrl.isBlank()) {
            throw new IllegalArgumentException("diagon.payment.provider-url boş olamaz");
        }
        if (connectTimeout == null || connectTimeout.isNegative() || connectTimeout.isZero()
                || readTimeout == null || readTimeout.isNegative() || readTimeout.isZero()) {
            throw new IllegalArgumentException("diagon.payment zaman aşımı süreleri pozitif olmalı");
        }
    }
}
