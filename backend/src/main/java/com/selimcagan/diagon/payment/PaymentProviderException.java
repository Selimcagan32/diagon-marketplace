package com.selimcagan.diagon.payment;

/**
 * Sağlayıcıdan kesin bir cevap alınamadı: bağlantı hatası, zaman aşımı ya da sunucu hatası.
 * Kart reddi bu değildir; ret ChargeResult ile döner.
 */
public class PaymentProviderException extends RuntimeException {

    public PaymentProviderException(String message, Throwable cause) {
        super(message, cause);
    }

    public PaymentProviderException(String message) {
        super(message);
    }
}
