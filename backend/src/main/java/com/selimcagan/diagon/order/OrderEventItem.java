package com.selimcagan.diagon.order;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Sipariş olaylarındaki kalem: hangi satıcının hangi üründen kaç adet, hangi fiyata satıldığı.
 */
public record OrderEventItem(UUID variantId, UUID productId, UUID sellerId, int quantity, BigDecimal unitPrice) {

    /** Siparişin bütün kalemleri, alt siparişlerin sırasıyla. */
    static List<OrderEventItem> from(Order order) {
        return order.getSubOrders().stream()
                .flatMap(subOrder -> subOrder.getItems().stream()
                        .map(item -> new OrderEventItem(item.getVariantId(), item.getProductId(),
                                subOrder.getSellerId(), item.getQuantity(), item.getUnitPrice())))
                .toList();
    }
}
