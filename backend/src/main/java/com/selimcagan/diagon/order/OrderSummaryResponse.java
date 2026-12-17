package com.selimcagan.diagon.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Sipariş geçmişindeki tek satır; ürün görselleri satırda küçük önizleme olarak gösterilir. */
public record OrderSummaryResponse(
        UUID id,
        OrderStatus status,
        BigDecimal totalAmount,
        int itemCount,
        List<String> imageUrls,
        Instant createdAt) {

    static final int MAX_PREVIEW_IMAGES = 3;

    static OrderSummaryResponse from(Order order) {
        return new OrderSummaryResponse(order.getId(), order.getStatus(), order.getTotalAmount(),
                order.itemCount(), order.previewImageUrls(MAX_PREVIEW_IMAGES), order.getCreatedAt());
    }
}
