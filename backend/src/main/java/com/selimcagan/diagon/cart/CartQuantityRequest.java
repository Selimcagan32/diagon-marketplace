package com.selimcagan.diagon.cart;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Sepetteki kalemin adedini doğrudan ayarlar. */
public record CartQuantityRequest(@NotNull @Min(1) @Max(CartService.MAX_QUANTITY_PER_ITEM) Integer quantity) {
}
