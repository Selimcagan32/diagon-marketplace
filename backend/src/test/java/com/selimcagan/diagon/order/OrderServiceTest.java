package com.selimcagan.diagon.order;

import com.selimcagan.diagon.cart.CartOwner;
import com.selimcagan.diagon.cart.CartService;
import com.selimcagan.diagon.cart.CartStore;
import com.selimcagan.diagon.catalog.CatalogApi;
import com.selimcagan.diagon.common.exception.BusinessException;
import com.selimcagan.diagon.common.exception.NotFoundException;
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

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gerçek veritabanı ve Redis ile çalışır. Veritabanı değişiklikleri (sipariş, adres, rezervasyon,
 * katalogda yapılan değişiklikler) transaction ile geri alınır; Redis'teki sepet her testten sonra silinir.
 */
@SpringBootTest
@Transactional
class OrderServiceTest {

    /** Demo varyantları; her birinde 20 adet stok var, her biri farklı satıcının. */
    private static final UUID IPHONE = UUID.fromString("416e45f5-9401-5837-a14a-53aad40c4424");   // Apple, 99999.00
    private static final UUID BOOK = UUID.fromString("90c6e16d-816a-5604-9f1b-a9d9f8829f9d");     // Diagon, 230.00
    private static final UUID BOOK_PRODUCT = UUID.fromString("e0eec169-6627-5b27-9754-71885fd8db30");
    private static final UUID TSHIRT = UUID.fromString("501bedd2-515c-539d-b9d0-211d81ed0c14");   // Mavi, 359.99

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
    private CatalogApi catalogApi;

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
    void cartIsSplitIntoOneSubOrderPerSeller() {
        int iphoneReservedBefore = stockApi.getLevel(IPHONE).reserved();
        cartService.addItem(cart, IPHONE, 1);
        cartService.addItem(cart, BOOK, 2);
        cartService.addItem(cart, TSHIRT, 1);

        OrderResponse order = orderService.create(customerId, UUID.randomUUID().toString(), new OrderCreateRequest(addressId));

        assertThat(order.status()).isEqualTo(OrderStatus.CREATED);
        assertThat(order.subOrders())
                .extracting(SubOrderResponse::sellerName)
                .containsExactly("Apple", "Diagon", "Mavi");
        assertThat(order.subOrders()).extracting(SubOrderResponse::subtotal)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("99999.00"), new BigDecimal("460.00"),
                        new BigDecimal("359.99"));
        assertThat(order.totalAmount()).isEqualByComparingTo("100818.99");
        assertThat(order.shippingAddress().city()).isEqualTo("Ankara");

        // Sipariş ile birlikte stok da ayrıldı.
        assertThat(stockApi.getLevel(IPHONE).reserved()).isEqualTo(iphoneReservedBefore + 1);

