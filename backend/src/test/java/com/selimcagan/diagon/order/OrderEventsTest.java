package com.selimcagan.diagon.order;

import com.selimcagan.diagon.cart.CartOwner;
import com.selimcagan.diagon.cart.CartService;
import com.selimcagan.diagon.cart.CartStore;
import com.selimcagan.diagon.common.outbox.Topics;
import com.selimcagan.diagon.identity.AddressRequest;
import com.selimcagan.diagon.identity.AddressService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Sipariş işlemleri olaylarını outbox'a, değişiklikle aynı transaction'da yazar.
 * Gerçek veritabanı ve Redis ile çalışır; değişiklikler transaction ile geri alınır.
 */
@SpringBootTest
@Transactional
class OrderEventsTest {

    /** V10 demo varyantları: Diagon 230.00 ve Diagon 349.00; ikisinde de 20 adet stok. */
    private static final UUID BOOK = UUID.fromString("90c6e16d-816a-5604-9f1b-a9d9f8829f9d");
    private static final UUID TSHIRT = UUID.fromString("5ccd1e6b-9136-5d21-8c10-62553ab624a6");

    @Autowired
    private OrderService orderService;

    @Autowired
    private CartService cartService;

    @Autowired
    private CartStore cartStore;

    @Autowired
    private AddressService addressService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JsonMapper jsonMapper;

    private final UUID customerId = UUID.randomUUID();
    private final CartOwner cart = CartOwner.user(customerId);
    private UUID orderId;

    @BeforeEach
    void createOrder() {
        UUID addressId = addressService.create(customerId, new AddressRequest("Ev", "Ayşe Yılmaz", "05550000000",
                "Ankara", "Çankaya", "Atatürk Bulvarı 1", "06000")).id();
        cartService.addItem(cart, BOOK, 2);
        cartService.addItem(cart, TSHIRT, 1);
        orderId = orderService.create(customerId, UUID.randomUUID().toString(), new OrderCreateRequest(addressId)).id();
    }

    @AfterEach
    void cleanUp() {
        cartStore.clear(cart);
    }

    @Test
    void createdOrderWritesOrderCreatedWithItems() {
        assertThat(topics()).containsExactly(Topics.ORDER_CREATED);

        JsonNode event = payload(Topics.ORDER_CREATED);
        assertThat(event.get("orderId").asString()).isEqualTo(orderId.toString());
        assertThat(event.get("customerId").asString()).isEqualTo(customerId.toString());
        assertThat(event.get("totalAmount").decimalValue()).isEqualByComparingTo("809.00");
        assertThat(event.get("items")).hasSize(2);
        assertThat(event.get("items").valueStream().map(i -> i.get("variantId").asString()))
                .containsExactlyInAnyOrder(BOOK.toString(), TSHIRT.toString());
        assertThat(event.get("occurredAt").isString()).isTrue();
    }

    @Test
    void paidOrderWritesOrderPaid() {
        orderService.markPaid(orderId);

        assertThat(topics()).containsExactly(Topics.ORDER_CREATED, Topics.ORDER_PAID);
        JsonNode event = payload(Topics.ORDER_PAID);
        assertThat(event.get("totalAmount").decimalValue()).isEqualByComparingTo("809.00");
        assertThat(event.get("items")).hasSize(2);
    }

    @Test
    void customerCancelWritesReasonCustomer() {
        orderService.cancelMine(customerId, orderId);

        assertThat(topics()).containsExactly(Topics.ORDER_CREATED, Topics.ORDER_CANCELLED);
        assertThat(payload(Topics.ORDER_CANCELLED).get("reason").asString()).isEqualTo("CUSTOMER");
    }

    @Test
    void declinedPaymentWritesReasonPaymentDeclined() {
        orderService.cancelUnpaid(orderId);

        assertThat(payload(Topics.ORDER_CANCELLED).get("reason").asString()).isEqualTo("PAYMENT_DECLINED");
    }

    @Test
    void expiredOrderWritesReasonExpired() {
        orderService.expireUnpaid(orderId);

        assertThat(payload(Topics.ORDER_CANCELLED).get("reason").asString()).isEqualTo("EXPIRED");
    }

    /** Bu siparişin olay konuları, yazılma sırasıyla. Anahtar sipariş kimliğidir. */
    private List<String> topics() {
        entityManager.flush();
        return jdbcTemplate.queryForList(
                "SELECT topic FROM outbox.events WHERE message_key = ? ORDER BY position",
                String.class, orderId.toString());
    }

    private JsonNode payload(String topic) {
        entityManager.flush();
        String json = jdbcTemplate.queryForObject(
                "SELECT payload::text FROM outbox.events WHERE message_key = ? AND topic = ?",
                String.class, orderId.toString(), topic);
        return jsonMapper.readTree(json);
    }
}
