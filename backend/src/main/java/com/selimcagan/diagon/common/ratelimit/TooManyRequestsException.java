package com.selimcagan.diagon.common.ratelimit;

import java.time.Duration;

/**
 * İstek sınırı aşıldığında fırlatılır. HTTP 429 olarak döner; istemci retryAfter kadar beklemelidir.
 */
public class TooManyRequestsException extends RuntimeException {

    private final Duration retryAfter;

    public TooManyRequestsException(Duration retryAfter) {
        super("Çok fazla istek gönderdiniz, lütfen biraz bekleyip tekrar deneyin");
        this.retryAfter = retryAfter;
    }

    /** Yukarı yuvarlanır; 0 dönseydi istemci hemen tekrar denerdi. */
    public long retryAfterSeconds() {
        return Math.ceilDiv(retryAfter.toMillis(), 1000L);
    }
}
