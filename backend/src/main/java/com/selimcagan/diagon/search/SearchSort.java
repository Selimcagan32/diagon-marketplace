package com.selimcagan.diagon.search;

/**
 * Arama sonuçlarının sıralama seçenekleri. İstemci sadece bu adlardan birini gönderebilir.
 * Fiyat sıralamasında eşit fiyatlı ürünler alakaya, sonra ürün kimliğine göre dizilir;
 * böylece aynı fiyatlı ürünler sayfalar arasında yer değiştirmez.
 */
public enum SearchSort {

    /** En alakalı önce (varsayılan). */
    RELEVANCE,
    PRICE_ASC,
    PRICE_DESC
}
