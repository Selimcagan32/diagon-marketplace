package com.selimcagan.diagon.order;

import com.selimcagan.diagon.cart.CartOwner;
import com.selimcagan.diagon.cart.CartService;
import com.selimcagan.diagon.cart.CartStore;
import com.selimcagan.diagon.common.exception.BusinessException;
import com.selimcagan.diagon.identity.AddressRequest;
import com.selimcagan.diagon.identity.AddressService;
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
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Bir müşterinin ödenmemiş sipariş sınırı. Test kasıtlı olarak @Transactional değildir: her istek kendi
 * transaction'ını açar ve commit eder, gerçek istekler gibi. Kendi açtığı kayıtları sonunda siler.
 */
@SpringBootTest
class OpenOrderLimitTest {

    /** V10 demo varyantı; 20 adet stok. */
    private static final UUID BOOK = UUID.fromString("90c6e16d-816a-5604-9f1b-a9d9f8829f9d");

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderProperties properties;

    @Autowired
    private CartService cartService;

    @Autowired
    private CartStore cartStore;

    @Autowired
    private AddressService addressService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final UUID customerId = UUID.randomUUID();
    private final CartOwner cart = CartOwner.user(customerId);
    private UUID addressId;

    @BeforeEach
    void setUp() {
        addressId = addressService.create(customerId, new AddressRequest("Ev", "Ayşe Yılmaz", "05550000000",
                "Ankara", "Çankaya", "Atatürk Bulvarı 1", null)).id();
    }

    @AfterEach
    void cleanUp() {
        for (UUID orderId : orderIds("CREATED")) {
            orderService.cancelMine(customerId, orderId);
        }
        for (UUID orderId : orderIds("CANCELLED")) {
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
    void orderOverTheLimitIsRejectedUntilOneIsCancelled() {
        UUID last = null;
        for (int i = 0; i < properties.maxOpenOrders(); i++) {
            cartService.addItem(cart, BOOK, 1);
            last = create().id();
        }
        cartService.addItem(cart, BOOK, 1);

        assertThatThrownBy(this::create)
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("TOO_MANY_OPEN_ORDERS");
        // Reddedilen istek sepeti boşaltmaz.
        assertThat(cartStore.items(cart)).containsEntry(BOOK, 1);

        orderService.cancelMine(customerId, last);

        assertThat(create().status()).isEqualTo(OrderStatus.CREATED);
    }

    @Test
    void concurrentRequestsCannotExceedTheLimit() throws Exception {
        int requests = properties.maxOpenOrders() + 4;
        cartService.addItem(cart, BOOK, 1);
        CountDownLatch ready = new CountDownLatch(requests);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<OrderResponse>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(requests)) {
            for (int i = 0; i < requests; i++) {
                results.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    return create();
                }));
            }
            ready.await();
            start.countDown();
            for (Future<OrderResponse> result : results) {
                try {
                    result.get(10, TimeUnit.SECONDS);
                } catch (ExecutionException ex) {
                    // Sıradaki istek ya sınıra takılır ya da ilk siparişin boşalttığı sepeti görür.
                    assertThat(ex.getCause()).isInstanceOf(BusinessException.class)
                            .extracting("code").isIn("TOO_MANY_OPEN_ORDERS", "CART_EMPTY");
                }
            }
        }

        assertThat(orderIds("CREATED")).hasSizeBetween(1, properties.maxOpenOrders());
    }

    private OrderResponse create() {
        return orderService.create(customerId, UUID.randomUUID().toString(), new OrderCreateRequest(addressId));
    }

    private List<UUID> orderIds(String status) {
        return jdbcTemplate.queryForList("SELECT id FROM orders.orders WHERE customer_id = ? AND status = ?",
                UUID.class, customerId, status);
    }
}
