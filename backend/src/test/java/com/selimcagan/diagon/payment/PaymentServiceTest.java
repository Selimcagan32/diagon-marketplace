package com.selimcagan.diagon.payment;

import com.selimcagan.diagon.cart.CartOwner;
import com.selimcagan.diagon.cart.CartService;
import com.selimcagan.diagon.cart.CartStore;
import com.selimcagan.diagon.common.exception.BusinessException;
import com.selimcagan.diagon.common.exception.NotFoundException;
import com.selimcagan.diagon.identity.AddressRequest;
import com.selimcagan.diagon.identity.AddressService;
import com.selimcagan.diagon.order.OrderCreateRequest;
import com.selimcagan.diagon.order.OrderResponse;
import com.selimcagan.diagon.order.OrderService;
import com.selimcagan.diagon.order.OrderStatus;
import com.selimcagan.diagon.stock.StockApi;
import com.selimcagan.diagon.stock.StockLevel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Gerçek veritabanı ve Redis ile çalışır; ödeme sağlayıcısı taklit edilir.
 * Veritabanı değişiklikleri transaction ile geri alınır, sepet her testten sonra silinir.
 */
@SpringBootTest
@Transactional
class PaymentServiceTest {

    /** V10 demo varyantı: Sayfa Kitabevi, 230.00, 20 adet stok. */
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
    private final CartOwner cart = CartOwner.user(customerId);
    private UUID orderId;
    /** Sipariş oluştuktan sonraki stok: 2 adet ayrılmış durumda. */
    private StockLevel stockAfterOrder;

    @BeforeEach
    void createOrder() {
        UUID addressId = addressService.create(customerId, new AddressRequest("Ev", "Ayşe Yılmaz", "05550000000",
                "Ankara", "Çankaya", "Atatürk Bulvarı 1", "06000")).id();
        cartService.addItem(cart, BOOK, 2);
        OrderResponse order = orderService.create(customerId, new OrderCreateRequest(addressId));
        orderId = order.id();
        stockAfterOrder = stockApi.getLevel(BOOK);
    }

    @AfterEach
    void cleanUp() {
        cartStore.clear(cart);
    }

    @Test
    void approvedChargeSucceedsWithOrderTotal() {
        when(paymentProvider.charge(any())).thenReturn(ChargeResult.approved("sim-1"));

        PaymentResponse payment = paymentService.pay(customerId, orderId, newKey(), new PaymentRequest(CARD));

        assertThat(payment.status()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(payment.amount()).isEqualByComparingTo("460.00");
        assertThat(payment.currency()).isEqualTo("TRY");
        assertThat(payment.cardLast4()).isEqualTo("4242");
        assertThat(payment.failureReason()).isNull();

        // Sağlayıcıya ödeme kimliği (idempotency anahtarı) ve siparişin tutarı gider.
        ArgumentCaptor<ChargeCommand> command = ArgumentCaptor.forClass(ChargeCommand.class);
        verify(paymentProvider).charge(command.capture());
        assertThat(command.getValue().paymentId()).isEqualTo(payment.id());
        assertThat(command.getValue().amount()).isEqualByComparingTo("460.00");
        assertThat(command.getValue().reference()).isEqualTo(orderId.toString());

        // Veritabanında kart numarası yok, sadece son 4 hane ve sağlayıcının kimliği var.
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT * FROM payment.payments WHERE id = ?", payment.id());
        assertThat(row.get("card_last4")).isEqualTo("4242");
        assertThat(row.get("provider_payment_id")).isEqualTo("sim-1");
        assertThat(row.values()).noneMatch(value -> CARD.equals(value));

        // Sipariş ödendi, ayrılan 2 adet depodan düştü.
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAID);
        StockLevel stock = stockApi.getLevel(BOOK);
        assertThat(stock.quantity()).isEqualTo(stockAfterOrder.quantity() - 2);
        assertThat(stock.reserved()).isEqualTo(stockAfterOrder.reserved() - 2);
    }

    @Test
    void declinedChargeFailsWithReason() {
        when(paymentProvider.charge(any())).thenReturn(ChargeResult.declined("sim-2", "CARD_DECLINED"));

        PaymentResponse payment = paymentService.pay(customerId, orderId, newKey(), new PaymentRequest(CARD));

        assertThat(payment.status()).isEqualTo(PaymentStatus.FAILED);
        assertThat(payment.failureReason()).isEqualTo("CARD_DECLINED");

        // Kesin ret: sipariş iptal, ayrılan 2 adet satışa döndü, depodaki adet değişmedi.
        assertThat(orderStatus()).isEqualTo(OrderStatus.CANCELLED);
        StockLevel stock = stockApi.getLevel(BOOK);
        assertThat(stock.quantity()).isEqualTo(stockAfterOrder.quantity());
        assertThat(stock.reserved()).isEqualTo(stockAfterOrder.reserved() - 2);
    }

    @Test
    void providerErrorFailsWithProviderError() {
        when(paymentProvider.charge(any())).thenThrow(new PaymentProviderException("zaman aşımı", true));

        PaymentResponse payment = paymentService.pay(customerId, orderId, newKey(), new PaymentRequest(CARD));

        assertThat(payment.status()).isEqualTo(PaymentStatus.FAILED);
        assertThat(payment.failureReason()).isEqualTo(PaymentService.PROVIDER_ERROR);

        // Sonuç belirsiz: sipariş bekliyor, stok ayrılmış duruyor.
        assertThat(orderStatus()).isEqualTo(OrderStatus.CREATED);
        assertThat(stockApi.getLevel(BOOK)).isEqualTo(stockAfterOrder);
    }

