package com.selimcagan.diagon.recommendation;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Öneri ayarları; değerler application.yaml'daki "diagon.recommendation" bölümünden gelir.
 *
 * @param serviceUrl     ml-service adresi
 * @param connectTimeout bağlantı kurma süresi sınırı
 * @param readTimeout    cevap bekleme süresi sınırı
 */
@ConfigurationProperties(prefix = "diagon.recommendation")
public record RecommendationProperties(String serviceUrl, Duration connectTimeout, Duration readTimeout) {

    /** Eksik ya da yanlış ayarla uygulama hiç açılmaz. */
    public RecommendationProperties {
        if (serviceUrl == null || serviceUrl.isBlank()) {
            throw new IllegalArgumentException("diagon.recommendation.service-url boş olamaz");
        }
        if (connectTimeout == null || connectTimeout.isNegative() || connectTimeout.isZero()
                || readTimeout == null || readTimeout.isNegative() || readTimeout.isZero()) {
            throw new IllegalArgumentException("diagon.recommendation zaman aşımı süreleri pozitif olmalı");
        }
    }
}
