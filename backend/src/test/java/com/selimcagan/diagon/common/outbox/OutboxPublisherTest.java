package com.selimcagan.diagon.common.outbox;

import jakarta.persistence.EntityManager;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.KafkaException;
import org.apache.kafka.common.errors.RecordTooLargeException;
import org.apache.kafka.common.errors.TimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * OutboxPublisher'ın gönderim ve hata davranışı. Kafka taklit edilir (mock), outbox tablosu gerçektir.
 * Test transaction'ı sonunda geri alınır; zamanlanmış yayıncı bu testin satırlarını göremez.
 */
@SpringBootTest
@Transactional
class OutboxPublisherTest {

    @Autowired
    private OutboxWriter outboxWriter;

    @Autowired
    private OutboxEventRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);

    private OutboxPublisher publisher;

    private final String key = UUID.randomUUID().toString();

    @BeforeEach
    void setUp() {
        publisher = new OutboxPublisher(repository, kafkaTemplate);
        // Yerelde bekleyen başka olaylar varsa bu test transaction'ında gönderilmiş sayılır (sonra geri alınır);
        // yayıncı sadece bu testin olaylarını görür.
        jdbcTemplate.update("UPDATE outbox.events SET published_at = now() WHERE published_at IS NULL");
        outboxWriter.append("outbox-test", key, Map.of("sira", 1));
        outboxWriter.append("outbox-test", key, Map.of("sira", 2));
        entityManager.flush();
    }

    @Test
    void eventsAreSentInOrderWithEventIdHeader() {
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(CompletableFuture.completedFuture(null));

        int sent = publisher.publishPending();

        assertThat(sent).isEqualTo(2);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<ProducerRecord<String, String>> records = ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafkaTemplate, times(2)).send(records.capture());

        List<Map<String, Object>> rows = rows();
        assertThat(records.getAllValues()).extracting(ProducerRecord::value)
                .containsExactly("{\"sira\":1}", "{\"sira\":2}");
        assertThat(records.getAllValues()).extracting(ProducerRecord::key).containsOnly(key);
        // Mesajın eventId başlığı outbox satırının kimliğidir; tüketici tekrar gelen olayı bununla tanır.
        assertThat(records.getAllValues()).extracting(r -> new String(
                        r.headers().lastHeader(OutboxPublisher.EVENT_ID_HEADER).value(), StandardCharsets.UTF_8))
                .containsExactly(rows.get(0).get("id").toString(), rows.get(1).get("id").toString());

        assertThat(rows).allSatisfy(row -> {
            assertThat(row.get("published_at")).isNotNull();
            assertThat(row.get("attempts")).isEqualTo(1);
        });
    }

    @Test
    void failedSendKeepsEventAndStopsTheRound() {
        when(kafkaTemplate.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.failedFuture(new KafkaException("broker yok")));

        int sent = publisher.publishPending();

        // İlk olay gönderilemedi; sıranın bozulmaması için ikinci olay denenmedi.
        assertThat(sent).isZero();
        verify(kafkaTemplate, times(1)).send(any(ProducerRecord.class));

        List<Map<String, Object>> rows = rows();
        assertThat(rows.get(0).get("published_at")).isNull();
        assertThat(rows.get(0).get("attempts")).isEqualTo(1);
        assertThat(rows.get(0).get("last_error").toString()).contains("broker yok");
        assertThat(rows.get(1).get("attempts")).isEqualTo(0);

        // Kafka düzelince bir sonraki tur ikisini de sırayla gönderir.
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(CompletableFuture.completedFuture(null));
        assertThat(publisher.publishPending()).isEqualTo(2);
        assertThat(rows()).allSatisfy(row -> assertThat(row.get("published_at")).isNotNull());
    }

    @Test
    void rejectedEventIsParkedAndTheNextOneIsSent() {
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenAnswer(call -> {
            ProducerRecord<String, String> record = call.getArgument(0);
            return record.value().contains("1")
                    ? CompletableFuture.failedFuture(new KafkaException("gönderilemedi",
                            new RecordTooLargeException("mesaj çok büyük")))
                    : CompletableFuture.completedFuture(null);
        });

        for (int i = 1; i < OutboxPublisher.MAX_ATTEMPTS; i++) {
            assertThat(publisher.publishPending()).isZero();
            entityManager.clear();
        }
        assertThat(rows()).allSatisfy(row -> {
            assertThat(row.get("failed_at")).isNull();
            assertThat(row.get("published_at")).isNull();
        });

        // Son denemede bozuk olay kenara ayrılır ve aynı turda sıradaki olay gönderilir.
        assertThat(publisher.publishPending()).isEqualTo(1);
        List<Map<String, Object>> rows = rows();
        assertThat(rows.get(0).get("failed_at")).isNotNull();
        assertThat(rows.get(0).get("published_at")).isNull();
        assertThat(rows.get(0).get("attempts")).isEqualTo(OutboxPublisher.MAX_ATTEMPTS);
        assertThat(rows.get(1).get("published_at")).isNotNull();

        // Kenara ayrılan olay bir daha denenmez.
        assertThat(publisher.publishPending()).isZero();
        assertThat(rows().get(0).get("attempts")).isEqualTo(OutboxPublisher.MAX_ATTEMPTS);
    }

    @Test
    void longKafkaOutageParksNothing() {
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(CompletableFuture.failedFuture(
                new KafkaException("gönderilemedi", new TimeoutException("broker yok"))));

        for (int i = 0; i < OutboxPublisher.MAX_ATTEMPTS * 3; i++) {
            assertThat(publisher.publishPending()).isZero();
            entityManager.clear();
        }

        assertThat(rows()).allSatisfy(row -> assertThat(row.get("failed_at")).isNull());
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(CompletableFuture.completedFuture(null));
        assertThat(publisher.publishPending()).isEqualTo(2);
    }

    private List<Map<String, Object>> rows() {
        entityManager.flush();
        entityManager.clear();
        return jdbcTemplate.queryForList(
                "SELECT id, published_at, failed_at, attempts, last_error FROM outbox.events WHERE message_key = ? ORDER BY position",
                key);
    }
}
