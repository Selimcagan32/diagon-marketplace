package com.selimcagan.diagon.catalog;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Liste sayfasındaki ürün kartı. Varyantların tamamı yerine en düşük fiyat döner;
 * ayrıntı için ürün detayı çağrılır.
 */
public record ProductSummaryResponse(
        UUID id,
        String name,
        UUID categoryId,
        String imageUrl,
        BigDecimal minPrice,
        Instant createdAt
) {
}
