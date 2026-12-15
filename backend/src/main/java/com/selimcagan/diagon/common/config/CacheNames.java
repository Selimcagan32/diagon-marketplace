package com.selimcagan.diagon.common.config;

/**
 * Önbellek adları; Redis'te anahtarlar "cache:&lt;ad&gt;::&lt;anahtar&gt;" biçiminde durur.
 */
public final class CacheNames {

    /** Herkese açık ürün detayı; anahtar ürün kimliği. */
    public static final String PRODUCTS = "products";

    /** Kategori ağacının tamamı; tek anahtar. */
    public static final String CATEGORY_TREE = "categoryTree";

    /** Ana sayfadaki çok satanlar listesi; tek anahtar. */
    public static final String BEST_SELLERS = "bestSellers";

    private CacheNames() {
    }
}
