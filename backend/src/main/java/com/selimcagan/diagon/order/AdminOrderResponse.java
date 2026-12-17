package com.selimcagan.diagon.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Yönetim panelindeki sipariş satırı.
 *
 * @param stores siparişteki mağazaların adları (alt sipariş başına bir)
 * @param city   teslimat ili
 */
public record AdminOrderResponse(
        UUID id,
        OrderStatus status,
        BigDecimal totalAmount,
        int itemCount,
        List<String> stores,
        String city,
        Instant createdAt
) {

    static AdminOrderResponse from(Order order) {
        return new AdminOrderResponse(order.getId(), order.getStatus(), order.getTotalAmount(), order.itemCount(),
                order.getSubOrders().stream().map(SubOrder::getSellerName).toList(),
                order.getShippingAddress().getCity(), order.getCreatedAt());
    }
}
