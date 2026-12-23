package com.selimcagan.diagon.catalog;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Satıcı panelindeki ürün tablosunun bir satırı: fiyat aralığı ve varyantların toplam stoğu.
 *
 * @param skus             aramada stok koduyla bulunabilsin diye varyantların SKU'ları
 * @param available        bütün varyantlarda satılabilir toplam adet
 * @param soldOutVariants  satılabilir adedi 0 olan varyant sayısı
 * @param blockedByAdmin   admin satıştan kaldırdı mı; true ise satıcı yeniden satışa açamaz
 */
public record SellerProductRow(
        UUID id,
        String name,
        String imageUrl,
        UUID categoryId,
        List<String> skus,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        int variantCount,
        int available,
        int soldOutVariants,
        boolean active,
        boolean blockedByAdmin,
        Instant createdAt
) {
}
