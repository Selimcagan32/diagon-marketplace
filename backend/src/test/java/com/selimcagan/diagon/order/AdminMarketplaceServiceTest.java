package com.selimcagan.diagon.order;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Yönetim panelinin mağaza ve sipariş listeleri gerçek veritabanında denenir. Yereldeki eski
 * siparişler sonucu değiştirmesin diye farka bakılır. Sınıf @Transactional: satırlar geri alınır.
 */
@SpringBootTest
@Transactional
class AdminMarketplaceServiceTest {

    /** Örnek verideki Samsung Türkiye mağazası (V25). */
    private static final UUID SAMSUNG = UUID.fromString("5fc80eda-e19f-5354-bd33-ddba9dfd6d3f");

    @Autowired
    private AdminMarketplaceService marketplaceService;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void storeRevenueCountsOnlyPaidSubOrders() {
        AdminStoreResponse before = samsung();

        order(SAMSUNG, "PAID", "1000.00");
        order(SAMSUNG, "CANCELLED", "5000.00");

        AdminStoreResponse after = samsung();
        assertThat(after.revenue().subtract(before.revenue())).isEqualByComparingTo("1000.00");
        assertThat(after.paidOrders() - before.paidOrders()).isEqualTo(1);
        assertThat(after.activeProducts()).isEqualTo(3);
        assertThat(after.official()).isTrue();
        assertThat(after.slug()).isEqualTo("samsung-turkiye");
    }

    @Test
    void listsOnlyApprovedStoresByRevenue() {
        List<AdminStoreResponse> stores = marketplaceService.stores();

        long approved = jdbc.queryForObject("select count(*) from seller.sellers where status = 'APPROVED'", Long.class);
        assertThat(stores).hasSize((int) approved);
        assertThat(stores).extracting(AdminStoreResponse::revenue)
                .isSortedAccordingTo((a, b) -> b.compareTo(a));
    }

    @Test
    void filtersOrdersByStatusNewestFirst() {
        UUID cancelled = order(SAMSUNG, "CANCELLED", "10.00");
        jdbc.update("update orders.orders set created_at = now() + interval '1 day' where id = ?", cancelled);

        List<AdminOrderResponse> result = marketplaceService.orders(OrderStatus.CANCELLED, 0, 20).content();

        assertThat(result).isNotEmpty().allSatisfy(o -> assertThat(o.status()).isEqualTo(OrderStatus.CANCELLED));
        assertThat(result.getFirst().id()).isEqualTo(cancelled);
        assertThat(result.getFirst().stores()).containsExactly("Samsung Türkiye");
        assertThat(result.getFirst().city()).isEqualTo("Ankara");
    }

    private AdminStoreResponse samsung() {
        return marketplaceService.stores().stream()
                .filter(store -> store.id().equals(SAMSUNG))
                .findFirst()
                .orElseThrow();
    }

    /** Tek alt siparişli, kalemsiz bir sipariş yazar. */
    private UUID order(UUID sellerId, String status, String subtotal) {
        UUID orderId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal(subtotal);
        jdbc.update("""
                insert into orders.orders (id, customer_id, status, total_amount, ship_recipient_name, ship_phone,
                    ship_city, ship_district, ship_address_line, version, created_at, updated_at)
                values (?, ?, ?, ?, 'Test', '05000000000', 'Ankara', 'Çankaya', 'Test', 0, now(), now())
                """, orderId, UUID.randomUUID(), status, amount);
        jdbc.update("""
                insert into orders.sub_orders (id, order_id, seller_id, seller_name, status, subtotal,
                    commission_rate, commission_amount, seller_payout, version, created_at, updated_at)
                values (?, ?, ?, 'Samsung Türkiye', ?, ?, 0.10, 0, ?, 0, now(), now())
                """, UUID.randomUUID(), orderId, sellerId, status, amount, amount);
        return orderId;
    }
}
