package com.selimcagan.diagon.catalog;

import com.selimcagan.diagon.common.exception.BusinessException;
import com.selimcagan.diagon.common.exception.NotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Ürün iş kuralları. Satıcı metotları satıcı kimliğini alır ve
 * sadece o satıcının ürünleri üzerinde çalışır.
 */
@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryService categoryService;

    public ProductService(ProductRepository productRepository, CategoryService categoryService) {
        this.productRepository = productRepository;
        this.categoryService = categoryService;
    }

    /** Herkese açık ürün detayı; pasif ürün "bulunamadı" olarak döner. */
    @Transactional(readOnly = true)
    public ProductResponse getActive(UUID productId) {
        return ProductResponse.from(productRepository.findByIdAndActiveTrue(productId)
                .orElseThrow(() -> new NotFoundException("Ürün bulunamadı")));
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> listOwn(UUID sellerId) {
        return productRepository.findAllBySellerIdOrderByCreatedAtDesc(sellerId).stream()
                .map(ProductResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse getOwn(UUID sellerId, UUID productId) {
        return ProductResponse.from(findOwned(sellerId, productId));
    }

    /** Ürün ve varyantları tek seferde kaydedilir (cascade); biri hata verirse hiçbiri yazılmaz. */
    @Transactional
    public ProductResponse create(UUID sellerId, ProductCreateRequest request) {
        categoryService.requireExists(request.categoryId());
        Product product = new Product(sellerId, request.categoryId(), request.name(),
                request.description(), request.attributes());
        for (VariantRequest variant : request.variants()) {
            product.addVariant(variant.sku(), variant.name(), variant.price(), variant.attributes());
        }
        productRepository.save(product);
        flush();
        return ProductResponse.from(product);
    }

    @Transactional
    public ProductResponse update(UUID sellerId, UUID productId, ProductUpdateRequest request) {
        Product product = findOwned(sellerId, productId);
        categoryService.requireExists(request.categoryId());
        product.update(request.categoryId(), request.name(), request.description(),
                request.attributes(), request.active());
        flush();
        return ProductResponse.from(product);
    }

    /** Ürün zaten yönetilen (managed) durumda; yeni varyant flush sırasında cascade ile kaydedilir. */
    @Transactional
    public VariantResponse addVariant(UUID sellerId, UUID productId, VariantRequest request) {
        Product product = findOwned(sellerId, productId);
        ProductVariant variant = product.addVariant(request.sku(), request.name(), request.price(),
                request.attributes());
        flush();
        return VariantResponse.from(variant);
    }

    @Transactional
    public VariantResponse updateVariant(UUID sellerId, UUID productId, UUID variantId, VariantRequest request) {
        Product product = findOwned(sellerId, productId);
        ProductVariant variant = product.findVariant(variantId)
                .orElseThrow(() -> new NotFoundException("Varyant bulunamadı"));
        variant.update(request.sku(), request.name(), request.price(), request.attributes());
        flush();
        return VariantResponse.from(variant);
    }

    /** Sahiplik kontrolü: başkasının ürünü "bulunamadı" olarak döner. */
    private Product findOwned(UUID sellerId, UUID productId) {
        return productRepository.findByIdAndSellerId(productId, sellerId)
                .orElseThrow(() -> new NotFoundException("Ürün bulunamadı"));
    }

    /**
     * Değişiklikler hemen veritabanına gönderilir. Tablolardaki tek benzersizlik kuralı SKU'dur;
     * ihlal 500 yerine anlamlı bir hataya çevrilir.
     */
    private void flush() {
        try {
            productRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessException("SKU_TAKEN", "Bu SKU başka bir varyantta kullanılıyor");
        }
    }
}
