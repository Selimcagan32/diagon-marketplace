package com.selimcagan.diagon.common.exception;

/**
 * Kafka'dan gelen olay hiçbir zaman işlenemeyecekse fırlatılır (örneğin OpenSearch belgeyi geçersiz buldu).
 * Tekrar denenmez, olay ".dlt" konusuna taşınır (KafkaConsumerConfig).
 */
public class UnprocessableEventException extends RuntimeException {

    public UnprocessableEventException(String message, Throwable cause) {
        super(message, cause);
    }
}