    @Test
    void otherCustomersOrderIsNotFound() {
        assertThatThrownBy(() -> paymentService.pay(UUID.randomUUID(), orderId, newKey(), new PaymentRequest(CARD)))
                .isInstanceOf(NotFoundException.class);
        verify(paymentProvider, never()).charge(any());
    }

    @Test
    void cancelledOrderCannotBePaid() {
        orderService.cancelMine(customerId, orderId);

        assertThatThrownBy(() -> paymentService.pay(customerId, orderId, newKey(), new PaymentRequest(CARD)))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("ORDER_NOT_PAYABLE");
        verify(paymentProvider, never()).charge(any());
    }

    @Test
    void sameKeyReturnsFirstPaymentWithoutChargingAgain() {
        when(paymentProvider.charge(any())).thenReturn(ChargeResult.approved("sim-1"));
        String key = newKey();

        PaymentResponse first = paymentService.pay(customerId, orderId, key, new PaymentRequest(CARD));
        PaymentResponse second = paymentService.pay(customerId, orderId, key, new PaymentRequest(CARD));

        assertThat(second).isEqualTo(first);
        verify(paymentProvider, times(1)).charge(any());
        assertThat(paymentCount()).isEqualTo(1);
    }

    @Test
    void sameKeyReturnsFirstResultEvenIfItFailed() {
        when(paymentProvider.charge(any())).thenReturn(ChargeResult.declined("sim-2", "CARD_DECLINED"));
        String key = newKey();
        paymentService.pay(customerId, orderId, key, new PaymentRequest(CARD));

        // Kartı değiştirmeden aynı anahtarla tekrar gelmek yeni deneme değildir; yeni deneme yeni anahtar ister.
        PaymentResponse retry = paymentService.pay(customerId, orderId, key, new PaymentRequest(CARD));

        assertThat(retry.status()).isEqualTo(PaymentStatus.FAILED);
        verify(paymentProvider, times(1)).charge(any());
    }

    @Test
    void newKeyOpensNewAttemptAfterProviderError() {
        when(paymentProvider.charge(any()))
                .thenThrow(new PaymentProviderException("zaman aşımı", true))
                .thenReturn(ChargeResult.approved("sim-1"));

        PaymentResponse first = paymentService.pay(customerId, orderId, newKey(), new PaymentRequest(CARD));
        PaymentResponse second = paymentService.pay(customerId, orderId, newKey(), new PaymentRequest(CARD));

        assertThat(first.status()).isEqualTo(PaymentStatus.FAILED);
        assertThat(second.status()).isEqualTo(PaymentStatus.SUCCEEDED);
        verify(paymentProvider, times(2)).charge(any());
        assertThat(paymentCount()).isEqualTo(2);
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void declinedOrderCannotBePaidAgain() {
        when(paymentProvider.charge(any())).thenReturn(ChargeResult.declined("sim-2", "CARD_DECLINED"));
        paymentService.pay(customerId, orderId, newKey(), new PaymentRequest(CARD));

        assertThatThrownBy(() -> paymentService.pay(customerId, orderId, newKey(), new PaymentRequest(CARD)))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("ORDER_NOT_PAYABLE");
        verify(paymentProvider, times(1)).charge(any());
    }

    @Test
    void paidOrderCannotBePaidTwiceButSameKeyStillGetsFirstPayment() {
        when(paymentProvider.charge(any())).thenReturn(ChargeResult.approved("sim-1"));
        String key = newKey();
        PaymentResponse first = paymentService.pay(customerId, orderId, key, new PaymentRequest(CARD));

        // Yeni anahtarla ikinci ödeme: sipariş artık ödenmiş, 409.
        assertThatThrownBy(() -> paymentService.pay(customerId, orderId, newKey(), new PaymentRequest(CARD)))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("ORDER_NOT_PAYABLE");
        // Aynı anahtarla tekrar (çift tıklama): ilk ödeme döner, hata değil.
        assertThat(paymentService.pay(customerId, orderId, key, new PaymentRequest(CARD))).isEqualTo(first);
        verify(paymentProvider, times(1)).charge(any());
    }

    @Test
    void sameKeyWithDifferentCardIsConflict() {
        when(paymentProvider.charge(any())).thenReturn(ChargeResult.approved("sim-1"));
        String key = newKey();
        paymentService.pay(customerId, orderId, key, new PaymentRequest(CARD));

        assertThatThrownBy(() -> paymentService.pay(customerId, orderId, key,
                new PaymentRequest("4000000000000002")))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("IDEMPOTENCY_KEY_REUSED");
        verify(paymentProvider, times(1)).charge(any());
    }

    @Test
    void sameKeyIsScopedToCustomer() {
        when(paymentProvider.charge(any())).thenReturn(ChargeResult.approved("sim-1"));
        String key = newKey();
        paymentService.pay(customerId, orderId, key, new PaymentRequest(CARD));

        // Başka müşteri aynı anahtarı kullansa da ilk ödemeyi göremez; siparişi de onun değil.
        assertThatThrownBy(() -> paymentService.pay(UUID.randomUUID(), orderId, key, new PaymentRequest(CARD)))
                .isInstanceOf(NotFoundException.class);
    }

    private OrderStatus orderStatus() {
        return orderService.getMine(customerId, orderId).status();
    }

    private Integer paymentCount() {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM payment.payments WHERE order_id = ?",
                Integer.class, orderId);
    }

    private static String newKey() {
        return UUID.randomUUID().toString();
    }
}
