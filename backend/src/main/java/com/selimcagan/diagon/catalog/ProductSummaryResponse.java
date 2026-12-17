package com.selimcagan.diagon.catalog;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Liste sayfasındaki ürün kartı. Varyantların tamamı yerine en düşük fiyat döner;
 * ayrıntı için ürün detayı çağrılır.
 *
 * @param brand     ürün özelliklerindeki "marka"; yoksa null
 * @param author    kitaplarda "yazar" özelliği; yoksa null
 * @param storeName satıcının mağaza adı; sorgudan sonra satıcı modülünden doldurulur
 */
public record ProductSummaryResponse(
        UUID id,
        String name,
        UUID categoryId,
        String imageUrl,
        BigDecimal minPrice,
        Instant createdAt,
        String brand,
        String author,
        UUID sellerId,
        String storeName
) {

    /** Sorgunun kullandığı constructor; mağaza adı katalog tablosunda yoktur, sonra eklenir. */
    public ProductSummaryResponse(UUID id, String name, UUID categoryId, String imageUrl, BigDecimal minPrice,
                                  Instant createdAt, String brand, String author, UUID sellerId) {
        this(id, name, categoryId, imageUrl, minPrice, createdAt, brand, author, sellerId, null);
    }

    ProductSummaryResponse withStoreName(String storeName) {
        return new ProductSummaryResponse(id, name, categoryId, imageUrl, minPrice, createdAt, brand, author, sellerId,
                storeName);
    }
}
