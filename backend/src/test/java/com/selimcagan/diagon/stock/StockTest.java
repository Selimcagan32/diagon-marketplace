package com.selimcagan.diagon.stock;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StockTest {

    @Test
    void newStockIsFullyAvailable() {
        Stock stock = new Stock(UUID.randomUUID(), 5);

        assertThat(stock.getQuantity()).isEqualTo(5);
        assertThat(stock.getReserved()).isZero();
        assertThat(stock.available()).isEqualTo(5);
    }

    @Test
    void changeQuantityUpdatesAvailable() {
        Stock stock = new Stock(UUID.randomUUID(), 5);

        stock.changeQuantity(12);

        assertThat(stock.available()).isEqualTo(12);
    }

    @Test
    void negativeQuantityIsRejected() {
        assertThatThrownBy(() -> new Stock(UUID.randomUUID(), -1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
