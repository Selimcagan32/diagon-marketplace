package com.selimcagan.diagon.common.logging;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.UnsynchronizedAppenderBase;
import ch.qos.logback.core.encoder.Encoder;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.ByteArraySerializer;

import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Log satırlarını Kafka'ya gönderen Logback appender'ı. Satırı JSON'a encoder çevirir
 * (logback-spring.xml'de Spring Boot'un ECS biçimi); appender sadece taşır.
 *
 * Log göndermek uygulamayı hiçbir zaman durdurmamalı:
 * - Appender logback-spring.xml'de bir AsyncAppender'ın arkasındadır; istek thread'i sadece kuyruğa bırakır,
 *   kuyruk dolarsa satır atılır.
 * - Kafka kapalıysa gönderim en fazla 2 saniye bekler ve satır kaybolur; hata Kafka'ya değil, Logback'in
 *   kendi durum kaydına yazılır. Bu bilinçli bir seçimdir: loglar sipariş olayları gibi kayıpsız olmak zorunda değil.
 * - Kafka istemcisinin kendi logları (org.apache.kafka) gönderilmez; gönderilseydi Kafka kapalıyken her hata
 *   yeni bir gönderim ve yeni bir hata doğururdu.
 */
public class KafkaLogAppender extends UnsynchronizedAppenderBase<ILoggingEvent> {

    public static final String DEFAULT_TOPIC = "logs.backend";

    private static final String KAFKA_CLIENT_LOGGERS = "org.apache.kafka.";

    private Encoder<ILoggingEvent> encoder;
    private String bootstrapServers;
    private String topic = DEFAULT_TOPIC;

    private volatile Producer<byte[], byte[]> producer;
    private final AtomicBoolean failing = new AtomicBoolean(false);

    @Override
    public void start() {
        if (encoder == null) {
            addError("KafkaLogAppender için encoder tanımlanmamış: " + name);
            return;
        }
        if (bootstrapServers == null || bootstrapServers.isBlank()) {
            addError("KafkaLogAppender için bootstrapServers tanımlanmamış: " + name);
            return;
        }
        super.start();
    }

    @Override
    protected void append(ILoggingEvent event) {
        if (event.getLoggerName().startsWith(KAFKA_CLIENT_LOGGERS)) {
            return;
        }
        byte[] json = trimTrailingNewLine(encoder.encode(event));
        producer().send(new ProducerRecord<>(topic, json), (metadata, exception) -> {
            if (exception == null) {
                if (failing.compareAndSet(true, false)) {
                    addInfo("Loglar yeniden Kafka'ya gidiyor: " + topic);
                }
            } else if (failing.compareAndSet(false, true)) {
                addWarn("Log Kafka'ya gönderilemedi, Kafka düzelene kadar loglar kaybolacak: " + exception.getMessage());
            }
        });
    }

    /**
     * Üretici ilk logda kurulur. Logback, Spring ayarları okunurken başlar; Kafka istemcisini o anda kurmak
     * istemcinin kendi açılış loglarını yarım kurulmuş bir log sistemine yazmasına yol açardı.
     */
    private Producer<byte[], byte[]> producer() {
        Producer<byte[], byte[]> current = producer;
        if (current == null) {
            synchronized (this) {
                current = producer;
                if (current == null) {
                    current = createProducer();
                    producer = current;
                }
            }
        }
        return current;
    }

    private Producer<byte[], byte[]> createProducer() {
        Map<String, Object> config = Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                ProducerConfig.CLIENT_ID_CONFIG, "diagon-logs",
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, ByteArraySerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, ByteArraySerializer.class,
                // Lider bölüm yazınca yeter; loglar için bütün kopyaları beklemeye gerek yok.
                ProducerConfig.ACKS_CONFIG, "1",
                ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, false,
                // Satırlar 100 ms toplanıp tek istekte gider.
                ProducerConfig.LINGER_MS_CONFIG, 100,
                // Kafka kapalıyken gönderim en fazla 2 saniye bekler, 10 saniyede vazgeçer.
                ProducerConfig.MAX_BLOCK_MS_CONFIG, 2000,
                ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 5000,
                ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 10000);
        return new KafkaProducer<>(config);
    }

    @Override
    public void stop() {
        super.stop();
        Producer<byte[], byte[]> current = producer;
        if (current != null) {
            // Bekleyen satırlar gönderilir, en fazla 2 saniye beklenir.
            current.close(Duration.ofSeconds(2));
            producer = null;
        }
    }

    private static byte[] trimTrailingNewLine(byte[] bytes) {
        int length = bytes.length;
        while (length > 0 && (bytes[length - 1] == '\n' || bytes[length - 1] == '\r')) {
            length--;
        }
        return length == bytes.length ? bytes : Arrays.copyOf(bytes, length);
    }

    public void setEncoder(Encoder<ILoggingEvent> encoder) {
        this.encoder = encoder;
    }

    public void setBootstrapServers(String bootstrapServers) {
        this.bootstrapServers = bootstrapServers;
    }

    public void setTopic(String topic) {
        this.topic = topic;
    }
}
