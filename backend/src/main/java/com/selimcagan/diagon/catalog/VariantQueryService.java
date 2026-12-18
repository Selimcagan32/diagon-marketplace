package com.selimcagan.diagon.catalog;

import com.selimcagan.diagon.stock.StockApi;
import com.selimcagan.diagon.stock.StockLevel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
    private final StoreNames storeNames;
    private final StockApi stockApi;

    public VariantQueryService(ProductVariantRepository variantRepository, ProductRepository productRepository,
                               CategoryService categoryService, StoreNames storeNames, StockApi stockApi) {
        this.variantRepository = variantRepository;
        this.productRepository = productRepository;
        this.categoryService = categoryService;
        this.storeNames = storeNames;
        this.stockApi = stockApi;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LowStockVariant> findLowStockVariants(UUID sellerId, int limit) {
        List<Product> products = productRepository.findAllBySellerIdOrderByCreatedAtDesc(sellerId).stream()
                .filter(Product::isActive)
                .toList();
        // Stok ayrı modülde; bütün varyantların stoğu tek sorguda okunur.
        Map<UUID, StockLevel> levels = stockApi.getLevels(products.stream()
                .flatMap(p -> p.getVariants().stream())
                .map(ProductVariant::getId)
                .toList());
        return products.stream()
                .flatMap(p -> p.getVariants().stream().map(v -> new LowStockVariant(p.getId(), v.getId(),
                        p.getName(), v.getName(), p.getImageUrl(), levels.get(v.getId()).available())))
                .filter(v -> v.available() <= VariantAvailability.LOW_STOCK_LIMIT)
                .sorted(Comparator.comparingInt(LowStockVariant::available)
                        .thenComparing(LowStockVariant::productName)
                        .thenComparing(LowStockVariant::variantName))
                .limit(limit)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public long countActiveProducts() {
        return productRepository.countByActiveTrue();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, Long> countActiveProductsBySeller() {
        return productRepository.countActiveBySeller().stream()
                .collect(Collectors.toMap(ProductRepository.SellerProductCount::getSellerId,
                        ProductRepository.SellerProductCount::getCount));
    }

    @Override
    public Set<UUID> findCategoryWithDescendants(UUID categoryId) {
        return categoryService.withDescendants(categoryId);
    }

    @Override
    public List<String> findCategoryNamesWithAncestors(Collection<UUID> categoryIds) {
        return categoryService.namesWithAncestors(categoryIds);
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
    public List<ProductSummaryResponse> findActiveSummaries(List<UUID> productIds) {
        if (productIds.isEmpty()) {
            return List.of();
        }
        // Veritabanı sırası rastgeledir; sonuç istenen sıraya (öneri skoruna) göre dizilir.
        Map<UUID, ProductSummaryResponse> byId = productRepository.findActiveSummariesByIds(productIds).stream()
                .collect(Collectors.toMap(ProductSummaryResponse::id, Function.identity()));
        return storeNames.fill(productIds.stream()
                .distinct()
                .map(byId::get)
                .filter(Objects::nonNull)
                .toList());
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
