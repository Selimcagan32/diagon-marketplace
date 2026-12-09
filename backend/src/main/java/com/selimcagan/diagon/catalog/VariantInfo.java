package com.selimcagan.diagon.catalog;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Satılabilir bir varyantın diğer modüllere verilen özeti (sepet, sipariş).
 * Entity dışarı çıkmaz; fiyat ve ad her okumada katalogdan güncel gelir.
 */
public record VariantInfo(
        UUID variantId,
        UUID productId,
        UUID sellerId,
        String productName,
        String variantName,
        BigDecimal price,
        String imageUrl) {

    static VariantInfo from(ProductVariant variant) {
        Product product = variant.getProduct();
        return new VariantInfo(variant.getId(), product.getId(), product.getSellerId(), product.getName(),
                variant.getName(), variant.getPrice(), product.getImageUrl());
    }
}
