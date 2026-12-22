package com.selimcagan.diagon.order;

import com.selimcagan.diagon.cart.CartApi;
import com.selimcagan.diagon.cart.CartOwner;
import com.selimcagan.diagon.cart.CartService;
import com.selimcagan.diagon.cart.CartStore;
import com.selimcagan.diagon.common.exception.BusinessException;
import com.selimcagan.diagon.identity.AddressRequest;
import com.selimcagan.diagon.identity.AddressService;
import com.selimcagan.diagon.stock.StockApi;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Stok ayrılamazsa sipariş ne olur?
 * Test kasıtlı olarak @Transactional değildir: OrderService kendi transaction'ını açar ve hata alınca
 * gerçekten geri alır. Sonra veritabanına bakılarak hiçbir şeyin yazılmadığı doğrulanır.
 */
@SpringBootTest
class OrderRollbackTest {

    private static final UUID IPHONE = UUID.fromString("416e45f5-9401-5837-a14a-53aad40c4424");
    private static final UUID BOOK = UUID.fromString("90c6e16d-816a-5604-9f1b-a9d9f8829f9d");

    @Autowired
    private OrderService orderService;

    @Autowired
    private CartService cartService;

    @Autowired
    private CartApi cartApi;

    @Autowired
    private CartStore cartStore;

    @Autowired
    private AddressService addressService;

    @Autowired
    private StockApi stockApi;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MeterRegistry meterRegistry;

    private final UUID customerId = UUID.randomUUID();
    private int bookQuantityBefore;
    private UUID addressId;

    @BeforeEach
    void setUp() {
        bookQuantityBefore = stockApi.getLevel(BOOK).quantity();
        addressId = addressService.create(customerId, new AddressRequest("Ev", "Ayşe Yılmaz", "05550000000",
                "Ankara", "Çankaya", "Atatürk Bulvarı 1", null)).id();
    }

    @AfterEach
    void cleanUp() {
        // Bu testin açtığı ve değiştirdiği kayıtlar eski haline döner; başka veriye dokunulmaz.
        stockApi.setQuantity(BOOK, bookQuantityBefore);
        cartStore.clear(CartOwner.user(customerId));
        jdbcTemplate.update("DELETE FROM identity.addresses WHERE user_id = ?", customerId);
    }

    @Test
    void whenStockRunsOutOrderAndAllReservationsAreRolledBack() {
        int iphoneReservedBefore = stockApi.getLevel(IPHONE).reserved();
        int bookReserved = stockApi.getLevel(BOOK).reserved();
        cartService.addItem(CartOwner.user(customerId), IPHONE, 1);
        cartService.addItem(CartOwner.user(customerId), BOOK, 2);
        // Sepete ekledikten sonra kitabın stoğu bitmek üzere: sadece 1 adet satılabilir kaldı.
        stockApi.setQuantity(BOOK, bookReserved + 1);
        double ordersCountedBefore = ordersCounted();

        assertThatThrownBy(() -> orderService.create(customerId, UUID.randomUUID().toString(),
                new OrderCreateRequest(addressId)))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("INSUFFICIENT_STOCK");

        // Sipariş satırı yazılmadı.
        Integer orders = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM orders.orders WHERE customer_id = ?", Integer.class, customerId);
        assertThat(orders).isZero();
        // Stoğu yeten iPhone için de rezervasyon kalmadı: ya hepsi ya hiçbiri.
        assertThat(stockApi.getLevel(IPHONE).reserved()).isEqualTo(iphoneReservedBefore);
        // Sepet silinmedi; müşteri adedi düzeltip tekrar deneyebilir.
        assertThat(cartApi.getUserCartItems(customerId)).containsOnlyKeys(IPHONE, BOOK);
        // Oluşmayan sipariş metrikte de sayılmadı.
        assertThat(ordersCounted()).isEqualTo(ordersCountedBefore);
    }

    private double ordersCounted() {
        return meterRegistry.get(OrderMetrics.ORDERS_CREATED).counter().count();
    }
}
