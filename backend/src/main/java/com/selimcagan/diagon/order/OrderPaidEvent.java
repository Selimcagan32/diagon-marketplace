package com.selimcagan.diagon.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * order.paid: ödeme onaylandı, sipariş PAID oldu, stok kesinleşti.
 * Kalemler, birlikte alınan ürünleri sayan öneri servisi için de kullanılır.
 */
public record OrderPaidEvent(UUID orderId, UUID customerId, BigDecimal totalAmount,
                             List<OrderEventItem> items, Instant occurredAt) {

    static OrderPaidEvent from(Order order) {
        return new OrderPaidEvent(order.getId(), order.getCustomerId(), order.getTotalAmount(),
                OrderEventItem.from(order), Instant.now());
    }
}
