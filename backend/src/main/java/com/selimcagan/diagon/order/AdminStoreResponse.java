package com.selimcagan.diagon.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Yönetim panelindeki mağaza satırı.
 *
 * @param activeProducts satıştaki ürün sayısı
 * @param paidOrders     ödenmiş alt sipariş sayısı
 * @param revenue        ödenmiş alt siparişlerin toplamı (mağazanın cirosu, komisyon düşülmeden)
 */
public record AdminStoreResponse(
        UUID id,
        String storeName,
        String slug,
        boolean official,
        String city,
        Instant joinedAt,
        long activeProducts,
        long paidOrders,
        BigDecimal revenue
) {
}
