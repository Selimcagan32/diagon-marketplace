package com.selimcagan.diagon.seller;

/**
 * Diğer modüllerin ürün yanında gösterdiği kısa mağaza bilgisi: ad, mağaza sayfasının adresi,
 * resmî mağaza işareti ve logo (yoksa null).
 */
public record StoreSummary(String storeName, String slug, boolean official, String logoUrl) {
}
