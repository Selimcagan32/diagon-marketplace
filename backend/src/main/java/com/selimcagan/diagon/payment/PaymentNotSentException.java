package com.selimcagan.diagon.payment;

/**
 * İstek sağlayıcıya hiç ulaşmadı (bağlantı kurulamadı ya da devre açık). Kesin olarak para çekilmedi;
 * diğer PaymentProviderException'larda ise çekilip çekilmediği bilinmez.
 */
public class PaymentNotSentException extends PaymentProviderException {

    public PaymentNotSentException(String message, boolean retryable, Throwable cause) {
        super(message, retryable, cause);
    }
}
