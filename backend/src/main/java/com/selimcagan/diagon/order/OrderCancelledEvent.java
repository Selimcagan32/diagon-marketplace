package com.selimcagan.diagon.order;

import java.time.Instant;
import java.util.UUID;

/**
 * order.cancelled: ödenmemiş sipariş iptal edildi, ayrılan stok satışa döndü.
 */
public record OrderCancelledEvent(UUID orderId, UUID customerId, Reason reason, Instant occurredAt) {

    /** İptalin nedeni. */
    public enum Reason {
        /** Müşteri kendisi iptal etti. */
        CUSTOMER,
        /** Kart kesin olarak reddedildi. */
        PAYMENT_DECLINED,
        /** 15 dakikada ödenmedi, zaman aşımı görevi iptal etti. */
        EXPIRED
    }

    static OrderCancelledEvent from(Order order, Reason reason) {
        return new OrderCancelledEvent(order.getId(), order.getCustomerId(), reason, Instant.now());
    }
}
