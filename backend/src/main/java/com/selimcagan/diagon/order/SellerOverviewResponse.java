package com.selimcagan.diagon.order;

import com.selimcagan.diagon.catalog.LowStockVariant;

import java.math.BigDecimal;
import java.util.List;

/**
 * Satıcı panelinin genel bakışı.
 *
 * @param awaitingPreparation ödenmiş, hazırlanmayı bekleyen alt siparişler (PAID)
 * @param awaitingShipment    hazırlanan, kargoya verilmeyi bekleyen alt siparişler (PREPARING)
 * @param monthOrders         bu ay verilmiş ve ödenmiş alt sipariş sayısı; iptal ve ödenmemiş sipariş sayılmaz
 * @param monthSales          bu ayın satış tutarı
 * @param monthPayout         bu ayın satışından satıcıya kalan (komisyon düşülmüş)
 * @param lowStock            stoğu azalan ya da tükenen varyantlar, en az kalandan başlayarak
 */
public record SellerOverviewResponse(
        long awaitingPreparation,
        long awaitingShipment,
        long monthOrders,
        BigDecimal monthSales,
        BigDecimal monthPayout,
        List<LowStockVariant> lowStock
) {
}
