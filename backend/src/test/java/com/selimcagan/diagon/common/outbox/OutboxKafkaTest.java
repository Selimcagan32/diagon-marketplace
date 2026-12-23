package com.selimcagan.diagon.common.outbox;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Outbox'ın uçtan uca davranışı: gerçek veritabanı ve gerçek Kafka.
 * Transaction'ın kendisi test edildiği için test @Transactional değildir; açtığı satırları kendisi siler.
 * Her test kendi konusunu kullanır (Kafka konuyu ilk mesajda kendisi açar).
 */
@SpringBootTest
class OutboxKafkaTest {

    @Autowired
    private OutboxWriter outboxWriter;

    @Autowired
    private OutboxPublisher publisher;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private JsonMapper jsonMapper;

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    private final String topic = "outbox-test-" + UUID.randomUUID();
    private final String key = UUID.randomUUID().toString();

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM outbox.events WHERE message_key = ?", key);
    }

    @Test
    void writerRefusesToRunWithoutTransaction() {
        assertThatThrownBy(() -> outboxWriter.append(topic, key, Map.of("sira", 1)))
                .isInstanceOf(IllegalTransactionStateException.class);
        assertThat(eventCount()).isZero();
    }

    @Test
    void rolledBackChangeLeavesNoEvent() {
        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> {
            outboxWriter.append(topic, key, Map.of("sira", 1));
            // Örneğin stok yetmedi ve sipariş geri alındı: olay da onunla birlikte geri alınır.
            throw new IllegalStateException("sipariş yazılamadı");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(eventCount()).isZero();
    }

    @Test
    void committedEventsReachKafkaInOrder() {
        transactionTemplate.executeWithoutResult(status -> {
            outboxWriter.append(topic, key, Map.of("sira", 1));
            outboxWriter.append(topic, key, Map.of("sira", 2));
        });
        List<String> eventIds = jdbcTemplate.queryForList(
                "SELECT id::text FROM outbox.events WHERE message_key = ? ORDER BY position", String.class, key);

        // Zamanlanmış yayıncı da aynı anda gönderebilir; iki olay da gönderilmiş olana kadar beklenir.
        Instant deadline = Instant.now().plusSeconds(20);
        while (unpublishedCount() > 0 && Instant.now().isBefore(deadline)) {
            publisher.publishPending();
        }
        assertThat(unpublishedCount()).isZero();

        List<ConsumerRecord<String, String>> records = consumeDistinct(2);
        assertThat(records).extracting(ConsumerRecord::key).containsOnly(key);
        // Gövde JSONB'den geldiği için biçimi PostgreSQL'in biçimidir; metin değil değer karşılaştırılır.
        assertThat(records).extracting(r -> jsonMapper.readTree(r.value()).get("sira").asInt()).containsExactly(1, 2);
        assertThat(records).extracting(OutboxKafkaTest::eventId).containsExactlyElementsOf(eventIds);
    }

    /** Kafka 1 MB'tan büyük mesajı reddeder; olay kenara ayrılır ve arkasındaki olay konuya ulaşır. */
    @Test
    void oversizedEventDoesNotBlockTheNextOne() {
        transactionTemplate.executeWithoutResult(status -> {
            outboxWriter.append(topic, key, Map.of("sira", 1, "dolgu", "x".repeat(2_000_000)));
            outboxWriter.append(topic, key, Map.of("sira", 2));
        });

        Instant deadline = Instant.now().plusSeconds(20);
        while (unpublishedCount() > 1 && Instant.now().isBefore(deadline)) {
            publisher.publishPending();
        }

        assertThat(jdbcTemplate.queryForList("SELECT last_error FROM outbox.events "
                + "WHERE message_key = ? AND failed_at IS NOT NULL", String.class, key))
                .singleElement().asString().contains("RecordTooLarge");
        assertThat(consumeDistinct(1)).extracting(r -> jsonMapper.readTree(r.value()).get("sira").asInt())
                .containsExactly(2);
    }

    /**
     * Konuyu baştan okur ve count farklı olay gelince onları geliş sırasıyla döner.
     * En az bir kez teslimde aynı olay iki kez gelebilir; tüketicinin yaptığı gibi eventId ile tekrarlar elenir.
     */
    private List<ConsumerRecord<String, String>> consumeDistinct(int count) {
        Map<String, Object> config = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                ConsumerConfig.GROUP_ID_CONFIG, "outbox-test-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        Map<String, ConsumerRecord<String, String>> byEventId = new LinkedHashMap<>();
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(config)) {
            consumer.subscribe(List.of(topic));
            Instant deadline = Instant.now().plusSeconds(20);
            while (byEventId.size() < count && Instant.now().isBefore(deadline)) {
                consumer.poll(Duration.ofMillis(500)).forEach(r -> byEventId.putIfAbsent(eventId(r), r));
            }
        }
        assertThat(byEventId).hasSize(count);
        return new ArrayList<>(byEventId.values());
    }

    private static String eventId(ConsumerRecord<String, String> record) {
        return new String(record.headers().lastHeader(OutboxPublisher.EVENT_ID_HEADER).value(), StandardCharsets.UTF_8);
    }

    private int eventCount() {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM outbox.events WHERE message_key = ?",
                Integer.class, key);
    }

    private int unpublishedCount() {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM outbox.events WHERE message_key = ? AND published_at IS NULL",
                Integer.class, key);
    }
}
