package com.selimcagan.diagon.order;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Genel bakış gerçek veritabanında denenir. Yereldeki eski siparişler sonucu değiştirmesin diye
 * yazmadan önceki değerler okunur ve farka bakılır. Sınıf @Transactional: satırlar geri alınır.
 */
@SpringBootTest
@Transactional
class AdminOverviewServiceTest {

    @Autowired
    private AdminOverviewService overviewService;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void countsOnlyPaidOrdersInRevenueAndCommission() {
        AdminOverviewResponse before = overviewService.overview();

        order("PAID", "1000.00", "100.00");
        order("DELIVERED", "500.00", "50.00");
        order("CANCELLED", "9000.00", "900.00");
        order("CREATED", "7000.00", "700.00");

        AdminOverviewResponse after = overviewService.overview();
        assertThat(after.revenue().subtract(before.revenue())).isEqualByComparingTo("1500.00");
        assertThat(after.commission().subtract(before.commission())).isEqualByComparingTo("150.00");
        assertThat(after.paidOrders() - before.paidOrders()).isEqualTo(2);
    }

    @Test
    void countsApprovedSellersAndActiveProducts() {
        AdminOverviewResponse overview = overviewService.overview();

        assertThat(overview.sellers()).isEqualTo(
                jdbc.queryForObject("select count(*) from seller.sellers where status = 'APPROVED'", Long.class));
        assertThat(overview.activeProducts()).isEqualTo(
                jdbc.queryForObject("select count(*) from catalog.products where active", Long.class));
    }

    @Test
    void recentOrdersAreNewestFirstAndAtMostFive() {
        UUID newest = order("CREATED", "10.00", "1.00");
        jdbc.update("update orders.orders set created_at = now() + interval '1 day' where id = ?", newest);

        AdminOverviewResponse overview = overviewService.overview();

        assertThat(overview.recentOrders()).hasSizeLessThanOrEqualTo(5);
        assertThat(overview.recentOrders().getFirst().id()).isEqualTo(newest);
    }

    /** Tek alt siparişli, kalemsiz bir sipariş yazar; tutar ve komisyon verilen değerlerdir. */
    private UUID order(String status, String total, String commission) {
        UUID orderId = UUID.randomUUID();
        jdbc.update("""
                insert into orders.orders (id, customer_id, status, total_amount, ship_recipient_name, ship_phone,
                    ship_city, ship_district, ship_address_line, version, created_at, updated_at)
                values (?, ?, ?, ?, 'Test', '05000000000', 'Ankara', 'Çankaya', 'Test', 0, now(), now())
                """, orderId, UUID.randomUUID(), status, new BigDecimal(total));
        jdbc.update("""
                insert into orders.sub_orders (id, order_id, seller_id, seller_name, status, subtotal,
                    commission_rate, commission_amount, seller_payout, version, created_at, updated_at)
                values (?, ?, ?, 'Test', ?, ?, 0.10, ?, ?, 0, now(), now())
                """, UUID.randomUUID(), orderId, UUID.randomUUID(), status, new BigDecimal(total),
                new BigDecimal(commission), new BigDecimal(total).subtract(new BigDecimal(commission)));
        return orderId;
    }
}
