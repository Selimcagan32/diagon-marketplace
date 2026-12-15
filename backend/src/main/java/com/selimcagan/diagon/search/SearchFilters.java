package com.selimcagan.diagon.search;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Arama süzgeçleri; her biri boş bırakılabilir.
 *
 * @param categoryId verilirse sadece bu kategori ve alt kategorilerindeki ürünler
 * @param brands     verilirse sadece bu markalardan biri (birden fazla marka "veya" ile birleşir)
 * @param minPrice   en düşük fiyat (dahil)
 * @param maxPrice   en yüksek fiyat (dahil)
 */
public record SearchFilters(UUID categoryId, List<String> brands, BigDecimal minPrice, BigDecimal maxPrice) {

    public SearchFilters {
        brands = brands == null ? List.of() : brands.stream().map(String::strip).filter(b -> !b.isEmpty()).toList();
    }

    public static SearchFilters none() {
        return new SearchFilters(null, List.of(), null, null);
    }

    public static SearchFilters category(UUID categoryId) {
        return new SearchFilters(categoryId, List.of(), null, null);
    }
}
