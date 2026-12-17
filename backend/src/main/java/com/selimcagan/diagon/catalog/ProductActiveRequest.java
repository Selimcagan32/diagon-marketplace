package com.selimcagan.diagon.catalog;

import jakarta.validation.constraints.NotNull;

/** Admin'in ürünü satıştan kaldırması ya da yeniden açması. */
public record ProductActiveRequest(@NotNull Boolean active) {
}
