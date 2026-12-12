package com.selimcagan.logconsumer;

import com.fasterxml.jackson.core.JacksonException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch.core.BulkResponse;
import org.opensearch.client.opensearch.core.bulk.BulkOperation;
import org.opensearch.client.opensearch.core.bulk.BulkResponseItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Kafka'dan gelen log satırlarını OpenSearch'e tek bir toplu istekle (bulk) yazar.
 * 500 satırı tek tek yazmak 500 HTTP isteği demek; bulk ile hepsi tek istekte gider.
 *
 * Tekrar güvenliği: belge kimliği Kafka'daki yeridir (konu-bölüm-offset). Parti hata alıp
 * yeniden gelirse aynı satırlar aynı belgelerin üzerine yazılır, log iki kez görünmez.
 *
 * Hata ayrımı:
 * - Bozuk JSON ya da OpenSearch'ün kalıcı olarak reddettiği satır (400): loglanır ve atlanır;
 *   tekrar denemek düzeltmez ve arkasındaki bütün logları bekletir.
 * - OpenSearch kapalı ya da meşgul (bağlantı hatası, 429, 5xx): hata fırlatılır; parti tekrar denenir,
 *   offset ilerlemez, log kaybolmaz.
 */
@Component
public class LogIndexer {

    private static final Logger log = LoggerFactory.getLogger(LogIndexer.class);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy.MM.dd").withZone(ZoneOffset.UTC);
    private static final TypeReference<Map<String, Object>> DOCUMENT = new TypeReference<>() {
    };

    private final OpenSearchClient client;
    private final LogIndexTemplate template;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public LogIndexer(OpenSearchClient client, LogIndexTemplate template) {
        this.client = client;
        this.template = template;
    }

    /**
     * @return OpenSearch'e yazılan satır sayısı
     * @throws IOException OpenSearch'e ulaşılamadı ya da geçici bir hata verdi; parti tekrar denenmeli
     */
    public int index(List<ConsumerRecord<String, String>> records) throws IOException {
        List<BulkOperation> operations = new ArrayList<>(records.size());
        for (ConsumerRecord<String, String> record : records) {
            Map<String, Object> document = parse(record);
            if (document == null) {
                continue;
            }
            String index = indexName(document, record);
            String id = documentId(record);
            operations.add(BulkOperation.of(op -> op.index(i -> i.index(index).id(id).document(document))));
        }
        if (operations.isEmpty()) {
            return 0;
        }

        template.ensureApplied();
        BulkResponse response = client.bulk(b -> b.operations(operations));
        if (!response.errors()) {
            return operations.size();
        }

        int retryable = 0;
        int rejected = 0;
        for (BulkResponseItem item : response.items()) {
            if (item.error() == null) {
                continue;
            }
            if (item.status() == 429 || item.status() >= 500) {
                retryable++;
            } else {
                rejected++;
                log.warn("Log satırı OpenSearch tarafından reddedildi, atlandı: {} ({})", item.id(), item.error().reason());
            }
        }
        if (retryable > 0) {
            throw new IOException(retryable + " log satırı geçici bir hatayla yazılamadı; parti tekrar denenecek");
        }
        return operations.size() - rejected;
    }

    /** Günlük indeksin adı; gün, logun yazıldığı andır (UTC). */
    public String indexName(Instant timestamp) {
        return template.name() + "-" + DAY.format(timestamp);
    }

    public static String documentId(ConsumerRecord<?, ?> record) {
        return record.topic() + "-" + record.partition() + "-" + record.offset();
    }

    private Map<String, Object> parse(ConsumerRecord<String, String> record) {
        if (record.value() == null || record.value().isBlank()) {
            log.warn("Boş log satırı atlandı: {}", documentId(record));
            return null;
        }
        try {
            return objectMapper.readValue(record.value(), DOCUMENT);
        } catch (JacksonException e) {
            log.warn("JSON olmayan log satırı atlandı: {} ({})", documentId(record), e.getOriginalMessage());
            return null;
        }
    }

    /** Satırdaki @timestamp okunamazsa Kafka'nın mesaja verdiği zaman kullanılır. */
    private String indexName(Map<String, Object> document, ConsumerRecord<String, String> record) {
        Instant timestamp = Instant.ofEpochMilli(record.timestamp());
        if (document.get("@timestamp") instanceof String value) {
            try {
                timestamp = Instant.parse(value);
            } catch (DateTimeParseException ignored) {
                // Kafka zamanıyla devam edilir.
            }
        }
        return indexName(timestamp);
    }
}
