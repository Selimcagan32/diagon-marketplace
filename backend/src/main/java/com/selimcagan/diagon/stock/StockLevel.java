package com.selimcagan.diagon.stock;

import java.util.UUID;

/**
 * Bir varyantın stok durumu; stok modülü dışarıya entity yerine bunu verir.
 *
 * @param quantity  depodaki toplam adet
 * @param reserved  ödemesi beklenen siparişlere ayrılmış adet
 * @param available satılabilir adet (quantity - reserved)
 */
public record StockLevel(UUID variantId, int quantity, int reserved, int available) {

    static StockLevel from(Stock stock) {
        return new StockLevel(stock.getVariantId(), stock.getQuantity(), stock.getReserved(), stock.available());
    }

    /** Stok kaydı olmayan varyant: hiç stok girilmemiş, satılamaz. */
    static StockLevel empty(UUID variantId) {
        return new StockLevel(variantId, 0, 0, 0);
    }
}
