package com.selimcagan.diagon.catalog;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * CatalogApi'nin uygulaması: diğer modüllerin varyant okumaları.
 */
@Service
public class VariantQueryService implements CatalogApi {

    private final ProductVariantRepository variantRepository;

    public VariantQueryService(ProductVariantRepository variantRepository) {
        this.variantRepository = variantRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, VariantInfo> findPurchasableVariants(Collection<UUID> variantIds) {
        if (variantIds.isEmpty()) {
            return Map.of();
        }
        return variantRepository.findPurchasableByIds(variantIds).stream()
                .map(VariantInfo::from)
                .collect(Collectors.toMap(VariantInfo::variantId, Function.identity()));
    }
}
