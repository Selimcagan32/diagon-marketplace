package com.selimcagan.diagon.catalog;

import com.selimcagan.diagon.common.api.PageResponse;
import com.selimcagan.diagon.common.config.CacheNames;
import com.selimcagan.diagon.common.exception.BusinessException;
import com.selimcagan.diagon.common.exception.NotFoundException;
import com.selimcagan.diagon.common.outbox.OutboxWriter;
import com.selimcagan.diagon.common.outbox.Topics;
import com.selimcagan.diagon.seller.SellerApi;
import com.selimcagan.diagon.seller.StoreSummary;
import com.selimcagan.diagon.stock.StockApi;
import com.selimcagan.diagon.stock.StockLevel;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Ürün iş kuralları. Satıcı metotları satıcı kimliğini alır ve
 * sadece o satıcının ürünleri üzerinde çalışır.
 */
@Service
public class ProductService {

    private static final int MAX_PAGE_SIZE = 50;

    /** Marka süzgecinde en fazla kaç marka gösterilir (en çok ürünü olanlar); aramayla aynı. */
    static final int MAX_BRANDS = 30;

    /** Kapalı "in" süzgeçleri için yer tutucu kimlik; hiçbir kayıtla eşleşmez. */
    private static final UUID NO_ID = new UUID(0, 0);

    private final ProductRepository productRepository;
    private final CategoryService categoryService;
    private final StockApi stockApi;
    private final OutboxWriter outboxWriter;
    private final SellerApi sellerApi;
    private final StoreNames storeNames;

    public ProductService(ProductRepository productRepository, CategoryService categoryService, StockApi stockApi,
                          OutboxWriter outboxWriter, SellerApi sellerApi,
                          StoreNames storeNames) {
        this.productRepository = productRepository;
        this.categoryService = categoryService;
        this.stockApi = stockApi;
        this.outboxWriter = outboxWriter;
        this.sellerApi = sellerApi;
        this.storeNames = storeNames;
    }

    /**
     * Herkese açık ürün detayı; pasif ürün "bulunamadı" olarak döner.
     * Cevap Redis'te önbelleğe alınır; hata (404) önbelleğe girmez.
     */
    @Cacheable(cacheNames = CacheNames.PRODUCTS, key = "#productId")
    @Transactional(readOnly = true)
    public ProductResponse getActive(UUID productId) {
        Product product = productRepository.findByIdAndActiveTrue(productId)
                .orElseThrow(() -> new NotFoundException("Ürün bulunamadı"));
        return ProductResponse.from(product, store(product.getSellerId()));
    }

    /**
     * Aktif ürünün varyantlarının stok durumu. Stok sık değiştiği için önbellekteki ürün cevabına
     * konmaz, her istekte okunur.
     */
    @Transactional(readOnly = true)
    public List<VariantAvailability> getAvailability(UUID productId) {
        Product product = productRepository.findByIdAndActiveTrue(productId)
                .orElseThrow(() -> new NotFoundException("Ürün bulunamadı"));
        return product.getVariants().stream()
                .map(variant -> VariantAvailability.of(variant.getId(), stockApi.getLevel(variant.getId()).available()))
                .toList();
    }

