package com.selimcagan.diagon.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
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
 * Okunamayan (bozuk JSON) olay tekrar denense de düzelmez; loglanır ve atlanır.
 */
@Configuration
public class KafkaConsumerConfig {

    static final Duration INITIAL_INTERVAL = Duration.ofSeconds(1);
    static final Duration MAX_INTERVAL = Duration.ofSeconds(30);

    @Bean
    DefaultErrorHandler kafkaErrorHandler() {
        ExponentialBackOff backOff = new ExponentialBackOff(INITIAL_INTERVAL.toMillis(), 2);
        backOff.setMaxInterval(MAX_INTERVAL.toMillis());
        DefaultErrorHandler errorHandler = new DefaultErrorHandler(backOff);
        errorHandler.addNotRetryableExceptions(JacksonException.class);
        return errorHandler;
    }
}
