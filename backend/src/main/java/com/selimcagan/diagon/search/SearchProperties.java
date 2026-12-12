package com.selimcagan.diagon.search;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Arama ayarları; değerler application.yaml'daki "diagon.search" bölümünden gelir.
 *
 * @param url             OpenSearch adresi
 * @param productIndex    ürün indeksinin adı
 * @param connectTimeout  bağlantı kurma süresi sınırı
 * @param responseTimeout cevap bekleme süresi sınırı
 */
@ConfigurationProperties(prefix = "diagon.search")
public record SearchProperties(String url, String productIndex, Duration connectTimeout, Duration responseTimeout) {

    /** Eksik ya da yanlış ayarla uygulama hiç açılmaz. */
    public SearchProperties {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("diagon.search.url boş olamaz");
        }
        if (productIndex == null || productIndex.isBlank()) {
            throw new IllegalArgumentException("diagon.search.product-index boş olamaz");
        }
        if (connectTimeout == null || connectTimeout.isNegative() || connectTimeout.isZero()
                || responseTimeout == null || responseTimeout.isNegative() || responseTimeout.isZero()) {
            throw new IllegalArgumentException("diagon.search zaman aşımı süreleri pozitif olmalı");
        }
    }
}
