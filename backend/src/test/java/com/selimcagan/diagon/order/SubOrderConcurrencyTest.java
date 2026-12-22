package com.selimcagan.diagon.order;

import com.selimcagan.diagon.cart.CartOwner;
import com.selimcagan.diagon.cart.CartService;
import com.selimcagan.diagon.cart.CartStore;
import com.selimcagan.diagon.identity.AddressRequest;
import com.selimcagan.diagon.identity.AddressService;
import com.selimcagan.diagon.stock.StockApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Aynı siparişin iki satıcısı alt siparişini aynı anda ilerletirse ne olur?
 * Test kasıtlı olarak @Transactional değildir: iki istek gerçek ve ayrı transaction'lardır.
 * Kendi açtığı kayıtları sonunda siler.
 */
@SpringBootTest
class SubOrderConcurrencyTest {

    /** V10 demo varyantları: biri Diagon'un, biri Mavi'nin. */
    private static final UUID BOOK = UUID.fromString("90c6e16d-816a-5604-9f1b-a9d9f8829f9d");
    private static final UUID TSHIRT = UUID.fromString("501bedd2-515c-539d-b9d0-211d81ed0c14");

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
    private TransactionTemplate transactionTemplate;

    private final UUID customerId = UUID.randomUUID();
    private final CartOwner cart = CartOwner.user(customerId);
    private UUID orderId;
    private List<SubOrderResponse> subOrders;

    /** İki satıcılı sipariş, ikisi de kargoda. Stok kesinleşmesin diye ödeme yapılmaz, durum doğrudan yazılır. */
    @BeforeEach
    void placeShippedOrder() {
        UUID addressId = addressService.create(customerId, new AddressRequest("Ev", "Ayşe Yılmaz", "05550000000",
                "Ankara", "Çankaya", "Atatürk Bulvarı 1", null)).id();
        cartService.addItem(cart, BOOK, 1);
        cartService.addItem(cart, TSHIRT, 1);
        OrderResponse order = orderService.create(customerId, UUID.randomUUID().toString(),
                new OrderCreateRequest(addressId));
        orderId = order.id();
        subOrders = order.subOrders();
        assertThat(subOrders).hasSize(2);
        jdbcTemplate.update("UPDATE orders.orders SET status = 'SHIPPED' WHERE id = ?", orderId);
        jdbcTemplate.update("UPDATE orders.sub_orders SET status = 'SHIPPED' WHERE order_id = ?", orderId);
    }

    @AfterEach
    void cleanUp() {
        transactionTemplate.executeWithoutResult(status -> stockApi.release(orderId));
        jdbcTemplate.update("DELETE FROM stock.stock_reservations WHERE order_id = ?", orderId);
        jdbcTemplate.update("DELETE FROM orders.order_items WHERE sub_order_id IN "
                + "(SELECT id FROM orders.sub_orders WHERE order_id = ?)", orderId);
        jdbcTemplate.update("DELETE FROM orders.sub_orders WHERE order_id = ?", orderId);
        jdbcTemplate.update("DELETE FROM orders.orders WHERE id = ?", orderId);
        jdbcTemplate.update("DELETE FROM identity.addresses WHERE user_id = ?", customerId);
        cartStore.clear(cart);
    }

    @Test
    void orderIsDeliveredWhenBothSellersDeliverAtTheSameTime() throws Exception {
        CompletableFuture<Void> second = transactionTemplate.execute(status -> {
            deliver(subOrders.get(0));
            // İlk satıcının transaction'ı daha commit olmadan ikinci satıcı da teslim eder.
            CompletableFuture<Void> other = CompletableFuture.runAsync(() -> deliver(subOrders.get(1)));
            // İkinci istek kilidi bekler; kilit olmasaydı bu sürede eski durumu okuyup biterdi.
            pause();
            assertThat(other).isNotDone();
            return other;
        });
        second.get(10, TimeUnit.SECONDS);

        OrderResponse order = orderService.getMine(customerId, orderId);
        assertThat(order.subOrders()).extracting(SubOrderResponse::status).containsOnly(OrderStatus.DELIVERED);
        assertThat(order.status()).isEqualTo(OrderStatus.DELIVERED);
    }

    private void deliver(SubOrderResponse subOrder) {
        orderService.advanceSubOrder(subOrder.sellerId(), subOrder.id(), OrderStatus.DELIVERED);
    }

    private static void pause() {
        try {
            Thread.sleep(700);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
