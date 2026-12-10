package com.selimcagan.diagon.order;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record SubOrderResponse(
        UUID id,
        UUID sellerId,
        String sellerName,
        OrderStatus status,
        BigDecimal subtotal,
        List<OrderItemResponse> items) {

    static SubOrderResponse from(SubOrder subOrder) {
        return new SubOrderResponse(subOrder.getId(), subOrder.getSellerId(), subOrder.getSellerName(),
                subOrder.getStatus(), subOrder.getSubtotal(),
                subOrder.getItems().stream().map(OrderItemResponse::from).toList());
    }
}
