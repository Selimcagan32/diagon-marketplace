package com.selimcagan.diagon.catalog;

import java.util.UUID;

/**
 * Satıcı panelindeki "stoğu azalanlar" listesinin satırı.
 *
 * @param available satılabilir adet; 0 ise varyant tükenmiştir
 */
public record LowStockVariant(
        UUID productId,
        UUID variantId,
        String productName,
        String variantName,
        String imageUrl,
        int available) {
}
