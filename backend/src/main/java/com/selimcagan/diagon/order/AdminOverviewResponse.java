package com.selimcagan.diagon.order;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Yönetim panelinin genel bakışı.
 *
 * @param revenue        ödenmiş siparişlerin toplam tutarı (ciro); iptal ve ödenmemiş siparişler sayılmaz
 * @param commission     ödenmiş alt siparişlerden kesilen toplam komisyon (pazar yerinin geliri)
 * @param paidOrders     ödenmiş sipariş sayısı
 * @param sellers        onaylı satıcı sayısı
 * @param activeProducts satıştaki ürün sayısı
 * @param recentOrders   en yeni 5 sipariş, durumu ne olursa olsun
 * @param bestSellers    en çok satan 5 ürün ve satılan adet
 */
public record AdminOverviewResponse(
        BigDecimal revenue,
        BigDecimal commission,
        long paidOrders,
        long sellers,
        long activeProducts,
        List<OrderSummaryResponse> recentOrders,
        List<BestSeller> bestSellers
) {

    public record BestSeller(UUID productId, String name, String imageUrl, long quantity) {
    }
}
