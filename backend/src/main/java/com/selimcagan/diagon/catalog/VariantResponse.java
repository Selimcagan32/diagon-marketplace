package com.selimcagan.diagon.catalog;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/**
 * API'nin döndürdüğü varyant bilgisi.
 */
public record VariantResponse(UUID id, String sku, String name, BigDecimal price, Map<String, Object> attributes) {

    public static VariantResponse from(ProductVariant variant) {
        return new VariantResponse(variant.getId(), variant.getSku(), variant.getName(),
                variant.getPrice(), variant.getAttributes());
    }
}
