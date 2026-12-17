package com.selimcagan.diagon.seller;

/**
 * Diğer modüllerin ürün yanında gösterdiği kısa mağaza bilgisi: ad, mağaza sayfasının adresi ve resmî mağaza işareti.
 */
public record StoreSummary(String storeName, String slug, boolean official) {
}
