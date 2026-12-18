package com.selimcagan.diagon.order;

import com.selimcagan.diagon.catalog.LowStockVariant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Satıcı genel bakışı gerçek veritabanında denenir. Siparişler yeni bir satıcı kimliğiyle yazılır,
 * örnek verideki siparişler sonucu etkilemez. Sınıf @Transactional: satırlar geri alınır.
 */
@SpringBootTest
@Transactional
class SellerOverviewServiceTest {

    /** Örnek verideki Mavi mağazası; V32 bazı varyantlarının stoğunu azaltıp sıfırladı. */
    private static final UUID MAVI = UUID.fromString("caecfcf3-6eb0-5cbb-981e-182c4924c7da");

    @Autowired
    private SellerOverviewService overviewService;

    @Autowired
    private JdbcTemplate jdbc;

    private final UUID sellerId = UUID.randomUUID();

    @Test
    void countsWaitingOrdersAndThisMonthsPaidSales() {
        Instant now = Instant.now();
        Instant lastMonth = SellerOverviewService.startOfMonth(now).minus(Duration.ofDays(1));
        subOrder("PAID", "1000.00", now);
        subOrder("PREPARING", "500.00", now);
        subOrder("DELIVERED", "200.00", now);
        subOrder("CANCELLED", "9000.00", now);
        subOrder("CREATED", "7000.00", now);
        subOrder("PAID", "300.00", lastMonth);

        SellerOverviewResponse overview = overviewService.overview(sellerId);

        // Bekleyen işler ay sınırı olmadan sayılır; geçen ayın hazırlanmamış siparişi de bekliyor.
        assertThat(overview.awaitingPreparation()).isEqualTo(2);
        assertThat(overview.awaitingShipment()).isEqualTo(1);
        // Bu ayın satışı: ödenmiş üç alt sipariş; iptal, ödenmemiş ve geçen ayki sayılmaz. Komisyon %10.
        assertThat(overview.monthOrders()).isEqualTo(3);
        assertThat(overview.monthSales()).isEqualByComparingTo("1700.00");
        assertThat(overview.monthPayout()).isEqualByComparingTo("1530.00");
    }

    @Test
    void sellerWithoutOrdersSeesZeros() {
        SellerOverviewResponse overview = overviewService.overview(sellerId);

        assertThat(overview.awaitingPreparation()).isZero();
        assertThat(overview.monthOrders()).isZero();
        assertThat(overview.monthSales()).isEqualByComparingTo("0");
        assertThat(overview.lowStock()).isEmpty();
    }

    @Test
    void lowStockListsSoldOutFirstAndOnlyTheSellersOwnVariants() {
        UUID soldOut = variantId("MAVI-STAR-JEAN-PANTOLON-1");
        UUID low = variantId("MAVI-STAR-JEAN-PANTOLON-2");
        UUID plenty = variantId("MAVI-STAR-JEAN-PANTOLON-3");

        var lowStock = overviewService.overview(MAVI).lowStock();

        assertThat(lowStock).extracting(LowStockVariant::variantId).contains(soldOut, low).doesNotContain(plenty);
        assertThat(lowStock).allSatisfy(v -> assertThat(v.available()).isLessThanOrEqualTo(5));
        assertThat(lowStock).extracting(LowStockVariant::available).isSorted();
        assertThat(lowStock.getFirst().available()).isZero();
    }

    @Test
    void monthStartsAtMidnightInTurkey() {
        // 1 Aralık 00:30 Türkiye saati = 30 Kasım 21:30 UTC; ay 30 Kasım 21:00 UTC'de başlar.
        assertThat(SellerOverviewService.startOfMonth(Instant.parse("2026-11-30T21:30:00Z")))
                .isEqualTo(Instant.parse("2026-11-30T21:00:00Z"));
        assertThat(SellerOverviewService.startOfMonth(Instant.parse("2026-11-30T20:30:00Z")))
                .isEqualTo(Instant.parse("2026-10-31T21:00:00Z"));
    }

    private UUID variantId(String sku) {
        return jdbc.queryForObject("select id from catalog.product_variants where sku = ?", UUID.class, sku);
    }

    /** Bu satıcının tek alt siparişli, kalemsiz bir siparişini yazar; komisyon %10. */
    private void subOrder(String status, String subtotal, Instant createdAt) {
        UUID orderId = UUID.randomUUID();
        BigDecimal total = new BigDecimal(subtotal);
        BigDecimal commission = total.multiply(new BigDecimal("0.10"));
        Timestamp at = Timestamp.from(createdAt);
        jdbc.update("""
                insert into orders.orders (id, customer_id, status, total_amount, ship_recipient_name, ship_phone,
                    ship_city, ship_district, ship_address_line, version, created_at, updated_at)
                values (?, ?, ?, ?, 'Test', '05000000000', 'Ankara', 'Çankaya', 'Test', 0, ?, ?)
                """, orderId, UUID.randomUUID(), status, total, at, at);
        jdbc.update("""
                insert into orders.sub_orders (id, order_id, seller_id, seller_name, status, subtotal,
                    commission_rate, commission_amount, seller_payout, version, created_at, updated_at)
                values (?, ?, ?, 'Test', ?, ?, 0.10, ?, ?, 0, ?, ?)
                """, UUID.randomUUID(), orderId, sellerId, status, total, commission, total.subtract(commission), at, at);
    }
}
