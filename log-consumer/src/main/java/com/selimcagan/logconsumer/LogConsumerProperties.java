package com.selimcagan.logconsumer;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.regex.Pattern;

/**
 * Servisin ayarları; değerler application.yaml'daki "log-consumer" bölümünden gelir.
 *
 * @param topic           logların okunduğu Kafka konusu
 * @param indexPrefix     günlük indekslerin ön eki; "logs-backend" → "logs-backend-2026.12.12"
 * @param opensearchUrl   OpenSearch adresi
 * @param connectTimeout  OpenSearch'e bağlantı kurma süresi sınırı
 * @param responseTimeout OpenSearch cevabını bekleme süresi sınırı
 */
@ConfigurationProperties(prefix = "log-consumer")
public record LogConsumerProperties(String topic, String indexPrefix, String opensearchUrl,
                                    Duration connectTimeout, Duration responseTimeout) {

    /** OpenSearch indeks adları küçük harf, rakam ve tire olabilir. */
    private static final Pattern INDEX_PREFIX = Pattern.compile("[a-z0-9][a-z0-9-]*");

    /** Eksik ya da yanlış ayarla servis hiç açılmaz. */
    public LogConsumerProperties {
        if (topic == null || topic.isBlank()) {
            throw new IllegalArgumentException("log-consumer.topic boş olamaz");
        }
        if (indexPrefix == null || !INDEX_PREFIX.matcher(indexPrefix).matches()) {
            throw new IllegalArgumentException("log-consumer.index-prefix küçük harf, rakam ve tireden oluşmalı");
        }
        if (opensearchUrl == null || opensearchUrl.isBlank()) {
            throw new IllegalArgumentException("log-consumer.opensearch-url boş olamaz");
        }
        if (connectTimeout == null || connectTimeout.isNegative() || connectTimeout.isZero()
                || responseTimeout == null || responseTimeout.isNegative() || responseTimeout.isZero()) {
            throw new IllegalArgumentException("log-consumer zaman aşımı süreleri pozitif olmalı");
        }
    }
}
