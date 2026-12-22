package com.selimcagan.diagon.payment;

import java.util.Optional;
import java.util.UUID;

/**
 * Dış ödeme sağlayıcısı. PaymentService sadece bu arayüzü bilir; sağlayıcıyı değiştirmek
 * için yeni bir uygulama yazmak yeter, sipariş ve ödeme kuralları değişmez.
 */
public interface PaymentProvider {

    /**
     * Karttan çekim yapar.
     *
     * @return onay ya da ret
     * @throws PaymentNotSentException  istek sağlayıcıya hiç ulaşmadıysa; para çekilmedi
     * @throws PaymentProviderException sağlayıcıdan kesin cevap alınamazsa; para çekilmiş olabilir
     */
    ChargeResult charge(ChargeCommand command);

    /**
     * Daha önce gönderilmiş çekimin sonucunu sorar; yeni çekim yapmaz.
     *
     * @return onay ya da ret; sağlayıcı bu ödemeyi hiç almadıysa boş
     * @throws PaymentProviderException sağlayıcıya ulaşılamazsa ya da çekim hâlâ işleniyorsa
     */
    Optional<ChargeResult> findCharge(UUID paymentId);
}
