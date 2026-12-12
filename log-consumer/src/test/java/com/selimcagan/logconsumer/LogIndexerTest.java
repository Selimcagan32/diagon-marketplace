package com.selimcagan.logconsumer;

import org.apache.hc.core5.http.HttpHost;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.opensearch.client.json.jackson.JacksonJsonpMapper;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.FieldValue;
import org.opensearch.client.opensearch._types.query_dsl.Query;
import org.opensearch.client.opensearch.core.GetResponse;
import org.opensearch.client.transport.httpclient5.ApacheHttpClient5TransportBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Toplu yazmayı Kafka'sız, gerçek OpenSearch ile dener. Testler kendi indeks ön ekini kullanır ve
 * açtıkları indeksleri siler. Kafka dinleyicisi kapalıdır; gerçek "logs.backend" konusu okunmaz.
 */
@SpringBootTest(properties = "spring.kafka.listener.auto-startup=false")
class LogIndexerTest {

    private static final String PREFIX = "logs-test-" + UUID.randomUUID();
    private static final String TOPIC = "logs.backend";

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("log-consumer.index-prefix", () -> PREFIX);
    }

    @Autowired
    private LogIndexer indexer;

    @Autowired
    private OpenSearchClient client;

    @AfterEach
    void deleteIndices() throws IOException {
        List<String> indices = List.of(PREFIX + "-2026.12.12", PREFIX + "-2026.12.13");
        client.indices().delete(d -> d.index(indices).ignoreUnavailable(true));
    }

    @AfterAll
    static void deleteTemplate(@Autowired OpenSearchClient client) throws IOException {
        client.indices().deleteIndexTemplate(d -> d.name(PREFIX));
    }

    @Test
    void writesEachLineToItsDayIndexWithKafkaPositionAsId() throws IOException {
        List<ConsumerRecord<String, String>> records = List.of(
                record(5, line("2026-12-12T10:00:00Z", "INFO", "Sipariş oluşturuldu", "abc-123")),
                record(6, line("2026-12-13T00:30:00Z", "ERROR", "Ödeme sağlayıcısına ulaşılamadı", "def-456")));

        assertThat(indexer.index(records)).isEqualTo(2);
        refresh();

        GetResponse<Map> first = client.get(g -> g.index(PREFIX + "-2026.12.12").id(TOPIC + "-0-5"), Map.class);
        assertThat(first.found()).isTrue();
        assertThat(first.source()).containsEntry("message", "Sipariş oluşturuldu");
        assertThat(client.exists(e -> e.index(PREFIX + "-2026.12.13").id(TOPIC + "-0-6")).value()).isTrue();

        // Seviye ve MDC alanı keyword: tam değerle süzülür. Mesaj text: içindeki kelimeyle bulunur.
        assertThat(hits(Query.of(q -> q.term(t -> t.field("log.level").value(FieldValue.of("ERROR")))))).isEqualTo(1);
        assertThat(hits(Query.of(q -> q.term(t -> t.field("orderId").value(FieldValue.of("abc-123")))))).isEqualTo(1);
        assertThat(hits(Query.of(q -> q.match(m -> m.field("message").query(FieldValue.of("ulaşılamadı")))))).isEqualTo(1);
    }

    @Test
    void sameBatchTwiceDoesNotDuplicateLogs() throws IOException {
        List<ConsumerRecord<String, String>> records = List.of(
                record(1, line("2026-12-12T10:00:00Z", "INFO", "birinci", "a")),
                record(2, line("2026-12-12T10:00:01Z", "INFO", "ikinci", "b")));

        indexer.index(records);
        // Hata sonrası parti yeniden gelmiş gibi.
        indexer.index(records);
        refresh();

        assertThat(count()).isEqualTo(2);
    }

    @Test
    void lineThatIsNotJsonIsSkipped() throws IOException {
        List<ConsumerRecord<String, String>> records = List.of(
                record(1, "bu satır JSON değil"),
                record(2, ""),
                record(3, line("2026-12-12T10:00:00Z", "INFO", "sağlam satır", "a")));

        assertThat(indexer.index(records)).isEqualTo(1);
        refresh();

        assertThat(count()).isEqualTo(1);
    }

    @Test
    void unreachableOpenSearchThrowsSoTheBatchIsRetried() throws Exception {
        OpenSearchClient down = new OpenSearchClient(ApacheHttpClient5TransportBuilder
                .builder(HttpHost.create("http://localhost:1"))
                .setMapper(new JacksonJsonpMapper())
                .build());
        LogConsumerProperties properties = new LogConsumerProperties(
                TOPIC, PREFIX, "http://localhost:1", Duration.ofSeconds(1), Duration.ofSeconds(1));
        LogIndexer downIndexer = new LogIndexer(down, new LogIndexTemplate(down, properties));

        assertThatThrownBy(() -> downIndexer.index(List.of(record(1, line("2026-12-12T10:00:00Z", "INFO", "x", "a")))))
                .isInstanceOf(IOException.class);
        down._transport().close();
    }

    private static ConsumerRecord<String, String> record(long offset, String value) {
        return new ConsumerRecord<>(TOPIC, 0, offset, null, value);
    }

    private static String line(String timestamp, String level, String message, String orderId) {
        return """
                {"@timestamp":"%s","log":{"level":"%s","logger":"com.selimcagan.diagon.order.OrderService"},\
                "service":{"name":"diagon"},"message":"%s","orderId":"%s"}""".formatted(timestamp, level, message, orderId);
    }

    private void refresh() throws IOException {
        client.indices().refresh(r -> r.index(PREFIX + "-*"));
    }

    private long count() throws IOException {
        return client.count(c -> c.index(PREFIX + "-*")).count();
    }

    private long hits(Query query) throws IOException {
        return client.count(c -> c.index(PREFIX + "-*").query(query)).count();
    }
}
