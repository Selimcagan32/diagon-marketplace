package com.selimcagan.diagon.common.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.LoggingEvent;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.logging.logback.StructuredLogEncoder;
import org.springframework.core.env.Environment;
import org.springframework.mock.env.MockEnvironment;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Appender'ı Spring'siz, gerçek Kafka ile dener: log satırı ECS biçiminde JSON olarak konuya düşmeli,
 * Kafka istemcisinin kendi logları gönderilmemeli. Her test kendi konusunu kullanır ve sonunda siler.
 */
class KafkaLogAppenderTest {

    private static final String BOOTSTRAP_SERVERS =
            System.getenv().getOrDefault("KAFKA_BOOTSTRAP_SERVERS", "localhost:9092");

    private final String topic = "logs-test-" + UUID.randomUUID();
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    private LoggerContext context;
    private KafkaLogAppender appender;

    @BeforeEach
    void setUp() {
        context = new LoggerContext();
        // Spring Boot'un encoder'ı servis adı gibi ayarları Spring ortamından okur.
        context.putObject(Environment.class.getName(),
                new MockEnvironment().withProperty("spring.application.name", "diagon-test"));

        StructuredLogEncoder encoder = new StructuredLogEncoder();
        encoder.setContext(context);
        encoder.setFormat("ecs");
        encoder.start();

        appender = new KafkaLogAppender();
        appender.setContext(context);
        appender.setName("KAFKA_TEST");
        appender.setEncoder(encoder);
        appender.setBootstrapServers(BOOTSTRAP_SERVERS);
        appender.setTopic(topic);
        appender.start();
    }

    @AfterEach
    void tearDown() throws Exception {
        appender.stop();
        try (Admin admin = Admin.create(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, BOOTSTRAP_SERVERS))) {
            admin.deleteTopics(List.of(topic)).all().get();
        }
    }

    @Test
    void logLineReachesKafkaAsEcsJson() {
        appender.doAppend(event("com.selimcagan.diagon.order.OrderService", Level.INFO,
                "Sipariş oluşturuldu", Map.of("orderId", "abc-123")));
        // stop bekleyen satırları gönderir.
        appender.stop();

        List<String> lines = consume(1);
        JsonNode json = jsonMapper.readTree(lines.getFirst());
        assertThat(json.get("message").asString()).isEqualTo("Sipariş oluşturuldu");
        assertThat(json.get("log").get("level").asString()).isEqualTo("INFO");
        assertThat(json.get("log").get("logger").asString()).isEqualTo("com.selimcagan.diagon.order.OrderService");
        assertThat(json.get("service").get("name").asString()).isEqualTo("diagon-test");
        assertThat(json.get("orderId").asString()).isEqualTo("abc-123");
        assertThat(json.has("@timestamp")).isTrue();
        assertThat(lines.getFirst()).doesNotEndWith("\n");
    }

    @Test
    void kafkaClientLogsAreNotSent() {
        appender.doAppend(event("org.apache.kafka.clients.NetworkClient", Level.WARN,
                "Connection to node -1 could not be established", Map.of()));
        appender.doAppend(event("com.selimcagan.diagon.Test", Level.INFO, "uygulama logu", Map.of()));
        appender.stop();

        List<String> lines = consume(1);
        assertThat(lines).hasSize(1);
        assertThat(jsonMapper.readTree(lines.getFirst()).get("message").asString()).isEqualTo("uygulama logu");
    }

    private LoggingEvent event(String loggerName, Level level, String message, Map<String, String> mdc) {
        Logger logger = context.getLogger(loggerName);
        LoggingEvent event = new LoggingEvent(Logger.class.getName(), logger, level, message, null, null);
        event.setMDCPropertyMap(mdc);
        return event;
    }

    /** Konuyu baştan okur; en az count satır gelene kadar, sonra kısa bir süre daha bekler (fazlası da görünsün). */
    private List<String> consume(int count) {
        Map<String, Object> config = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, BOOTSTRAP_SERVERS,
                ConsumerConfig.GROUP_ID_CONFIG, "logs-test-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        List<String> lines = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(config)) {
            consumer.subscribe(List.of(topic));
            Instant deadline = Instant.now().plusSeconds(20);
            while (lines.size() < count && Instant.now().isBefore(deadline)) {
                consumer.poll(Duration.ofMillis(500)).forEach(r -> lines.add(r.value()));
            }
            consumer.poll(Duration.ofSeconds(1)).forEach(r -> lines.add(r.value()));
        }
        assertThat(lines).hasSizeGreaterThanOrEqualTo(count);
        return lines;
    }
}
