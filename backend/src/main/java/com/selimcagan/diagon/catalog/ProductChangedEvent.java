package com.selimcagan.diagon.catalog;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * product.changed: ürün eklendi ya da değişti. Olay sadece "değişti" demez, ürünün son halini taşır;
 * dinleyen (arama indeksi) ürünü bu olaydan tek başına yazabilir, veritabanına sormaz.
 * Ürün pasife alındıysa active=false gelir.
 */
public record ProductChangedEvent(UUID productId, UUID sellerId, UUID categoryId, String name, String description,
                                  Map<String, Object> attributes, String imageUrl, boolean active,
                                  List<Variant> variants, Instant occurredAt) {

    public record Variant(UUID variantId, String sku, String name, BigDecimal price) {
    }

    static ProductChangedEvent from(Product product) {
        List<Variant> variants = product.getVariants().stream()
                .map(v -> new Variant(v.getId(), v.getSku(), v.getName(), v.getPrice()))
                .toList();
        return new ProductChangedEvent(product.getId(), product.getSellerId(), product.getCategoryId(),
                product.getName(), product.getDescription(), product.getAttributes(), product.getImageUrl(),
                product.isActive(), variants, Instant.now());
    }
}
