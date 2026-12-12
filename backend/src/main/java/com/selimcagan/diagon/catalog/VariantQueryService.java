package com.selimcagan.diagon.catalog;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * CatalogApi'nin uygulaması: diğer modüllerin varyant ve ürün okumaları.
 */
@Service
public class VariantQueryService implements CatalogApi {

    private final ProductVariantRepository variantRepository;
    private final ProductRepository productRepository;
    private final CategoryService categoryService;

    public VariantQueryService(ProductVariantRepository variantRepository, ProductRepository productRepository,
                               CategoryService categoryService) {
        this.variantRepository = variantRepository;
        this.productRepository = productRepository;
        this.categoryService = categoryService;
    }

    @Override
    public Set<UUID> findCategoryWithDescendants(UUID categoryId) {
        return categoryService.withDescendants(categoryId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductChangedEvent> findActiveProductSnapshots() {
        return productRepository.findAllByActiveTrue().stream()
                .map(ProductChangedEvent::from)
                .toList();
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
