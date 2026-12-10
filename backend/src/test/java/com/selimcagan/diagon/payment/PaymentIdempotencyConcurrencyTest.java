package com.selimcagan.diagon.payment;

import com.selimcagan.diagon.cart.CartOwner;
import com.selimcagan.diagon.cart.CartService;
import com.selimcagan.diagon.cart.CartStore;
import com.selimcagan.diagon.identity.AddressRequest;
import com.selimcagan.diagon.identity.AddressService;
import com.selimcagan.diagon.order.OrderCreateRequest;
import com.selimcagan.diagon.order.OrderService;
import com.selimcagan.diagon.order.OrderStatus;
import com.selimcagan.diagon.stock.StockApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Kullanıcı ödeme butonuna aynı anda birkaç kez basarsa ne olur?
 * Test kasıtlı olarak @Transactional değildir: her istek kendi transaction'ını açar ve commit eder,
 * gerçek eşzamanlı istekler gibi. Kendi açtığı kayıtları sonunda siler.
 */
@SpringBootTest
class PaymentIdempotencyConcurrencyTest {

    private static final int REQUESTS = 5;
    /** V10 demo varyantı: Sayfa Kitabevi, 230.00. */
    private static final UUID BOOK = UUID.fromString("90c6e16d-816a-5604-9f1b-a9d9f8829f9d");
    private static final String CARD = "4242424242424242";

    @MockitoBean
    private PaymentProvider paymentProvider;

    @Autowired
    private PaymentService paymentService;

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
    private UUID orderId;
    private int bookQuantityBefore;

    @BeforeEach
    void createOrder() {
        bookQuantityBefore = stockApi.getLevel(BOOK).quantity();
        UUID addressId = addressService.create(customerId, new AddressRequest("Ev", "Ayşe Yılmaz", "05550000000",
                "Ankara", "Çankaya", "Atatürk Bulvarı 1", null)).id();
        cartService.addItem(CartOwner.user(customerId), BOOK, 1);
        orderId = orderService.create(customerId, new OrderCreateRequest(addressId)).id();
    }

    @AfterEach
    void cleanUp() {
        // Ödenmediyse sipariş iptal edilir, ayrılan stok satışa döner; ödendiyse düşen adet geri yazılır.
        // Sonra bu testin bütün kayıtları silinir.
        if (orderService.getMine(customerId, orderId).status() == OrderStatus.CREATED) {
            orderService.cancelMine(customerId, orderId);
        }
        stockApi.setQuantity(BOOK, bookQuantityBefore);
        jdbcTemplate.update("DELETE FROM payment.payments WHERE order_id = ?", orderId);
        jdbcTemplate.update("DELETE FROM stock.stock_reservations WHERE order_id = ?", orderId);
        jdbcTemplate.update("DELETE FROM orders.order_items WHERE sub_order_id IN "
                + "(SELECT id FROM orders.sub_orders WHERE order_id = ?)", orderId);
        jdbcTemplate.update("DELETE FROM orders.sub_orders WHERE order_id = ?", orderId);
        jdbcTemplate.update("DELETE FROM orders.orders WHERE id = ?", orderId);
        jdbcTemplate.update("DELETE FROM identity.addresses WHERE user_id = ?", customerId);
        cartStore.clear(CartOwner.user(customerId));
    }

    @Test
    void concurrentRequestsWithSameKeyOpenOnePaymentAndChargeOnce() throws Exception {
        // Sağlayıcı yavaş cevap verir; diğer istekler bu sırada gelir.
        when(paymentProvider.charge(any())).thenAnswer(invocation -> {
            Thread.sleep(300);
            return ChargeResult.approved("sim-1");
        });
        String key = UUID.randomUUID().toString();

        ExecutorService pool = Executors.newFixedThreadPool(REQUESTS);
        CountDownLatch ready = new CountDownLatch(REQUESTS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<PaymentResponse>> results = new ArrayList<>();

        for (int i = 0; i < REQUESTS; i++) {
            results.add(pool.submit(() -> {
                ready.countDown();
                start.await();          // Bütün iş parçacıkları hazır olunca aynı anda başlar.
                return paymentService.pay(customerId, orderId, key, new PaymentRequest(CARD));
            }));
        }
        ready.await();
        start.countDown();

        List<UUID> paymentIds = new ArrayList<>();
        for (Future<PaymentResponse> result : results) {
            paymentIds.add(result.get(10, TimeUnit.SECONDS).id());
        }
        pool.shutdown();

        // Bütün istekler aynı ödemeyi aldı, sağlayıcı bir kez çağrıldı, veritabanında tek kayıt var.
        assertThat(paymentIds).hasSize(REQUESTS).containsOnly(paymentIds.getFirst());
        verify(paymentProvider, times(1)).charge(any());
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM payment.payments WHERE order_id = ?", Integer.class, orderId);
        assertThat(rows).isEqualTo(1);
    }
}
