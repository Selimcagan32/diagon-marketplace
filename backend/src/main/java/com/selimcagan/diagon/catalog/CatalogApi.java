package com.selimcagan.diagon.catalog;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Katalog modülünün dışarıya açtığı okuma işlemleri.
 * Diğer modüller (cart, order, search) ürün tablolarına değil bu arayüze başvurur.
 */
public interface CatalogApi {

    /**
     * Verilen varyantlardan satılabilir olanları (ürünü aktif) tek sorguda getirir.
     * Bulunamayan ya da pasif ürüne ait varyant sonuçta yer almaz.
     */
    Map<UUID, VariantInfo> findPurchasableVariants(Collection<UUID> variantIds);

    /**
     * Bütün aktif ürünlerin şu anki hali, product.changed olayıyla aynı biçimde
     * (boş arama indeksini baştan doldurmak için).
     */
    List<ProductChangedEvent> findActiveProductSnapshots();

    /**
     * Verilen ürünlerden aktif olanların liste kartları, verilen sırayla (öneri listesi için).
     * Bulunamayan ya da pasif ürün sonuçta yer almaz.
     */
    List<ProductSummaryResponse> findActiveSummaries(List<UUID> productIds);

    /**
     * Verilen kategori ve bütün alt kategorileri (kategori filtresi için).
     *
     * @throws com.selimcagan.diagon.common.exception.NotFoundException kategori yoksa
     */
    Set<UUID> findCategoryWithDescendants(UUID categoryId);

    /** Kategorilerin ve üst kategorilerinin adları, tekrarsız (arama indeksi için). */
    List<String> findCategoryNamesWithAncestors(Collection<UUID> categoryIds);

    /** Satışta olan (aktif) ürün sayısı; yönetim panelindeki genel bakış için. */
    long countActiveProducts();

    /** Satıcı başına satıştaki ürün sayısı; ürünü olmayan satıcı sonuçta yer almaz. */
    Map<UUID, Long> countActiveProductsBySeller();

    /**
     * Satıcının satıştaki ürünlerinden stoğu azalan ya da tükenen varyantlar, en az kalandan başlayarak;
     * satıcı panelindeki genel bakış için. "Azalan" ürün sayfasındaki "Son n ürün" sınırıyla aynıdır.
     */
    List<LowStockVariant> findLowStockVariants(UUID sellerId, int limit);
}
