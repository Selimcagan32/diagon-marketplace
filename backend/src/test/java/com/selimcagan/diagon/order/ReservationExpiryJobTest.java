package com.selimcagan.diagon.order;

import com.selimcagan.diagon.cart.CartOwner;
import com.selimcagan.diagon.cart.CartService;
import com.selimcagan.diagon.cart.CartStore;
import com.selimcagan.diagon.identity.AddressRequest;
import com.selimcagan.diagon.identity.AddressService;
import com.selimcagan.diagon.stock.StockApi;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Gerçek veritabanı ve Redis ile çalışır; veritabanı değişiklikleri transaction ile geri alınır.
 * Görev doğrudan expireDue ile çağrılır. Zamanlanmış tur ayrı bir thread'de çalışır ve bu testin
 * commit edilmemiş siparişlerini göremez, bu yüzden teste karışmaz.
 */
@SpringBootTest
@Transactional
class ReservationExpiryJobTest {

    /** V10 demo varyantı; 20 adet stok. */
    private static final UUID BOOK = UUID.fromString("90c6e16d-816a-5604-9f1b-a9d9f8829f9d");

    @Autowired
    private ReservationExpiryJob job;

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

    @Autowired
    private EntityManager entityManager;

    private final UUID customerId = UUID.randomUUID();
    private final CartOwner cart = CartOwner.user(customerId);
    private UUID addressId;

    @BeforeEach
    void setUp() {
        addressId = addressService.create(customerId, new AddressRequest("Ev", "Ayşe Yılmaz", "05550000000",
                "Ankara", "Çankaya", "Atatürk Bulvarı 1", "06000")).id();
    }

    @AfterEach
    void cleanUp() {
        cartStore.clear(cart);
    }

    @Test
    void expiredUnpaidOrderIsCancelledAndStockReleased() {
        int reservedBefore = stockApi.getLevel(BOOK).reserved();
        UUID orderId = placeOrder(2);
        assertThat(stockApi.getLevel(BOOK).reserved()).isEqualTo(reservedBefore + 2);

        expireReservations(orderId);
        job.expireDue(Instant.now());

        assertThat(orderService.getMine(customerId, orderId).status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(orderService.getMine(customerId, orderId).subOrders())
                .extracting(SubOrderResponse::status)
                .containsOnly(OrderStatus.CANCELLED);
        assertThat(stockApi.getLevel(BOOK).reserved()).isEqualTo(reservedBefore);
        assertThat(reservationStatus(orderId)).isEqualTo("RELEASED");
    }

    @Test
    void orderWithinPaymentWindowIsNotTouched() {
        UUID orderId = placeOrder(1);
        entityManager.flush();

        job.expireDue(Instant.now());

        assertThat(orderService.getMine(customerId, orderId).status()).isEqualTo(OrderStatus.CREATED);
        assertThat(reservationStatus(orderId)).isEqualTo("ACTIVE");
    }

    @Test
    void paidOrderIsNeverCancelledEvenAfterExpiry() {
        UUID orderId = placeOrder(1);
        orderService.markPaid(orderId);
        expireReservations(orderId);

        job.expireDue(Instant.now());

        assertThat(orderService.getMine(customerId, orderId).status()).isEqualTo(OrderStatus.PAID);
        assertThat(reservationStatus(orderId)).isEqualTo("COMMITTED");
        assertThat(stockApi.findOrdersWithExpiredReservations(Instant.now(), ReservationExpiryJob.BATCH_SIZE))
                .doesNotContain(orderId);
    }

    @Test
    void onlyExpiredOrderIsCancelledWhenBothExist() {
        UUID expired = placeOrder(1);
        expireReservations(expired);
        UUID fresh = placeOrder(1);
        entityManager.flush();

        assertThat(stockApi.findOrdersWithExpiredReservations(Instant.now(), ReservationExpiryJob.BATCH_SIZE))
                .contains(expired)
                .doesNotContain(fresh);

        job.expireDue(Instant.now());

        assertThat(orderService.getMine(customerId, expired).status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(orderService.getMine(customerId, fresh).status()).isEqualTo(OrderStatus.CREATED);
    }

    private UUID placeOrder(int quantity) {
        cartService.addItem(cart, BOOK, quantity);
        return orderService.create(customerId, UUID.randomUUID().toString(), new OrderCreateRequest(addressId)).id();
    }

    /** Rezervasyonun 15 dakikası dolmuş gibi süresini geçmişe çeker. */
    private void expireReservations(UUID orderId) {
        entityManager.flush();
        jdbcTemplate.update("UPDATE stock.stock_reservations SET expires_at = now() - interval '1 minute' "
                + "WHERE order_id = ?", orderId);
        entityManager.clear();
    }

    private String reservationStatus(UUID orderId) {
        entityManager.flush();
        return jdbcTemplate.queryForObject(
                "SELECT status FROM stock.stock_reservations WHERE order_id = ?", String.class, orderId);
    }
}
