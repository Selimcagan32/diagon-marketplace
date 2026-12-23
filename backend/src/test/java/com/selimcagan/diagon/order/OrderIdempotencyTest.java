package com.selimcagan.diagon.order;

import com.selimcagan.diagon.cart.CartOwner;
import com.selimcagan.diagon.cart.CartService;
import com.selimcagan.diagon.cart.CartStore;
import com.selimcagan.diagon.common.exception.BusinessException;
import com.selimcagan.diagon.identity.AddressRequest;
import com.selimcagan.diagon.identity.AddressService;
import com.selimcagan.diagon.stock.StockApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Müşteri siparişi onaylarken iki kez basarsa ya da cevap gelmeyince tekrar denerse ne olur?
 * Test kasıtlı olarak @Transactional değildir: her istek kendi transaction'ını açar ve commit eder,
 * gerçek eşzamanlı istekler gibi. Kendi açtığı kayıtları sonunda siler.
 */
@SpringBootTest
class OrderIdempotencyTest {

    private static final int REQUESTS = 5;
    /** V10 demo varyantı: Diagon, 230.00. */
    private static final UUID BOOK = UUID.fromString("90c6e16d-816a-5604-9f1b-a9d9f8829f9d");

    @Autowired
    private OrderService orderService;

    @Autowired
    private CartService cartService;

    @Autowired
    private CartStore cartStore;

    @Autowired
    private AddressService addressService;

    @Autowired
    private StockApi stockApi;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final UUID customerId = UUID.randomUUID();
    private final CartOwner cart = CartOwner.user(customerId);
    private UUID addressId;
    private int reservedBefore;

    @BeforeEach
    void fillCart() {
        reservedBefore = stockApi.getLevel(BOOK).reserved();
        addressId = addressService.create(customerId, new AddressRequest("Ev", "Ayşe Yılmaz", "05550000000",
                "Ankara", "Çankaya", "Atatürk Bulvarı 1", null)).id();
        cartService.addItem(cart, BOOK, 1);
    }

    @AfterEach
    void cleanUp() {
        // Siparişler iptal edilir, ayrılan stok satışa döner; sonra bu testin bütün kayıtları silinir.
        for (UUID orderId : orderIds()) {
            orderService.cancelMine(customerId, orderId);
            jdbcTemplate.update("DELETE FROM stock.stock_reservations WHERE order_id = ?", orderId);
            jdbcTemplate.update("DELETE FROM orders.order_items WHERE sub_order_id IN "
                    + "(SELECT id FROM orders.sub_orders WHERE order_id = ?)", orderId);
            jdbcTemplate.update("DELETE FROM orders.sub_orders WHERE order_id = ?", orderId);
            jdbcTemplate.update("DELETE FROM orders.orders WHERE id = ?", orderId);
        }
        jdbcTemplate.update("DELETE FROM identity.addresses WHERE user_id = ?", customerId);
        cartStore.clear(cart);
    }

    @Test
    void sameKeyReturnsFirstOrderEvenThoughCartIsEmpty() {
        OrderResponse first = create("anahtar-1");

        // İlk istek sepeti boşalttı; tekrar istek "sepet boş" hatası değil, ilk siparişi alır.
        assertThat(create("anahtar-1").id()).isEqualTo(first.id());
        assertThat(orderIds()).containsExactly(first.id());
    }

    @Test
    void newKeyWithEmptyCartIsRejected() {
        create("anahtar-1");

        assertThatThrownBy(() -> create("anahtar-2"))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("CART_EMPTY");
        assertThat(orderIds()).hasSize(1);
    }

    @Test
    void concurrentRequestsWithSameKeyCreateOneOrder() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(REQUESTS);
        CountDownLatch ready = new CountDownLatch(REQUESTS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<OrderResponse>> results = new ArrayList<>();
        for (int i = 0; i < REQUESTS; i++) {
            results.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                return create("anahtar-1");
            }));
        }
        ready.await();
        start.countDown();

        List<UUID> returnedIds = new ArrayList<>();
        for (Future<OrderResponse> result : results) {
            returnedIds.add(result.get(10, TimeUnit.SECONDS).id());
        }
        pool.shutdown();

        // Bütün istekler aynı siparişi aldı, stok bir kez ayrıldı.
        assertThat(orderIds()).hasSize(1);
        assertThat(returnedIds).hasSize(REQUESTS).containsOnly(orderIds().getFirst());
        assertThat(stockApi.getLevel(BOOK).reserved()).isEqualTo(reservedBefore + 1);
    }

    private OrderResponse create(String idempotencyKey) {
        return orderService.create(customerId, idempotencyKey, new OrderCreateRequest(addressId));
    }

    private List<UUID> orderIds() {
        return jdbcTemplate.queryForList("SELECT id FROM orders.orders WHERE customer_id = ?", UUID.class, customerId);
    }
}
