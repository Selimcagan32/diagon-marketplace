package com.selimcagan.diagon.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * order.created: sipariş oluştu, stok 15 dakikalığına ayrıldı, ödeme bekleniyor.
 */
public record OrderCreatedEvent(UUID orderId, UUID customerId, BigDecimal totalAmount,
                                List<OrderEventItem> items, Instant occurredAt) {

    static OrderCreatedEvent from(Order order) {
        return new OrderCreatedEvent(order.getId(), order.getCustomerId(), order.getTotalAmount(),
                OrderEventItem.from(order), Instant.now());
    }
}
