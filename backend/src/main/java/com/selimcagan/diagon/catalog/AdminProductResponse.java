package com.selimcagan.diagon.catalog;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Yönetim panelindeki ürün satırı: satışta olmayan ürünler de listelenir.
 *
 * @param storeName satıcının mağaza adı; sorgudan sonra satıcı modülünden doldurulur
 * @param minPrice  en ucuz varyantın fiyatı; varyantı yoksa null
 */
public record AdminProductResponse(
        UUID id,
        String name,
        String imageUrl,
        UUID categoryId,
        UUID sellerId,
        String storeName,
        BigDecimal minPrice,
        boolean active,
        Instant createdAt
) {

    /** Sorgunun kullandığı constructor; mağaza adı katalog tablosunda yoktur. */
    public AdminProductResponse(UUID id, String name, String imageUrl, UUID categoryId, UUID sellerId,
                                BigDecimal minPrice, boolean active, Instant createdAt) {
        this(id, name, imageUrl, categoryId, sellerId, null, minPrice, active, createdAt);
    }

    AdminProductResponse withStoreName(String storeName) {
        return new AdminProductResponse(id, name, imageUrl, categoryId, sellerId, storeName, minPrice, active,
                createdAt);
    }
}
