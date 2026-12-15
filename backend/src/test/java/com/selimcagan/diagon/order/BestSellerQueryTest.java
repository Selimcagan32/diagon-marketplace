package com.selimcagan.diagon.order;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Çok satanlar sorgusu gerçek veritabanında denenir. Test, var olan siparişlerin hepsinden
 * fazla adet içeren siparişler yazar; böylece yereldeki eski siparişler sonucu değiştirmez.
 * Sınıf @Transactional: yazılan satırlar test bitince geri alınır.
 */
@SpringBootTest
@Transactional
class BestSellerQueryTest {

    private static final int BIG = 1_000_000;

    @Autowired
    private SubOrderRepository subOrderRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void ordersByQuantityAndCountsOnlyPaidSubOrders() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        UUID third = UUID.randomUUID();
        UUID cancelled = UUID.randomUUID();
        UUID unpaid = UUID.randomUUID();

        // İki siparişte toplam 3 * BIG adet: en çok satan.
        sell(first, 2 * BIG, "PAID");
        sell(first, BIG, "DELIVERED");
        sell(second, 2 * BIG, "SHIPPED");
        sell(third, BIG + 1, "PREPARING");
        // Satış sayılmaz: iptal edilmiş ve ödenmemiş.
        sell(cancelled, 10 * BIG, "CANCELLED");
        sell(unpaid, 10 * BIG, "CREATED");

        assertThat(subOrderRepository.findBestSellingProductIds(3)).containsExactly(first, second, third);
    }

    @Test
    void equalQuantityGoesToTheProductInMoreOrders() {
        UUID inOneOrder = UUID.randomUUID();
        UUID inTwoOrders = UUID.randomUUID();

        sell(inOneOrder, 4 * BIG, "PAID");
        sell(inTwoOrders, 2 * BIG, "PAID");
        sell(inTwoOrders, 2 * BIG, "PAID");

        assertThat(subOrderRepository.findBestSellingProductIds(2)).containsExactly(inTwoOrders, inOneOrder);
    }

    @Test
    void limitsTheResult() {
        for (int i = 0; i < 5; i++) {
            sell(UUID.randomUUID(), BIG + i, "PAID");
        }

        List<UUID> ids = subOrderRepository.findBestSellingProductIds(3);

        assertThat(ids).hasSize(3);
    }

    /** Tek kalemli bir sipariş yazar: ana sipariş, alt sipariş ve kalem. */
    private void sell(UUID productId, int quantity, String status) {
        UUID orderId = UUID.randomUUID();
        UUID subOrderId = UUID.randomUUID();
        jdbc.update("""
                insert into orders.orders (id, customer_id, status, total_amount, ship_recipient_name, ship_phone,
                    ship_city, ship_district, ship_address_line, version, created_at, updated_at)
                values (?, ?, ?, 0, 'Test', '05000000000', 'Ankara', 'Çankaya', 'Test', 0, now(), now())
                """, orderId, UUID.randomUUID(), status);
        jdbc.update("""
                insert into orders.sub_orders (id, order_id, seller_id, seller_name, status, subtotal,
                    commission_rate, commission_amount, seller_payout, version, created_at, updated_at)
                values (?, ?, ?, 'Test', ?, 0, 0.10, 0, 0, 0, now(), now())
                """, subOrderId, orderId, UUID.randomUUID(), status);
        jdbc.update("""
                insert into orders.order_items (id, sub_order_id, variant_id, product_id, product_name, variant_name,
                    unit_price, quantity, line_total, created_at)
                values (?, ?, ?, ?, 'Test', 'Tek', 0, ?, 0, now())
                """, UUID.randomUUID(), subOrderId, UUID.randomUUID(), productId, quantity);
    }
}
