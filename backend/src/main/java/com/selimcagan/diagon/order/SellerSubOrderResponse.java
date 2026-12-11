package com.selimcagan.diagon.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Satıcının gördüğü alt sipariş: kargolamak için teslimat adresi ve kendi payı da vardır.
 * Müşterinin diğer satıcılardan aldıkları gösterilmez.
 */
public record SellerSubOrderResponse(
        UUID id,
        UUID orderId,
        OrderStatus status,
        BigDecimal subtotal,
        BigDecimal commissionAmount,
        BigDecimal sellerPayout,
        ShippingAddressResponse shippingAddress,
        List<OrderItemResponse> items,
        Instant createdAt) {

    static SellerSubOrderResponse from(SubOrder subOrder) {
        Order order = subOrder.getOrder();
        return new SellerSubOrderResponse(subOrder.getId(), order.getId(), subOrder.getStatus(),
                subOrder.getSubtotal(), subOrder.getCommissionAmount(), subOrder.getSellerPayout(),
                ShippingAddressResponse.from(order.getShippingAddress()),
                subOrder.getItems().stream().map(OrderItemResponse::from).toList(),
                subOrder.getCreatedAt());
    }
}
