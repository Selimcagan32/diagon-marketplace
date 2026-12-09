package com.selimcagan.diagon.catalog;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.JpaSort;

/**
 * Ürün listesinin sıralama seçenekleri. İstemci sadece bu adlardan birini gönderebilir,
 * böylece rastgele bir sütuna göre sıralama isteği sorguya ulaşamaz.
 * Her seçeneğin sonunda id vardır: eşit değerli ürünler sayfalar arasında yer değiştirmez.
 */
public enum ProductSort {

    NEWEST(Sort.by(Sort.Direction.DESC, "createdAt")),
    // Fiyat varyantta; ürünün fiyatı en ucuz varyantının fiyatıdır (sorgudaki min(v.price)).
    PRICE_ASC(JpaSort.unsafe(Sort.Direction.ASC, "min(v.price)")),
    PRICE_DESC(JpaSort.unsafe(Sort.Direction.DESC, "min(v.price)")),
    NAME(Sort.by(Sort.Direction.ASC, "name"));

    private final Sort sort;

    ProductSort(Sort sort) {
        this.sort = sort.and(Sort.by(Sort.Direction.ASC, "id"));
    }

    public Sort toSort() {
        return sort;
    }
}