    /**
     * Herkese açık liste, süzgeçlerle (kategori, marka, fiyat, satıcı). Sayfa numarası negatifse 0, sayfa boyutu 1 ile 50 arasına çekilir;
     * istemci tek istekte bütün tabloyu isteyemez.
     */
    @Transactional(readOnly = true)
    public PageResponse<ProductSummaryResponse> listActive(ProductFilters filters, ProductSort sort, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), sort.toSort());
        Set<UUID> categoryIds = categoryIds(filters.categoryId());
        List<String> brands = filters.brands();
        List<String> authors = filters.authors();
        List<String> publishers = filters.publishers();
        // "in" boş listeyle yazılamaz; süzgeç kapalıyken yer tutucu bir değer gider, bayrak onu devre dışı bırakır.
        PageResponse<ProductSummaryResponse> result = PageResponse.from(productRepository.findActiveSummaries(
                categoryIds.isEmpty(), categoryIds.isEmpty() ? Set.of(NO_ID) : categoryIds,
                brands.isEmpty(), brands.isEmpty() ? List.of("") : brands,
                authors.isEmpty(), authors.isEmpty() ? List.of("") : authors,
                publishers.isEmpty(), publishers.isEmpty() ? List.of("") : publishers,
                filters.minPrice(), filters.maxPrice(),
                filters.sellerId() == null, filters.sellerId() == null ? NO_ID : filters.sellerId(), pageable));
        return new PageResponse<>(storeNames.fill(result.content()), result.page(), result.size(),
                result.totalElements(), result.totalPages());
    }

    /** Kategorideki (alt kategoriler dahil) aktif ürünlerin markaları; kategori yoksa bütün katalog. */
    @Transactional(readOnly = true)
    public List<BrandCountResponse> listBrands(UUID categoryId) {
        Set<UUID> categoryIds = categoryIds(categoryId);
        return productRepository.countActiveByBrand(categoryIds.isEmpty(),
                categoryIds.isEmpty() ? Set.of(NO_ID) : categoryIds, PageRequest.of(0, MAX_BRANDS));
    }

    /** Kategorideki (alt kategoriler dahil) aktif ürünlerin verilen özellikteki değerleri, ürün sayılarıyla. */
    @Transactional(readOnly = true)
    public List<BrandCountResponse> listFacet(FacetAttribute attribute, UUID categoryId) {
        if (attribute == FacetAttribute.MARKA) {
            return listBrands(categoryId);
        }
        Set<UUID> categoryIds = categoryIds(categoryId);
        return productRepository.countActiveByAttribute(attribute.key(), categoryIds.isEmpty(),
                        categoryIds.isEmpty() ? Set.of(NO_ID) : categoryIds, MAX_BRANDS).stream()
                .map(row -> new BrandCountResponse((String) row[0], ((Number) row[1]).longValue()))
                .toList();
    }

    private StoreSummary store(UUID sellerId) {
        return sellerApi.findStore(sellerId).orElse(null);
    }

    private Set<UUID> categoryIds(UUID categoryId) {
        return categoryId == null ? Set.of() : categoryService.withDescendants(categoryId);
    }

    @Transactional(readOnly = true)
    public List<SellerProductRow> listOwn(UUID sellerId) {
        List<Product> products = productRepository.findAllBySellerIdOrderByCreatedAtDesc(sellerId);
        // Bütün varyantların stoğu tek sorguda okunur; ürün başına ayrı sorgu atılmaz.
        Map<UUID, StockLevel> levels = stockApi.getLevels(products.stream()
                .flatMap(product -> product.getVariants().stream())
                .map(ProductVariant::getId)
                .toList());
        return products.stream().map(product -> toRow(product, levels)).toList();
    }

    private static SellerProductRow toRow(Product product, Map<UUID, StockLevel> levels) {
        List<ProductVariant> variants = product.getVariants();
        List<Integer> available = variants.stream().map(variant -> levels.get(variant.getId()).available()).toList();
        return new SellerProductRow(
                product.getId(),
                product.getName(),
                product.getImageUrl(),
                product.getCategoryId(),
                variants.stream().map(ProductVariant::getSku).toList(),
                variants.stream().map(ProductVariant::getPrice).min(Comparator.naturalOrder()).orElse(null),
                variants.stream().map(ProductVariant::getPrice).max(Comparator.naturalOrder()).orElse(null),
                variants.size(),
                available.stream().mapToInt(Integer::intValue).sum(),
                (int) available.stream().filter(count -> count == 0).count(),
                product.isActive(),
                product.isBlockedByAdmin(),
                product.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public ProductResponse getOwn(UUID sellerId, UUID productId) {
        return ProductResponse.from(findOwned(sellerId, productId), store(sellerId));
    }

    /** Ürün ve varyantları tek seferde kaydedilir (cascade); biri hata verirse hiçbiri yazılmaz. */
    @Transactional
    public ProductResponse create(UUID sellerId, ProductCreateRequest request) {
        categoryService.requireLeaf(request.categoryId());
        Product product = new Product(sellerId, request.categoryId(), request.name(),
                request.description(), request.attributes(), request.imageUrl());
        for (VariantRequest variant : request.variants()) {
            product.addVariant(variant.sku(), variant.name(), variant.price(), variant.attributes());
        }
        productRepository.save(product);
        flush();
        appendChanged(product);
        return ProductResponse.from(product, store(sellerId));
    }

    @CacheEvict(cacheNames = CacheNames.PRODUCTS, key = "#productId")
    @Transactional
    public ProductResponse update(UUID sellerId, UUID productId, ProductUpdateRequest request) {
        Product product = findOwned(sellerId, productId);
        categoryService.requireLeaf(request.categoryId());
        product.update(request.categoryId(), request.name(), request.description(),
                request.attributes(), request.imageUrl(), request.active());
        flush();
        appendChanged(product);
        return ProductResponse.from(product, store(sellerId));
    }

    /** Ürün zaten yönetilen (managed) durumda; yeni varyant flush sırasında cascade ile kaydedilir. */
    @CacheEvict(cacheNames = CacheNames.PRODUCTS, key = "#productId")
    @Transactional
    public VariantResponse addVariant(UUID sellerId, UUID productId, VariantRequest request) {
        Product product = findOwned(sellerId, productId);
        ProductVariant variant = product.addVariant(request.sku(), request.name(), request.price(),
                request.attributes());
        flush();
        appendChanged(product);
        return VariantResponse.from(variant);
    }

    @CacheEvict(cacheNames = CacheNames.PRODUCTS, key = "#productId")
    @Transactional
    public VariantResponse updateVariant(UUID sellerId, UUID productId, UUID variantId, VariantRequest request) {
        Product product = findOwned(sellerId, productId);
        ProductVariant variant = product.findVariant(variantId)
                .orElseThrow(() -> new NotFoundException("Varyant bulunamadı"));
        product.updateVariant(variant, request.sku(), request.name(), request.price(), request.attributes());
        flush();
        appendChanged(product);
        return VariantResponse.from(variant);
    }

    @Transactional(readOnly = true)
    public StockLevel getVariantStock(UUID sellerId, UUID productId, UUID variantId) {
        return stockApi.getLevel(findOwnedVariant(sellerId, productId, variantId).getId());
    }

    /** Sahiplik catalog'da kontrol edilir; stok modülü varyantın kime ait olduğunu bilmez. */
    @Transactional
    public StockLevel updateVariantStock(UUID sellerId, UUID productId, UUID variantId, int quantity) {
        return stockApi.setQuantity(findOwnedVariant(sellerId, productId, variantId).getId(), quantity);
    }

    private ProductVariant findOwnedVariant(UUID sellerId, UUID productId, UUID variantId) {
        return findOwned(sellerId, productId).findVariant(variantId)
                .orElseThrow(() -> new NotFoundException("Varyant bulunamadı"));
    }

    /** Ürünün son hali, değişiklikle aynı transaction'da outbox'a yazılır (arama indeksi için). */
    private void appendChanged(Product product) {
        outboxWriter.append(Topics.PRODUCT_CHANGED, product.getId().toString(), ProductChangedEvent.from(product));
    }

    /** Sahiplik kontrolü: başkasının ürünü "bulunamadı" olarak döner. */
    private Product findOwned(UUID sellerId, UUID productId) {
        return productRepository.findByIdAndSellerId(productId, sellerId)
                .orElseThrow(() -> new NotFoundException("Ürün bulunamadı"));
    }

    /**
     * Değişiklikler hemen veritabanına gönderilir. Tablolardaki tek benzersizlik kuralı SKU'dur;
     * ihlal 500 yerine anlamlı bir hataya çevrilir. Ürünü bu arada başka bir istek değiştirdiyse 409 döner.
     */
    private void flush() {
        try {
            productRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessException("SKU_TAKEN", "Bu SKU başka bir varyantta kullanılıyor");
        } catch (OptimisticLockingFailureException ex) {
            throw concurrentUpdate();
        }
    }

    static BusinessException concurrentUpdate() {
        return new BusinessException("PRODUCT_CONCURRENT_UPDATE",
                "Ürün aynı anda değiştirildi, sayfayı yenileyip tekrar deneyin");
    }
}
