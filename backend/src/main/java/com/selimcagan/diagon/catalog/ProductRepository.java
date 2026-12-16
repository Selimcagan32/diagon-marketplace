package com.selimcagan.diagon.catalog;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Ürün tablosuna erişim. Satıcı sorguları satıcı kimliğini de içerir,
 * böylece bir satıcı başkasının ürününe ulaşamaz.
 */
public interface ProductRepository extends JpaRepository<Product, UUID> {

    /** Varyantlar aynı sorguda gelir; her ürün için ayrı varyant sorgusu atılmaz. */
    @EntityGraph(attributePaths = "variants")
    List<Product> findAllBySellerIdOrderByCreatedAtDesc(UUID sellerId);

    Optional<Product> findByIdAndSellerId(UUID id, UUID sellerId);

    Optional<Product> findByIdAndActiveTrue(UUID id);

    /** Bütün aktif ürünler, varyantlarıyla tek sorguda (arama indeksini doldurmak için). */
    @EntityGraph(attributePaths = "variants")
    List<Product> findAllByActiveTrue();

    boolean existsByCategoryId(UUID categoryId);

    /**
     * Herkese açık liste: aktif ürünler, her biri en ucuz varyantının fiyatıyla.
     * Süzgeçler isteğe bağlıdır; kullanılmayan süzgecin bayrağı true gelir (any...).
     * Marka, ürün özelliklerindeki "marka" alanıdır. Fiyat süzgeci en ucuz varyanta göre çalışır:
     * "en az X" = X'ten ucuz varyant yok, "en çok Y" = Y'den ucuz ya da eşit bir varyant var.
     * Fiyat şartları GROUP BY'dan önce alt sorguyla yazıldı ki sayım sorgusu da aynı şartları kullanabilsin.
     * Sıralama ve sayfa Pageable'dan gelir.
     */
    @Query(value = """
            select new com.selimcagan.diagon.catalog.ProductSummaryResponse(
                p.id, p.name, p.categoryId, p.imageUrl, min(v.price), p.createdAt)
            from Product p join p.variants v
            where p.active = true
              and (:anyCategory = true or p.categoryId in :categoryIds)
              and (:anyBrand = true or function('jsonb_extract_path_text', p.attributes, 'marka') in :brands)
              and (:minPrice is null or not exists (
                    select 1 from ProductVariant c where c.product = p and c.price < :minPrice))
              and (:maxPrice is null or exists (
                    select 1 from ProductVariant c where c.product = p and c.price <= :maxPrice))
            group by p.id, p.name, p.categoryId, p.imageUrl, p.createdAt
            """,
            countQuery = """
            select count(p) from Product p
            where p.active = true
              and (:anyCategory = true or p.categoryId in :categoryIds)
              and (:anyBrand = true or function('jsonb_extract_path_text', p.attributes, 'marka') in :brands)
              and (:minPrice is null or not exists (
                    select 1 from ProductVariant c where c.product = p and c.price < :minPrice))
              and (:maxPrice is null or exists (
                    select 1 from ProductVariant c where c.product = p and c.price <= :maxPrice))
            """)
    Page<ProductSummaryResponse> findActiveSummaries(@Param("anyCategory") boolean anyCategory,
                                                     @Param("categoryIds") Set<UUID> categoryIds,
                                                     @Param("anyBrand") boolean anyBrand,
                                                     @Param("brands") Collection<String> brands,
                                                     @Param("minPrice") BigDecimal minPrice,
                                                     @Param("maxPrice") BigDecimal maxPrice,
                                                     Pageable pageable);

    /**
     * Marka süzgecinin seçenekleri: verilen kategorilerdeki aktif ürünlerin markaları ve ürün sayıları,
     * en çok ürünü olan önce. Seçili marka ve fiyattan etkilenmez; böylece seçim yapınca liste değişmez.
     */
    @Query("""
            select new com.selimcagan.diagon.catalog.BrandCountResponse(
                cast(function('jsonb_extract_path_text', p.attributes, 'marka') as String), count(p))
            from Product p
            where p.active = true
              and (:anyCategory = true or p.categoryId in :categoryIds)
              and function('jsonb_extract_path_text', p.attributes, 'marka') is not null
            group by function('jsonb_extract_path_text', p.attributes, 'marka')
            order by count(p) desc, function('jsonb_extract_path_text', p.attributes, 'marka')
            """)
    List<BrandCountResponse> countActiveByBrand(@Param("anyCategory") boolean anyCategory,
                                                @Param("categoryIds") Set<UUID> categoryIds,
                                                Pageable pageable);

    /** Verilen ürünlerden aktif olanların liste kartları; sıra belirsizdir. */
    @Query("""
            select new com.selimcagan.diagon.catalog.ProductSummaryResponse(
                p.id, p.name, p.categoryId, p.imageUrl, min(v.price), p.createdAt)
            from Product p join p.variants v
            where p.active = true and p.id in :ids
            group by p.id, p.name, p.categoryId, p.imageUrl, p.createdAt
            """)
    List<ProductSummaryResponse> findActiveSummariesByIds(@Param("ids") Collection<UUID> ids);
}
