package com.selimcagan.diagon.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Sipariş detayı: alt siparişler ve kalemleriyle.
 *
 * @param paymentInProgress ödeme başladı, sonucu henüz belli değil; bu sürede sipariş yeniden ödenemez ve
 *                          iptal edilemez
 */
public record OrderResponse(
        UUID id,
        OrderStatus status,
        boolean paymentInProgress,
        BigDecimal totalAmount,
        ShippingAddressResponse shippingAddress,
        List<SubOrderResponse> subOrders,
        Instant createdAt) {

    static OrderResponse from(Order order) {
        return new OrderResponse(order.getId(), order.getStatus(), order.isPaymentInProgress(),
                order.getTotalAmount(),
                ShippingAddressResponse.from(order.getShippingAddress()),
                order.getSubOrders().stream().map(SubOrderResponse::from).toList(),
                order.getCreatedAt());
    }
}
