package com.selimcagan.diagon.catalog;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Satıcının bir varyant için girdiği depodaki toplam adet.
 */
public record StockUpdateRequest(
        @NotNull @Min(0) @Max(1_000_000) Integer quantity
) {
}
