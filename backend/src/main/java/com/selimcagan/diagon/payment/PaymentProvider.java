package com.selimcagan.diagon.payment;

/**
 * Dış ödeme sağlayıcısı. PaymentService sadece bu arayüzü bilir; sağlayıcıyı değiştirmek
 * için yeni bir uygulama yazmak yeter, sipariş ve ödeme kuralları değişmez.
 */
public interface PaymentProvider {

    /**
     * Karttan çekim yapar.
     *
     * @return onay ya da ret
     * @throws PaymentProviderException sağlayıcıdan kesin cevap alınamazsa
     */
    ChargeResult charge(ChargeCommand command);
}
