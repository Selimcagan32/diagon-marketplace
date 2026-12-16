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
 *
 * @param createdAt ürünün eklendiği an ("en yeni" sıralaması); bu alan eklenmeden önce yazılmış olaylarda null
 */
public record ProductChangedEvent(UUID productId, UUID sellerId, UUID categoryId, List<UUID> extraCategoryIds,
                                  String name, String description,
                                  Map<String, Object> attributes, String imageUrl, boolean active,
                                  List<Variant> variants, Instant createdAt, Instant occurredAt) {

    /** Bu alan eklenmeden önce yazılmış olaylarda ek kategori yoktur. */
    public ProductChangedEvent {
        extraCategoryIds = extraCategoryIds == null ? List.of() : List.copyOf(extraCategoryIds);
    }

    public record Variant(UUID variantId, String sku, String name, BigDecimal price) {
    }

    static ProductChangedEvent from(Product product) {
        List<Variant> variants = product.getVariants().stream()
                .map(v -> new Variant(v.getId(), v.getSku(), v.getName(), v.getPrice()))
                .toList();
        List<UUID> extraCategoryIds = product.getExtraCategoryIds().stream().sorted().toList();
        return new ProductChangedEvent(product.getId(), product.getSellerId(), product.getCategoryId(), extraCategoryIds,
                product.getName(), product.getDescription(), product.getAttributes(), product.getImageUrl(),
                product.isActive(), variants, product.getCreatedAt(), Instant.now());
    }
}
