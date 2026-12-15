package com.selimcagan.diagon.search;

import com.selimcagan.diagon.common.api.PageResponse;

import java.util.List;

/**
 * Arama cevabı: sonuç sayfası ve marka süzgecinde gösterilecek markalar.
 * Marka listesi aranan metne ve kategoriye göre hesaplanır; seçili marka ve fiyat süzgeci listeyi daraltmaz,
 * böylece kullanıcı bir marka seçtikten sonra diğerlerini de görüp ekleyebilir.
 */
public record ProductSearchResponse(PageResponse<ProductSearchHit> results, List<BrandCount> brands) {

    /** Bir marka ve o markadan kaç ürün bulunduğu. */
    public record BrandCount(String name, long count) {
    }
}
