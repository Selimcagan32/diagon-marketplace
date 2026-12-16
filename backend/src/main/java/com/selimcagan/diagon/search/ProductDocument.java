package com.selimcagan.diagon.search;

import com.selimcagan.diagon.catalog.ProductChangedEvent;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Ürün indeksindeki belge; alanları search/product-index.json ile birebir aynıdır
 * (indeks "strict": tanımsız alan gelirse yazma reddedilir).
 *
 * @param extraCategoryIds ana kategori dışında listelendiği kategoriler (kategori süzgecinde sayılır)
 * @param brand     "marka" özelliği; yoksa null
 * @param minPrice  en ucuz varyantın fiyatı (listede gösterilen fiyat)
 * @param updatedAt olayın oluştuğu an (ISO-8601)
 */
public record ProductDocument(UUID productId, UUID sellerId, UUID categoryId, List<UUID> extraCategoryIds,
                              String name, String brand,
                              String description, String imageUrl, BigDecimal minPrice, String updatedAt) {

    private static final String BRAND_ATTRIBUTE = "marka";

    static ProductDocument from(ProductChangedEvent event) {
        BigDecimal minPrice = event.variants().stream()
                .map(ProductChangedEvent.Variant::price)
                .min(Comparator.naturalOrder())
                .orElse(null);
        Object brand = event.attributes() == null ? null : event.attributes().get(BRAND_ATTRIBUTE);
        return new ProductDocument(event.productId(), event.sellerId(), event.categoryId(),
                event.extraCategoryIds(), event.name(),
                brand == null ? null : brand.toString(), event.description(), event.imageUrl(), minPrice,
                event.occurredAt().toString());
    }
}
