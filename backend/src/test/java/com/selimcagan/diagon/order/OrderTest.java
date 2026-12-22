package com.selimcagan.diagon.order;

import com.selimcagan.diagon.common.exception.BusinessException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Sipariş entity'lerinin kuralları; veritabanı gerekmez. */
class OrderTest {

    private static final BigDecimal RATE = new BigDecimal("0.10");

    private final Order order = new Order(UUID.randomUUID(), "anahtar",
            new ShippingAddress("Ayşe Yılmaz", "05550000000", "Ankara", "Çankaya", "Atatürk Bulvarı 1", "06000"));

    @Test
    void totalsAndCommissionAreCalculatedFromItems() {
        SubOrder subOrder = order.addSubOrder(UUID.randomUUID(), "Diagon", RATE);
        subOrder.addItem(UUID.randomUUID(), UUID.randomUUID(), "Kitap", "Karton kapak", null, new BigDecimal("230.00"), 2);
        subOrder.addItem(UUID.randomUUID(), UUID.randomUUID(), "Defter", "A5", null, new BigDecimal("19.95"), 3);

        assertThat(subOrder.getSubtotal()).isEqualByComparingTo("519.85");
        // 519.85 × 0.10 = 51.985 → kuruşa yuvarlanınca 51.99
        assertThat(subOrder.getCommissionAmount()).isEqualByComparingTo("51.99");
        assertThat(subOrder.getSellerPayout()).isEqualByComparingTo("467.86");
        assertThat(order.getTotalAmount()).isEqualByComparingTo("519.85");
        assertThat(order.itemCount()).isEqualTo(5);
    }

    @Test
    void previewImagesSkipMissingAndRepeatedOnes() {
        SubOrder first = order.addSubOrder(UUID.randomUUID(), "Mavi", RATE);
        first.addItem(UUID.randomUUID(), UUID.randomUUID(), "Jean", "36", "/a.webp", new BigDecimal("10.00"), 1);
        first.addItem(UUID.randomUUID(), UUID.randomUUID(), "Jean", "38", "/a.webp", new BigDecimal("10.00"), 1);
        first.addItem(UUID.randomUUID(), UUID.randomUUID(), "Kemer", "Tek", null, new BigDecimal("10.00"), 1);
        SubOrder second = order.addSubOrder(UUID.randomUUID(), "Penti", RATE);
        second.addItem(UUID.randomUUID(), UUID.randomUUID(), "Çorap", "Tek", "/b.webp", new BigDecimal("10.00"), 1);
        second.addItem(UUID.randomUUID(), UUID.randomUUID(), "Boxer", "M", "/c.webp", new BigDecimal("10.00"), 1);

        assertThat(order.previewImageUrls(2)).containsExactly("/a.webp", "/b.webp");
        assertThat(order.previewImageUrls(5)).containsExactly("/a.webp", "/b.webp", "/c.webp");
    }

    @Test
    void oneSellerHasOnlyOneSubOrder() {
        UUID sellerId = UUID.randomUUID();
        order.addSubOrder(sellerId, "Apple", RATE);

        assertThatThrownBy(() -> order.addSubOrder(sellerId, "Apple", RATE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void paymentMovesOrderAndAllSubOrdersToPaid() {
        SubOrder first = paidSubOrders()[0];

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(order.getSubOrders()).allMatch(s -> s.getStatus() == OrderStatus.PAID);
        assertThatThrownBy(order::markPaid).isInstanceOf(BusinessException.class);
        assertThat(first.getStatus()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void orderFollowsTheSlowestSubOrder() {
        SubOrder[] subOrders = paidSubOrders();
        SubOrder fast = subOrders[0];
        SubOrder slow = subOrders[1];

        fast.advanceBySeller(OrderStatus.PREPARING);
        fast.advanceBySeller(OrderStatus.SHIPPED);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);

        slow.advanceBySeller(OrderStatus.PREPARING);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PREPARING);

        slow.advanceBySeller(OrderStatus.SHIPPED);
        fast.advanceBySeller(OrderStatus.DELIVERED);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.SHIPPED);

        slow.advanceBySeller(OrderStatus.DELIVERED);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.DELIVERED);
    }

    @Test
    void deliveredOrderCannotBeCancelled() {
        SubOrder[] subOrders = paidSubOrders();
        for (SubOrder subOrder : subOrders) {
            subOrder.advanceBySeller(OrderStatus.PREPARING);
            subOrder.advanceBySeller(OrderStatus.SHIPPED);
            subOrder.advanceBySeller(OrderStatus.DELIVERED);
        }

        assertThatThrownBy(order::cancel)
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("DELIVERED");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.DELIVERED);
    }

    @Test
    void unpaidOrderCancelsWithAllSubOrders() {
        order.addSubOrder(UUID.randomUUID(), "A", RATE);
        order.addSubOrder(UUID.randomUUID(), "B", RATE);

        order.cancel();

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getSubOrders()).allMatch(s -> s.getStatus() == OrderStatus.CANCELLED);
    }

    @Test
    void sellerCannotShipUnpaidSubOrder() {
        SubOrder subOrder = order.addSubOrder(UUID.randomUUID(), "A", RATE);

        assertThatThrownBy(() -> subOrder.advanceBySeller(OrderStatus.PREPARING))
                .isInstanceOf(BusinessException.class);
        assertThat(subOrder.getStatus()).isEqualTo(OrderStatus.CREATED);
    }

    @Test
    void sellerCannotSetPaymentOrCancellation() {
        SubOrder subOrder = paidSubOrders()[0];

        assertThatThrownBy(() -> subOrder.advanceBySeller(OrderStatus.CANCELLED))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> subOrder.advanceBySeller(OrderStatus.PAID))
                .isInstanceOf(BusinessException.class);
    }

    private SubOrder[] paidSubOrders() {
        SubOrder first = order.addSubOrder(UUID.randomUUID(), "A", RATE);
        SubOrder second = order.addSubOrder(UUID.randomUUID(), "B", RATE);
        order.markPaid();
        return new SubOrder[] {first, second};
    }
}
