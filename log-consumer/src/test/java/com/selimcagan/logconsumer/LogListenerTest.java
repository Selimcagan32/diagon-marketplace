package com.selimcagan.logconsumer;

import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Uçtan uca: Kafka'ya yazılan log satırları servis tarafından okunup OpenSearch'e düşmeli.
 * Test kendi konusunu, tüketici grubunu ve indeks ön ekini kullanır; gerçek "logs.backend" konusuna
 * ve "log-consumer" grubunun offset'lerine dokunmaz. Açtığı konu, indeks ve şablonu siler.
 */
@SpringBootTest
class LogListenerTest {

    private static final String BOOTSTRAP_SERVERS =
            System.getenv().getOrDefault("KAFKA_BOOTSTRAP_SERVERS", "localhost:9092");
    private static final String TOPIC = "logs-test-" + UUID.randomUUID();
    private static final String PREFIX = "logs-test-" + UUID.randomUUID();
    private static final String DAY = "2026.12.12";

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("log-consumer.topic", () -> TOPIC);
        registry.add("log-consumer.index-prefix", () -> PREFIX);
        registry.add("spring.kafka.consumer.group-id", () -> "logs-test-" + UUID.randomUUID());
    }

    /** Konu dinleyici açılmadan önce oluşturulur; yoksa tüketici konuyu geç fark edebilir. */
    @BeforeAll
    static void createTopic() throws Exception {
        try (Admin admin = admin()) {
            admin.createTopics(List.of(new NewTopic(TOPIC, 1, (short) 1))).all().get();
        }
    }

    @AfterAll
    static void cleanUp(@Autowired OpenSearchClient client) throws Exception {
        try (Admin admin = admin()) {
            admin.deleteTopics(List.of(TOPIC)).all().get();
        }
        client.indices().delete(d -> d.index(PREFIX + "-" + DAY).ignoreUnavailable(true));
        client.indices().deleteIndexTemplate(d -> d.name(PREFIX));
    }

    @Autowired
    private OpenSearchClient client;

    @Test
    void logsWrittenToKafkaReachOpenSearch() throws Exception {
        Map<String, Object> config = Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, BOOTSTRAP_SERVERS,
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        try (KafkaProducer<String, String> producer = new KafkaProducer<>(config)) {
            for (int i = 1; i <= 3; i++) {
                String line = "{\"@timestamp\":\"2026-12-12T10:00:0%dZ\",\"log\":{\"level\":\"INFO\"},\"message\":\"satır %d\"}"
                        .formatted(i, i);
                producer.send(new ProducerRecord<>(TOPIC, line)).get();
            }
        }

        Instant deadline = Instant.now().plusSeconds(30);
        long count = 0;
        while (count < 3 && Instant.now().isBefore(deadline)) {
            Thread.sleep(500);
            count = countDocuments();
        }
        assertThat(count).isEqualTo(3);
    }

    private long countDocuments() throws IOException {
        String index = PREFIX + "-" + DAY;
        if (!client.indices().exists(e -> e.index(index)).value()) {
            return 0;
        }
        client.indices().refresh(r -> r.index(index));
        return client.count(c -> c.index(index)).count();
    }

    private static Admin admin() {
        return Admin.create(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, BOOTSTRAP_SERVERS));
    }
}