        // Komisyon her alt siparişte ayrı hesaplanır.
        entityManager.flush();
        List<BigDecimal> commissions = jdbcTemplate.queryForList(
                "SELECT commission_amount FROM orders.sub_orders WHERE order_id = ? ORDER BY seller_name",
                BigDecimal.class, order.id());
        assertThat(commissions).usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("9999.90"), new BigDecimal("46.00"),
                        new BigDecimal("36.00"));
    }

    @Test
    void oldOrderKeepsPriceAndNameWhenSellerChangesProduct() {
        cartService.addItem(cart, BOOK, 2);
        OrderResponse created = orderService.create(customerId, UUID.randomUUID().toString(), new OrderCreateRequest(addressId));
        entityManager.flush();

        // Satıcı sipariş sonrası fiyatı ve adı değiştirir.
        jdbcTemplate.update("UPDATE catalog.product_variants SET price = 999.00 WHERE id = ?", BOOK);
        jdbcTemplate.update("UPDATE catalog.products SET name = 'Açlık Oyunları (Yeni Baskı)' WHERE id = ?", BOOK_PRODUCT);
        entityManager.clear();

        assertThat(catalogApi.findPurchasableVariants(List.of(BOOK)).get(BOOK).price()).isEqualByComparingTo("999.00");

        OrderItemResponse item = orderService.getMine(customerId, created.id())
                .subOrders().getFirst().items().getFirst();
        assertThat(item.unitPrice()).isEqualByComparingTo("230.00");
        assertThat(item.productName()).isEqualTo("Açlık Oyunları");
        assertThat(item.lineTotal()).isEqualByComparingTo("460.00");
    }

    @Test
    void emptyCartCannotBeOrdered() {
        assertThatThrownBy(() -> orderService.create(customerId, UUID.randomUUID().toString(), new OrderCreateRequest(addressId)))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("CART_EMPTY");
    }

    @Test
    void anotherUsersAddressIsNotFound() {
        cartService.addItem(cart, BOOK, 1);
        UUID strangerAddress = addressService.create(UUID.randomUUID(), new AddressRequest("İş", "Başka Biri",
                "05550000001", "İzmir", "Konak", "Cumhuriyet Bulvarı 2", null)).id();

        assertThatThrownBy(() -> orderService.create(customerId, UUID.randomUUID().toString(), new OrderCreateRequest(strangerAddress)))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void productDeactivatedAfterAddingToCartBlocksOrder() {
        cartService.addItem(cart, BOOK, 1);
        jdbcTemplate.update("UPDATE catalog.products SET active = false WHERE id = ?", BOOK_PRODUCT);

        assertThatThrownBy(() -> orderService.create(customerId, UUID.randomUUID().toString(), new OrderCreateRequest(addressId)))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("CART_ITEM_UNAVAILABLE");
    }

    @Test
    void customerCannotSeeAnotherCustomersOrder() {
        cartService.addItem(cart, BOOK, 1);
        OrderResponse order = orderService.create(customerId, UUID.randomUUID().toString(), new OrderCreateRequest(addressId));

        assertThatThrownBy(() -> orderService.getMine(UUID.randomUUID(), order.id()))
                .isInstanceOf(NotFoundException.class);
        assertThat(orderService.listMine(customerId, 0, 20).content())
                .singleElement()
                .satisfies(summary -> assertThat(summary.itemCount()).isEqualTo(1));
    }

    @Test
    void cancellingUnpaidOrderReleasesStock() {
        int reservedBefore = stockApi.getLevel(BOOK).reserved();
        cartService.addItem(cart, BOOK, 2);
        OrderResponse order = orderService.create(customerId, UUID.randomUUID().toString(), new OrderCreateRequest(addressId));
        assertThat(stockApi.getLevel(BOOK).reserved()).isEqualTo(reservedBefore + 2);

        OrderResponse cancelled = orderService.cancelMine(customerId, order.id());

        assertThat(cancelled.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(cancelled.subOrders()).allMatch(s -> s.status() == OrderStatus.CANCELLED);
        assertThat(stockApi.getLevel(BOOK).reserved()).isEqualTo(reservedBefore);
        assertThatThrownBy(() -> orderService.cancelMine(customerId, order.id()))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("INVALID_STATUS_TRANSITION");
    }

    @Test
    void sellerCannotShipUnpaidSubOrderOrTouchAnotherSellersSubOrder() {
        cartService.addItem(cart, BOOK, 1);
        OrderResponse order = orderService.create(customerId, UUID.randomUUID().toString(), new OrderCreateRequest(addressId));
        SubOrderResponse subOrder = order.subOrders().getFirst();

        assertThatThrownBy(() -> orderService.advanceSubOrder(subOrder.sellerId(), subOrder.id(), OrderStatus.SHIPPED))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("INVALID_STATUS_TRANSITION");
        assertThatThrownBy(() -> orderService.advanceSubOrder(UUID.randomUUID(), subOrder.id(), OrderStatus.PREPARING))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void sellerListsOnlyOwnPaidSubOrdersWithShippingAddress() {
        cartService.addItem(cart, BOOK, 2);
        cartService.addItem(cart, TSHIRT, 1);
        OrderResponse order = orderService.create(customerId, UUID.randomUUID().toString(), new OrderCreateRequest(addressId));
        SubOrderResponse bookSubOrder = order.subOrders().getFirst();
        UUID bookSeller = bookSubOrder.sellerId();

        // Ödenmemiş alt sipariş satıcıya iş çıkarmaz, listede yoktur.
        assertThat(orderService.listSellerSubOrders(bookSeller, null, 0, 50).content())
                .extracting(SellerSubOrderResponse::id).doesNotContain(bookSubOrder.id());

        orderService.markPaid(order.id());
        entityManager.flush();
        entityManager.clear();

        SellerSubOrderResponse listed = orderService.listSellerSubOrders(bookSeller, OrderStatus.PAID, 0, 50)
                .content().stream().filter(s -> s.id().equals(bookSubOrder.id())).findFirst().orElseThrow();
        assertThat(listed.orderId()).isEqualTo(order.id());
        assertThat(listed.items()).singleElement().satisfies(item -> assertThat(item.quantity()).isEqualTo(2));
        assertThat(listed.shippingAddress().city()).isEqualTo("Ankara");
        assertThat(listed.sellerPayout()).isEqualByComparingTo("414.00");

        // Diğer satıcının alt siparişi bu satıcının listesinde görünmez.
        UUID tshirtSubOrder = order.subOrders().getLast().id();
        assertThat(orderService.listSellerSubOrders(bookSeller, null, 0, 50).content())
                .extracting(SellerSubOrderResponse::id).doesNotContain(tshirtSubOrder);

        // İlerletilen alt sipariş yeni durum süzgecinde görünür.
        orderService.advanceSubOrder(bookSeller, bookSubOrder.id(), OrderStatus.PREPARING);
        assertThat(orderService.listSellerSubOrders(bookSeller, OrderStatus.PREPARING, 0, 50).content())
                .extracting(SellerSubOrderResponse::id).contains(bookSubOrder.id());

        assertThatThrownBy(() -> orderService.listSellerSubOrders(bookSeller, OrderStatus.CREATED, 0, 50))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("INVALID_STATUS_FILTER");
    }
}
