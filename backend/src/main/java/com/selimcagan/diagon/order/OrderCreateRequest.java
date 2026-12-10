package com.selimcagan.diagon.order;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** Sipariş kullanıcının sepetinden oluşur; istekte sadece teslimat adresi seçilir. */
public record OrderCreateRequest(@NotNull UUID addressId) {
}
