package com.selimcagan.diagon.common.config;

import com.selimcagan.diagon.common.exception.UnprocessableEventException;
import com.selimcagan.diagon.common.outbox.Topics;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Bozuk mesajlar gerçek Kafka'da denenir. Test kendi konusunu ve dinleyicisini kullanır; uygulamanın
 * konularına bozuk mesaj yazılmaz. Dinleyici uygulamanın hata ayarıyla (KafkaConsumerConfig) çalışır.
 */
@SpringBootTest
class KafkaDeadLetterTest {

    private static final String TOPIC = "dlt-test-" + UUID.randomUUID();

    @DynamicPropertySource
    static void topicName(DynamicPropertyRegistry registry) {
        registry.add("test.dead-letter.topic", () -> TOPIC);
    }

    @TestConfiguration
    static class ListenerConfig {

        @Bean
        TestListener testListener(JsonMapper jsonMapper) {
            return new TestListener(jsonMapper);
        }
    }

    static class TestListener {

        final BlockingQueue<String> processed = new LinkedBlockingQueue<>();
        private final JsonMapper jsonMapper;
        private boolean failedOnce;

        TestListener(JsonMapper jsonMapper) {
            this.jsonMapper = jsonMapper;
        }

        @KafkaListener(topics = "${test.dead-letter.topic}", groupId = "${test.dead-letter.topic}")
        void listen(String payload) {
            String type = jsonMapper.readTree(payload).get("tur").asString();
            if (type.equals("reddedilen")) {
                throw new UnprocessableEventException("belge geçersiz", null);
            }
            if (type.equals("gecici") && !failedOnce) {
                failedOnce = true;
                throw new IllegalStateException("bağlantı yok");
            }
            processed.add(type);
        }
    }

    @Autowired
    private TestListener listener;

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Test
    void brokenMessagesGoToDeadLetterTopicAndTheRestIsProcessed() throws Exception {
        send("json değil");
        send("{\"baska\":1}");
        send("{\"tur\":\"reddedilen\"}");
        send("{\"tur\":\"gecici\"}");
        send("{\"tur\":\"saglam\"}");

        // Geçici hata alan mesaj atlanmadı, tekrar denendi; sıra bozulmadı.
        assertThat(listener.processed.poll(30, TimeUnit.SECONDS)).isEqualTo("gecici");
        assertThat(listener.processed.poll(10, TimeUnit.SECONDS)).isEqualTo("saglam");

        List<ConsumerRecord<String, String>> deadLetters = readDeadLetters(3);
        assertThat(deadLetters).extracting(ConsumerRecord::value)
                .containsExactly("json değil", "{\"baska\":1}", "{\"tur\":\"reddedilen\"}");
        assertThat(deadLetters).allSatisfy(record -> {
            assertThat(record.key()).isEqualTo("anahtar");
            assertThat(header(record, KafkaHeaders.DLT_ORIGINAL_TOPIC)).isEqualTo(TOPIC);
            assertThat(header(record, KafkaHeaders.DLT_EXCEPTION_STACKTRACE)).isNotBlank();
        });
    }

    /** Aynı anahtar: hepsi aynı bölüme düşer ve sırayla işlenir. */
    private void send(String payload) throws Exception {
        kafkaTemplate.send(TOPIC, "anahtar", payload).get(10, TimeUnit.SECONDS);
    }

    private List<ConsumerRecord<String, String>> readDeadLetters(int count) {
        Map<String, Object> config = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                ConsumerConfig.GROUP_ID_CONFIG, "dlt-reader-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        List<ConsumerRecord<String, String>> records = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(config)) {
            consumer.subscribe(List.of(Topics.deadLetter(TOPIC)));
            Instant deadline = Instant.now().plusSeconds(20);
            while (records.size() < count && Instant.now().isBefore(deadline)) {
                consumer.poll(Duration.ofMillis(500)).forEach(records::add);
            }
        }
        return records;
    }

    private static String header(ConsumerRecord<String, String> record, String name) {
        return new String(record.headers().lastHeader(name).value(), StandardCharsets.UTF_8);
    }
}
