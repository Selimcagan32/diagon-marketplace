package com.selimcagan.diagon.search;

/**
 * Arama sonuçlarının sıralama seçenekleri. İstemci sadece bu adlardan birini gönderebilir.
 * Fiyat sıralamasında eşit fiyatlı ürünler alakaya, sonra ürün kimliğine göre dizilir;
 * böylece aynı fiyatlı ürünler sayfalar arasında yer değiştirmez. Diğer sıralamalarda da son ölçüt ürün kimliğidir.
 */
public enum SearchSort {

    /** En alakalı önce (varsayılan). */
    RELEVANCE,
    PRICE_ASC,
    PRICE_DESC,
    /** En son eklenen önce. */
    NEWEST,
    /** Ada göre, Türkçe alfabe sırasıyla. */
    NAME
}
