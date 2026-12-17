package com.selimcagan.diagon.search;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Arama sonucundaki ürün kartı; alanları ürün listesindeki kartla aynı adlardadır
 * (arayüz iki listeyi aynı bileşenle gösterir).
 *
 * @param storeName satıcının mağaza adı; indekste yoktur, sonuç dönerken satıcı modülünden eklenir
 */
public record ProductSearchHit(UUID id, String name, UUID categoryId, String imageUrl, BigDecimal minPrice,
                               String brand, UUID sellerId, String storeName) {

    static ProductSearchHit from(ProductDocument document, String storeName) {
        return new ProductSearchHit(document.productId(), document.name(), document.categoryId(),
                document.imageUrl(), document.minPrice(), document.brand(), document.sellerId(), storeName);
    }
}
