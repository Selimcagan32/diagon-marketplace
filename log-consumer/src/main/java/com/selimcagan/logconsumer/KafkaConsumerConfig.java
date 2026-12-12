package com.selimcagan.logconsumer;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

import java.time.Duration;

/**
 * Kafka tüketicisinin hata davranışı. Spring Boot bu bean'i @KafkaListener'a uygular.
 *
 * OpenSearch kapalıyken parti atlanırsa loglar kaybolurdu. Burada parti artan aralıklarla,
 * vazgeçmeden tekrar denenir: 1 sn, 2 sn, 4 sn ... en fazla 30 sn. Bu sürede tüketici yeni satır
 * okumaz, loglar Kafka'da birikir; OpenSearch açılınca kaldığı yerden devam eder.
 */
@Configuration
public class KafkaConsumerConfig {

    static final Duration INITIAL_INTERVAL = Duration.ofSeconds(1);
    static final Duration MAX_INTERVAL = Duration.ofSeconds(30);

    @Bean
    DefaultErrorHandler kafkaErrorHandler() {
        ExponentialBackOff backOff = new ExponentialBackOff(INITIAL_INTERVAL.toMillis(), 2);
        backOff.setMaxInterval(MAX_INTERVAL.toMillis());
        return new DefaultErrorHandler(backOff);
    }
}
