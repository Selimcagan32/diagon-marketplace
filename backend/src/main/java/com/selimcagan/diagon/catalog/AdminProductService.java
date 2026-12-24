package com.selimcagan.diagon.catalog;

import com.selimcagan.diagon.common.api.PageResponse;
import com.selimcagan.diagon.common.config.CacheNames;
import com.selimcagan.diagon.common.exception.NotFoundException;
import com.selimcagan.diagon.common.outbox.OutboxWriter;
import com.selimcagan.diagon.common.outbox.Topics;
import com.selimcagan.diagon.seller.SellerApi;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Admin'in ürün yönetimi: bütün satıcıların ürünleri (satışta olmayanlar dahil) ve ürünü satıştan
 * kaldırma. Kaldırılan ürün engellenir: satıcı yeniden satışa açamaz, sadece admin açabilir.
 * Ürün önbellekten silinir, arama indeksi için olay yazılır.
 */
@Service
public class AdminProductService {

    private static final int MAX_PAGE_SIZE = 50;

    private final ProductRepository productRepository;
    private final SellerApi sellerApi;
    private final OutboxWriter outboxWriter;

    public AdminProductService(ProductRepository productRepository, SellerApi sellerApi, OutboxWriter outboxWriter) {
        this.productRepository = productRepository;
        this.sellerApi = sellerApi;
        this.outboxWriter = outboxWriter;
    }

    /**
     * En yeniden eskiye ürünler. Sayfa numarası negatifse 0, sayfa boyutu 1 ile 50 arasına çekilir.
     *
     * @param query  ad içinde geçen metin (büyük-küçük harf fark etmez); boşsa hepsi
     * @param active true satıştakiler, false satışta olmayanlar (admin kaldırdı ya da satıcı kapattı), null hepsi
     */
    @Transactional(readOnly = true)
    public PageResponse<AdminProductResponse> list(String query, Boolean active, int page, int size) {
        String pattern = query == null || query.isBlank() ? null : "%" + query.strip().toLowerCase(Locale.ROOT) + "%";
        Page<AdminProductResponse> result = productRepository.findForAdmin(pattern == null, pattern == null ? "" : pattern,
                active == null, active == null || active,
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                        Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));
        Map<UUID, String> names = result.isEmpty() ? Map.of()
                : sellerApi.findStoreNames(result.getContent().stream()
                        .map(AdminProductResponse::sellerId)
                        .collect(Collectors.toSet()));
        List<AdminProductResponse> content = result.getContent().stream()
                .map(product -> product.withStoreName(names.get(product.sellerId())))
                .toList();
        return new PageResponse<>(content, result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages());
    }

    @CacheEvict(cacheNames = CacheNames.PRODUCTS, key = "#productId")
    @Transactional
    public void setActive(UUID productId, boolean active) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new NotFoundException("Ürün bulunamadı"));
        // Satıcının kendi kapattığı ürün de engellenebilir; sadece durumu hiç değişmeyen istek atlanır.
        if (active ? product.isActive() : product.isBlockedByAdmin()) {
            return;
        }
        if (active) {
            product.unblock();
        } else {
            product.block();
        }
        try {
            productRepository.flush();
        } catch (OptimisticLockingFailureException ex) {
            throw ProductService.concurrentUpdate();
        }
        outboxWriter.append(Topics.PRODUCT_CHANGED, product.getId().toString(), ProductChangedEvent.from(product));
    }
}
