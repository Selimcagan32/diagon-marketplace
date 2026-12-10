package com.selimcagan.diagon.order;

import com.selimcagan.diagon.common.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static com.selimcagan.diagon.order.OrderStatus.CANCELLED;
import static com.selimcagan.diagon.order.OrderStatus.CREATED;
import static com.selimcagan.diagon.order.OrderStatus.DELIVERED;
import static com.selimcagan.diagon.order.OrderStatus.PAID;
import static com.selimcagan.diagon.order.OrderStatus.PREPARING;
import static com.selimcagan.diagon.order.OrderStatus.SHIPPED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Durum makinesinin bütün geçişleri: izin verilenler kabul edilir, geri kalan her şey reddedilir. */
class OrderStatusTest {

    /** Beklenen geçiş tablosu; burada olmayan her geçiş geçersizdir. */
    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = Map.of(
            CREATED, EnumSet.of(PAID, CANCELLED),
            PAID, EnumSet.of(PREPARING),
            PREPARING, EnumSet.of(SHIPPED),
            SHIPPED, EnumSet.of(DELIVERED),
            DELIVERED, EnumSet.noneOf(OrderStatus.class),
            CANCELLED, EnumSet.noneOf(OrderStatus.class));

    @ParameterizedTest
    @EnumSource(OrderStatus.class)
    void onlyAllowedTransitionsAreAccepted(OrderStatus from) {
        Arrays.stream(OrderStatus.values()).forEach(to -> {
            boolean expected = ALLOWED.get(from).contains(to);
            assertThat(from.canTransitionTo(to))
                    .as("%s -> %s", from, to)
                    .isEqualTo(expected);
        });
    }

    @Test
    void validTransitionReturnsNewStatus() {
        assertThat(CREATED.transitionTo(PAID)).isEqualTo(PAID);
    }

    @Test
    void deliveredOrderCannotBeCancelled() {
        assertThatThrownBy(() -> DELIVERED.transitionTo(CANCELLED))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("INVALID_STATUS_TRANSITION");
    }

    @Test
    void paidOrderCannotBeCancelledBecauseThereAreNoRefunds() {
        assertThatThrownBy(() -> PAID.transitionTo(CANCELLED))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void stepsCannotBeSkipped() {
        assertThatThrownBy(() -> PAID.transitionTo(SHIPPED))
                .isInstanceOf(BusinessException.class);
    }
}
