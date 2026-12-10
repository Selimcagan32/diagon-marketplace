package com.selimcagan.diagon.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Sipariş geçmişindeki tek satır. */
public record OrderSummaryResponse(
        UUID id,
        OrderStatus status,
        BigDecimal totalAmount,
        int itemCount,
        Instant createdAt) {

    static OrderSummaryResponse from(Order order) {
        return new OrderSummaryResponse(order.getId(), order.getStatus(), order.getTotalAmount(),
                order.itemCount(), order.getCreatedAt());
    }
}
