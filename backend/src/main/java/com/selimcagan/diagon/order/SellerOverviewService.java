package com.selimcagan.diagon.order;

import com.selimcagan.diagon.catalog.CatalogApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.UUID;

/**
 * Satıcı panelinin genel bakışı: bekleyen işler, bu ayın satışı ve stoğu azalan ürünler.
 * Satış rakamları bu modülde; stok durumu katalog API'sinden okunur.
 */
@Service
public class SellerOverviewService {

    /** "Bu ay" Türkiye saatine göre hesaplanır: ayın 1'i gece yarısından sonra verilen sipariş yeni aya sayılır. */
    static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");

    private static final int LOW_STOCK_ROWS = 10;

    private final SubOrderRepository subOrderRepository;
    private final CatalogApi catalogApi;

    public SellerOverviewService(SubOrderRepository subOrderRepository, CatalogApi catalogApi) {
        this.subOrderRepository = subOrderRepository;
        this.catalogApi = catalogApi;
    }

    @Transactional(readOnly = true)
    public SellerOverviewResponse overview(UUID sellerId) {
        SubOrderRepository.SellerTotals month = subOrderRepository.sumBySellerSince(
                sellerId, AdminOverviewService.PAID_STATUSES, startOfMonth(Instant.now()));
        return new SellerOverviewResponse(
                subOrderRepository.countBySellerIdAndStatus(sellerId, OrderStatus.PAID),
                subOrderRepository.countBySellerIdAndStatus(sellerId, OrderStatus.PREPARING),
                month.getOrders(),
                month.getSales(),
                month.getPayout(),
                catalogApi.findLowStockVariants(sellerId, LOW_STOCK_ROWS));
    }

    /** Verilen anın içinde bulunduğu ayın ilk günü, Türkiye saatiyle gece yarısı. */
    static Instant startOfMonth(Instant now) {
        return ZonedDateTime.ofInstant(now, ZONE).toLocalDate().withDayOfMonth(1).atStartOfDay(ZONE).toInstant();
    }
}
