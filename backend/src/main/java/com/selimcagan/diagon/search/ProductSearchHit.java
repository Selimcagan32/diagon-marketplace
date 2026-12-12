package com.selimcagan.diagon.search;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Arama sonucundaki ürün kartı; alanları ürün listesindeki kartla aynı adlardadır
 * (arayüz iki listeyi aynı bileşenle gösterir).
 */
public record ProductSearchHit(UUID id, String name, UUID categoryId, String imageUrl, BigDecimal minPrice) {

    static ProductSearchHit from(ProductDocument document) {
        return new ProductSearchHit(document.productId(), document.name(), document.categoryId(),
                document.imageUrl(), document.minPrice());
    }
}
