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

    /**
     * Varyantlar aynı sorguda gelir; her ürün için ayrı sorgu atılmaz. Ek kategoriler bu sorguya eklenmez:
     * iki liste birden birleştirilirse satırlar çarpılır, varyantlar birden çok kez gelir.
     * LOAD: burada yazmayan alanlar varlıktaki ayarıyla yüklenir (ek kategoriler 50'şer ürünlük sorgularla).
     */
    @EntityGraph(attributePaths = "variants", type = EntityGraph.EntityGraphType.LOAD)
    List<Product> findAllBySellerIdOrderByCreatedAtDesc(UUID sellerId);

    Optional<Product> findByIdAndSellerId(UUID id, UUID sellerId);

    Optional<Product> findByIdAndActiveTrue(UUID id);

    /** Bütün aktif ürünler, varyantlarıyla tek sorguda (arama indeksini doldurmak için). */
    @EntityGraph(attributePaths = "variants", type = EntityGraph.EntityGraphType.LOAD)
    List<Product> findAllByActiveTrue();

    long countByActiveTrue();

    /**
     * Kategori başına ürün sayısı (satışta olmayanlar dahil; silme kuralı da hepsine bakar).
     * Ürün, ana kategorisinde ve ek kategorilerinde sayılır; aynı ürün bir kategoride bir kez sayılır.
     */
    @Query(value = """
            select category_id as categoryId, count(distinct product_id) as count
            from (select id as product_id, category_id from catalog.products
                  union all
                  select product_id, category_id from catalog.product_extra_categories) links
            group by category_id
            """, nativeQuery = true)
    List<CategoryProductCount> countByCategory();

    interface CategoryProductCount {
        UUID getCategoryId();

        long getCount();
    }

    /** Satıcı başına aktif ürün sayısı: [satıcı kimliği, sayı]. */
    @Query("select p.sellerId as sellerId, count(p) as count from Product p where p.active = true group by p.sellerId")
    List<SellerProductCount> countActiveBySeller();

    interface SellerProductCount {
        UUID getSellerId();

        long getCount();
    }

    /**
     * Yönetim panelindeki ürün listesi: satışta olmayanlar da gelir, her biri en ucuz varyantıyla.
     * Varyantı olmayan ürün de listelenir (left join, fiyat null). Ad araması büyük-küçük harfe bakmaz.
     */
    @Query(value = """
            select new com.selimcagan.diagon.catalog.AdminProductResponse(
                p.id, p.name, p.imageUrl, p.categoryId, p.sellerId, min(v.price), p.active,
                p.blockedByAdmin, p.createdAt)
            from Product p left join p.variants v
            where (:anyName = true or lower(p.name) like :pattern)
              and (:anyStatus = true or p.active = :active)
            group by p.id, p.name, p.imageUrl, p.categoryId, p.sellerId, p.active, p.blockedByAdmin,
                p.createdAt
            """,
            countQuery = """
            select count(p) from Product p
            where (:anyName = true or lower(p.name) like :pattern)
              and (:anyStatus = true or p.active = :active)
            """)
    Page<AdminProductResponse> findForAdmin(@Param("anyName") boolean anyName, @Param("pattern") String pattern,
                                            @Param("anyStatus") boolean anyStatus, @Param("active") boolean active,
                                            Pageable pageable);

    /** Kategoride ürün var mı: ana kategorisi ya da ek kategorilerinden biri bu olan ürünler sayılır. */
    @Query("""
            select count(p) > 0 from Product p left join p.extraCategoryIds e
            where p.categoryId = :categoryId or e = :categoryId
            """)
    boolean existsByCategoryId(@Param("categoryId") UUID categoryId);

    /**
     * Herkese açık liste: aktif ürünler, her biri en ucuz varyantının fiyatıyla.
     * Süzgeçler isteğe bağlıdır; kullanılmayan süzgecin bayrağı true gelir (any...). Satıcı süzgeci mağaza sayfası içindir.
     * Kategori süzgecine ürünün ek kategorileri de dahildir.
     * Marka, ürün özelliklerindeki "marka" alanıdır. Fiyat süzgeci en ucuz varyanta göre çalışır:
     * "en az X" = X'ten ucuz varyant yok, "en çok Y" = Y'den ucuz ya da eşit bir varyant var.
     * Fiyat şartları GROUP BY'dan önce alt sorguyla yazıldı ki sayım sorgusu da aynı şartları kullanabilsin.
     * Sıralama ve sayfa Pageable'dan gelir.
     */
    @Query(value = """
            select new com.selimcagan.diagon.catalog.ProductSummaryResponse(
                p.id, p.name, p.categoryId, p.imageUrl, min(v.price), p.createdAt,
                cast(function('jsonb_extract_path_text', p.attributes, 'marka') as String),
                cast(function('jsonb_extract_path_text', p.attributes, 'yazar') as String), p.sellerId)
            from Product p join p.variants v
            where p.active = true
              and (:anyCategory = true or p.categoryId in :categoryIds
                   or exists (select 1 from Product q join q.extraCategoryIds e where q = p and e in :categoryIds))
              and (:anyBrand = true or function('jsonb_extract_path_text', p.attributes, 'marka') in :brands)
              and (:anyAuthor = true or function('jsonb_extract_path_text', p.attributes, 'yazar') in :authors)
              and (:anyPublisher = true or function('jsonb_extract_path_text', p.attributes, 'yayinevi') in :publishers)
              and (:minPrice is null or not exists (
                    select 1 from ProductVariant c where c.product = p and c.price < :minPrice))
              and (:maxPrice is null or exists (
                    select 1 from ProductVariant c where c.product = p and c.price <= :maxPrice))
              and (:anySeller = true or p.sellerId = :sellerId)
            group by p.id, p.name, p.categoryId, p.imageUrl, p.createdAt, p.attributes, p.sellerId
            """,
            countQuery = """
            select count(p) from Product p
            where p.active = true
              and (:anyCategory = true or p.categoryId in :categoryIds
                   or exists (select 1 from Product q join q.extraCategoryIds e where q = p and e in :categoryIds))
              and (:anyBrand = true or function('jsonb_extract_path_text', p.attributes, 'marka') in :brands)
              and (:anyAuthor = true or function('jsonb_extract_path_text', p.attributes, 'yazar') in :authors)
              and (:anyPublisher = true or function('jsonb_extract_path_text', p.attributes, 'yayinevi') in :publishers)
              and (:minPrice is null or not exists (
                    select 1 from ProductVariant c where c.product = p and c.price < :minPrice))
              and (:maxPrice is null or exists (
                    select 1 from ProductVariant c where c.product = p and c.price <= :maxPrice))
              and (:anySeller = true or p.sellerId = :sellerId)
            """)
    Page<ProductSummaryResponse> findActiveSummaries(@Param("anyCategory") boolean anyCategory,
                                                     @Param("categoryIds") Set<UUID> categoryIds,
                                                     @Param("anyBrand") boolean anyBrand,
                                                     @Param("brands") Collection<String> brands,
                                                     @Param("anyAuthor") boolean anyAuthor,
                                                     @Param("authors") Collection<String> authors,
                                                     @Param("anyPublisher") boolean anyPublisher,
                                                     @Param("publishers") Collection<String> publishers,
                                                     @Param("minPrice") BigDecimal minPrice,
                                                     @Param("maxPrice") BigDecimal maxPrice,
                                                     @Param("anySeller") boolean anySeller,
                                                     @Param("sellerId") UUID sellerId,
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
              and (:anyCategory = true or p.categoryId in :categoryIds
                   or exists (select 1 from Product q join q.extraCategoryIds e where q = p and e in :categoryIds))
              and function('jsonb_extract_path_text', p.attributes, 'marka') is not null
            group by function('jsonb_extract_path_text', p.attributes, 'marka')
            order by count(p) desc, function('jsonb_extract_path_text', p.attributes, 'marka')
            """)
    List<BrandCountResponse> countActiveByBrand(@Param("anyCategory") boolean anyCategory,
                                                @Param("categoryIds") Set<UUID> categoryIds,
                                                Pageable pageable);

    /**
     * Yazar ya da yayınevi süzgecinin seçenekleri; markadaki gibi seçimden etkilenmez.
     * Özellik adı parametre olduğu için yerel SQL: "group by 1" aynı ifadenin iki kez yazılmasını önler.
     * Sonuç satırı: [değer, ürün sayısı].
     */
    @Query(nativeQuery = true, value = """
            select jsonb_extract_path_text(p.attributes, :key) as name, count(*) as count
            from catalog.products p
            where p.active
              and (:anyCategory or p.category_id in (:categoryIds)
                   or exists (select 1 from catalog.product_extra_categories e
                              where e.product_id = p.id and e.category_id in (:categoryIds)))
              and jsonb_extract_path_text(p.attributes, :key) is not null
            group by 1
            order by 2 desc, 1
            limit :limit
            """)
    List<Object[]> countActiveByAttribute(@Param("key") String key,
                                          @Param("anyCategory") boolean anyCategory,
                                          @Param("categoryIds") Set<UUID> categoryIds,
                                          @Param("limit") int limit);

    /** Verilen ürünlerden aktif olanların liste kartları; sıra belirsizdir. */
    @Query("""
            select new com.selimcagan.diagon.catalog.ProductSummaryResponse(
                p.id, p.name, p.categoryId, p.imageUrl, min(v.price), p.createdAt,
                cast(function('jsonb_extract_path_text', p.attributes, 'marka') as String),
                cast(function('jsonb_extract_path_text', p.attributes, 'yazar') as String), p.sellerId)
            from Product p join p.variants v
            where p.active = true and p.id in :ids
            group by p.id, p.name, p.categoryId, p.imageUrl, p.createdAt, p.attributes, p.sellerId
            """)
    List<ProductSummaryResponse> findActiveSummariesByIds(@Param("ids") Collection<UUID> ids);
}
