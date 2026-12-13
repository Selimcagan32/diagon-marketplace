package com.selimcagan.diagon.catalog;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
     * Sıralama ve sayfa Pageable'dan gelir. Sayım sorgusu ayrı yazıldı, çünkü
     * GROUP BY'lı sorgudan otomatik türetilen sayım ürün yerine grup satırlarını sayardı.
     */
    @Query(value = """
            select new com.selimcagan.diagon.catalog.ProductSummaryResponse(
                p.id, p.name, p.categoryId, p.imageUrl, min(v.price), p.createdAt)
            from Product p join p.variants v
            where p.active = true
            group by p.id, p.name, p.categoryId, p.imageUrl, p.createdAt
            """,
            countQuery = "select count(p) from Product p where p.active = true")
    Page<ProductSummaryResponse> findActiveSummaries(Pageable pageable);

    /** Aynı liste, verilen kategorilerle sınırlı (seçilen kategori ve alt kategorileri). */
    @Query(value = """
            select new com.selimcagan.diagon.catalog.ProductSummaryResponse(
                p.id, p.name, p.categoryId, p.imageUrl, min(v.price), p.createdAt)
            from Product p join p.variants v
            where p.active = true and p.categoryId in :categoryIds
            group by p.id, p.name, p.categoryId, p.imageUrl, p.createdAt
            """,
            countQuery = "select count(p) from Product p where p.active = true and p.categoryId in :categoryIds")
    Page<ProductSummaryResponse> findActiveSummariesByCategoryIds(@Param("categoryIds") Set<UUID> categoryIds,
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
