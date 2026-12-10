package com.selimcagan.diagon.order;

import java.math.BigDecimal;
import java.util.UUID;

public record OrderItemResponse(
        UUID variantId,
        UUID productId,
        String productName,
        String variantName,
        String imageUrl,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal lineTotal) {

    static OrderItemResponse from(OrderItem item) {
        return new OrderItemResponse(item.getVariantId(), item.getProductId(), item.getProductName(),
                item.getVariantName(), item.getImageUrl(), item.getUnitPrice(), item.getQuantity(),
                item.getLineTotal());
    }
}
