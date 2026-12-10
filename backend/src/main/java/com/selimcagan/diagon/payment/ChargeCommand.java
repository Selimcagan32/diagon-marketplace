package com.selimcagan.diagon.payment;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Sağlayıcıdan istenen tek çekim.
 *
 * @param paymentId  ödeme kaydının kimliği; sağlayıcıya idempotency anahtarı olarak gider,
 *                   aynı deneme tekrar gönderilirse ikinci kez para çekilmez
 * @param reference  sağlayıcı tarafında görünen referans (sipariş kimliği)
 * @param cardNumber kart numarası; sadece sağlayıcıya iletilir, saklanmaz ve loglanmaz
 */
public record ChargeCommand(UUID paymentId, String reference, BigDecimal amount, String currency,
                            String cardNumber) {

    @Override
    public String toString() {
        return "ChargeCommand[paymentId=" + paymentId + ", reference=" + reference
                + ", amount=" + amount + " " + currency + "]";
    }
}
