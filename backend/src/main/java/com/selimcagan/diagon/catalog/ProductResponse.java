package com.selimcagan.diagon.catalog;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * API'nin döndürdüğü ürün bilgisi, varyantlarıyla birlikte.
 *
 * @param storeName satıcının mağaza adı; satıcı bulunamazsa null
 */
public record ProductResponse(
        UUID id,
        UUID sellerId,
        String storeName,
        UUID categoryId,
        String name,
        String description,
        String imageUrl,
        Map<String, Object> attributes,
        boolean active,
        List<VariantResponse> variants,
        Instant createdAt
) {

    public static ProductResponse from(Product product, String storeName) {
        return new ProductResponse(
                product.getId(),
                product.getSellerId(),
                storeName,
                product.getCategoryId(),
                product.getName(),
                product.getDescription(),
                product.getImageUrl(),
                product.getAttributes(),
                product.isActive(),
                product.getVariants().stream().map(VariantResponse::from).toList(),
                product.getCreatedAt());
    }
}
