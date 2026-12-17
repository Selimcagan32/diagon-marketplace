package com.selimcagan.diagon.catalog;

import java.util.UUID;

/**
 * Ürün sayfasında bir varyantın stok durumu. Müşteriye depodaki adet gösterilmez; yalnızca
 * stok azaldığında kalan adet söylenir ("Son 3 ürün").
 *
 * @param remaining sadece LOW durumunda dolu; diğerlerinde null
 */
public record VariantAvailability(UUID variantId, Status status, Integer remaining) {

    /** Bu adet ve altı "az" sayılır. */
    static final int LOW_STOCK_LIMIT = 5;

    public enum Status { IN_STOCK, LOW, OUT_OF_STOCK }

    static VariantAvailability of(UUID variantId, int available) {
        if (available <= 0) {
            return new VariantAvailability(variantId, Status.OUT_OF_STOCK, null);
        }
        if (available <= LOW_STOCK_LIMIT) {
            return new VariantAvailability(variantId, Status.LOW, available);
        }
        return new VariantAvailability(variantId, Status.IN_STOCK, null);
    }
}
