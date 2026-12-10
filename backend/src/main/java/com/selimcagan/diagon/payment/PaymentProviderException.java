package com.selimcagan.diagon.payment;

/**
 * Sağlayıcıdan kesin bir cevap alınamadı. Kart reddi bu değildir; ret ChargeResult ile döner.
 *
 * Geçici hatalar (zaman aşımı, bağlantı hatası, 5xx) tekrar denenebilir ve devre kesicide hata sayılır.
 * Kalıcı hatalar (4xx, anlaşılmayan cevap) tekrar denense de düzelmez; tekrar denenmez.
 */
public class PaymentProviderException extends RuntimeException {

    private final boolean retryable;

    public PaymentProviderException(String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
    }

    public PaymentProviderException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }

    /** Retry ve devre kesici için: sadece geçici sağlayıcı hataları sayılır. */
    static boolean isTransient(Throwable throwable) {
        return throwable instanceof PaymentProviderException ex && ex.isRetryable();
    }
}
