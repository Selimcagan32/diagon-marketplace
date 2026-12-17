package com.selimcagan.diagon.catalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Herkese açık ürün listesinin süzgeçleri; hepsi isteğe bağlıdır.
 * Fiyat, ürünün en ucuz varyantının fiyatıdır (listede görünen fiyat). sellerId mağaza sayfasının ürünleridir.
 */
public record ProductFilters(UUID categoryId, List<String> brands, BigDecimal minPrice, BigDecimal maxPrice,
                             UUID sellerId) {

    public ProductFilters {
        brands = brands == null ? List.of() : brands.stream()
                .filter(brand -> brand != null && !brand.isBlank())
                .map(String::strip)
                .distinct()
                .toList();
    }

    public static ProductFilters none() {
        return new ProductFilters(null, List.of(), null, null, null);
    }

    public static ProductFilters category(UUID categoryId) {
        return new ProductFilters(categoryId, List.of(), null, null, null);
    }
}
