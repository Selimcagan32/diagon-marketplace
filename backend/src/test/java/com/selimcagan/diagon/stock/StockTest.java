package com.selimcagan.diagon.stock;

import com.selimcagan.diagon.common.exception.BusinessException;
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
    void reserveCommitAndReleaseMoveCounts() {
        Stock stock = new Stock(UUID.randomUUID(), 10);

        stock.reserve(4);
        assertThat(stock.available()).isEqualTo(6);

        stock.commitReserved(3);
        assertThat(stock.getQuantity()).isEqualTo(7);
        assertThat(stock.getReserved()).isEqualTo(1);

        stock.releaseReserved(1);
        assertThat(stock.getQuantity()).isEqualTo(7);
        assertThat(stock.available()).isEqualTo(7);
    }

    @Test
    void cannotReserveMoreThanAvailable() {
        Stock stock = new Stock(UUID.randomUUID(), 2);
        stock.reserve(2);

        assertThatThrownBy(() -> stock.reserve(1))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Yeterli stok yok");
    }

    @Test
    void quantityCannotDropBelowReserved() {
        Stock stock = new Stock(UUID.randomUUID(), 5);
        stock.reserve(3);

        assertThatThrownBy(() -> stock.changeQuantity(2))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void negativeQuantityIsRejected() {
        assertThatThrownBy(() -> new Stock(UUID.randomUUID(), -1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
