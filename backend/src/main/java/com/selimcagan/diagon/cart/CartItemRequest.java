package com.selimcagan.diagon.cart;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** Sepete ekleme: verilen adet sepetteki adede eklenir. */
public record CartItemRequest(
        @NotNull UUID variantId,
        @NotNull @Min(1) @Max(CartService.MAX_QUANTITY_PER_ITEM) Integer quantity) {
}
