package com.selimcagan.diagon.stock;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StockReservationTest {

    private StockReservation newReservation() {
        return new StockReservation(UUID.randomUUID(), UUID.randomUUID(), 1, Instant.now());
    }

    @Test
    void newReservationIsActive() {
        assertThat(newReservation().getStatus()).isEqualTo(ReservationStatus.ACTIVE);
    }

    @Test
    void releasedReservationCannotBeCommitted() {
        StockReservation reservation = newReservation();
        reservation.release();

        assertThatThrownBy(reservation::commit).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void committedReservationCannotBeReleased() {
        StockReservation reservation = newReservation();
        reservation.commit();

        assertThatThrownBy(reservation::release).isInstanceOf(IllegalStateException.class);
    }
}
