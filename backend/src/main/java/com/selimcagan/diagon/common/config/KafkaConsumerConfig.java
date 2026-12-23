package com.selimcagan.diagon.common.config;

import com.selimcagan.diagon.common.exception.UnprocessableEventException;
import com.selimcagan.diagon.common.outbox.Topics;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;
import tools.jackson.core.JacksonException;

import java.time.Duration;

/**
 * Kafka tüketicilerinin hata davranışı. Spring Boot bu bean'i bütün @KafkaListener'lara uygular.
 *
 * Varsayılan davranış olayı 10 kez hemen dener, sonra atlar; OpenSearch birkaç saniye kapalı kalsa
 * olay kaybolurdu. Burada geçici hatalar (bağlantı, zaman aşımı) artan aralıklarla, vazgeçmeden
 * tekrar denenir: 1 sn, 2 sn, 4 sn ... en fazla 30 sn. Bu sürede aynı bölümdeki sonraki olaylar
 * bekler, sıra bozulmaz.
 *
 * Bozuk olay (okunamayan JSON, eksik alan, OpenSearch'ün reddettiği belge) tekrar denense de düzelmez ve
 * bölümü sonsuza kadar kilitlerdi. Hemen "<konu>.dlt" konusuna (dead letter topic) taşınır, sıradaki olaya
 * geçilir. Olay kaybolmaz: hatanın sebebi ve geldiği yer mesajın başlıklarındadır. DLT'ye yazılamazsa olay
 * işlenmiş sayılmaz, yeniden denenir.
 */
@Configuration
public class KafkaConsumerConfig {

    static final Duration INITIAL_INTERVAL = Duration.ofSeconds(1);
    static final Duration MAX_INTERVAL = Duration.ofSeconds(30);

    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate) {
        ExponentialBackOff backOff = new ExponentialBackOff(INITIAL_INTERVAL.toMillis(), 2);
        backOff.setMaxInterval(MAX_INTERVAL.toMillis());
        DefaultErrorHandler errorHandler = new DefaultErrorHandler(deadLetters(kafkaTemplate), backOff);
        errorHandler.addNotRetryableExceptions(JacksonException.class, NullPointerException.class,
                UnprocessableEventException.class);
        return errorHandler;
    }

    /** Bölüm -1: Kafka bölümü mesajın anahtarına göre seçer; DLT'nin bölüm sayısı farklı olabilir. */
    private static DeadLetterPublishingRecoverer deadLetters(KafkaTemplate<String, String> kafkaTemplate) {
        return new DeadLetterPublishingRecoverer(kafkaTemplate,
                (record, ex) -> new TopicPartition(Topics.deadLetter(record.topic()), -1));
    }
}
