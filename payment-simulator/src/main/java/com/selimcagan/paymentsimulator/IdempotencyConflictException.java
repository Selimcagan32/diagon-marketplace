package com.selimcagan.paymentsimulator;

/**
 * Aynı idempotency anahtarı farklı bir istek gövdesiyle kullanıldığında fırlatılır.
 */
public class IdempotencyConflictException extends RuntimeException {

    public IdempotencyConflictException(String idempotencyKey) {
        super("Bu idempotency anahtarı farklı bir istekle kullanılmış: " + idempotencyKey);
    }
}
