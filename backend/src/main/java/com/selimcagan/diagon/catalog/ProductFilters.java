package com.selimcagan.diagon.catalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Herkese açık ürün listesinin süzgeçleri; hepsi isteğe bağlıdır.
 * Marka, yazar ve yayınevi listelerinde değerlerden biri tutsa yeter; farklı süzgeçlerin hepsi tutmalı.
 * Fiyat, ürünün en ucuz varyantının fiyatıdır (listede görünen fiyat). sellerId mağaza sayfasının ürünleridir.
 */
public record ProductFilters(UUID categoryId, List<String> brands, List<String> authors, List<String> publishers,
                             BigDecimal minPrice, BigDecimal maxPrice, UUID sellerId) {

    public ProductFilters {
        brands = clean(brands);
        authors = clean(authors);
        publishers = clean(publishers);
    }

    public ProductFilters(UUID categoryId, List<String> brands, BigDecimal minPrice, BigDecimal maxPrice, UUID sellerId) {
        this(categoryId, brands, List.of(), List.of(), minPrice, maxPrice, sellerId);
    }

    private static List<String> clean(List<String> values) {
        return values == null ? List.of() : values.stream()
                .filter(value -> value != null && !value.isBlank())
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
