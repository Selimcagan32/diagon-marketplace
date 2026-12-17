package com.selimcagan.diagon.order;

import com.selimcagan.diagon.catalog.CatalogApi;
import com.selimcagan.diagon.catalog.ProductSummaryResponse;
import com.selimcagan.diagon.common.config.CacheNames;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Ana sayfadaki "Çok satanlar": ödenmiş siparişlerde en çok adet satılan ürünler.
 * Satış verisi sipariş modülünde olduğu için sorgu burada; ürün kartları katalogdan gelir.
 * Liste bütün satışları toplayan bir sorgudur, her istekte çalıştırılmaz: Redis'te 5 dakika saklanır.
 */
@Service
public class BestSellerService {

    static final int SIZE = 12;

    /** Bundan az ürün satıldıysa bölüm gösterilmez; yarım bir liste hiç olmamasından kötü görünür. */
    static final int MIN_PRODUCTS = 4;

    /** Satıştan kaldırılmış ürünler elendikten sonra 12 ürün kalsın diye fazlası istenir. */
    private static final int CANDIDATES = SIZE * 2;

    private final SubOrderRepository subOrderRepository;
    private final CatalogApi catalogApi;

    public BestSellerService(SubOrderRepository subOrderRepository, CatalogApi catalogApi) {
        this.subOrderRepository = subOrderRepository;
        this.catalogApi = catalogApi;
    }

    /** En çok satan en fazla 12 aktif ürün, çoktan aza; 4'ten az ürün satıldıysa boş liste. */
    @Cacheable(cacheNames = CacheNames.BEST_SELLERS, key = "'home'")
    @Transactional(readOnly = true)
    public List<ProductSummaryResponse> bestSellers() {
        List<UUID> productIds = subOrderRepository.findBestSellingProductIds(CANDIDATES);
        List<ProductSummaryResponse> products = catalogApi.findActiveSummaries(productIds).stream()
                .limit(SIZE)
                .toList();
        return products.size() < MIN_PRODUCTS ? List.of() : products;
    }
}
