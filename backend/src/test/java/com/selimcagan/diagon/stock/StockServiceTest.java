package com.selimcagan.diagon.stock;

import com.selimcagan.diagon.common.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Gerçek veritabanıyla çalışır; her test sonunda transaction geri alınır. */
@SpringBootTest
@Transactional
class StockServiceTest {

    /** V10 ile 20 adet stok verilen demo varyant (iPhone 17 Pro Max, 256 GB). */
    private static final UUID SEEDED_VARIANT = UUID.fromString("416e45f5-9401-5837-a14a-53aad40c4424");

    @Autowired
    private StockApi stockApi;

    @Autowired
    private StockReservationRepository reservationRepository;

    @Test
    void variantWithoutStockRecordHasNothingAvailable() {
        UUID variantId = UUID.randomUUID();

        StockLevel level = stockApi.getLevel(variantId);

        assertThat(level).isEqualTo(new StockLevel(variantId, 0, 0, 0));
    }

    @Test
    void setQuantityCreatesStockRecord() {
        UUID variantId = UUID.randomUUID();

        stockApi.setQuantity(variantId, 7);

        assertThat(stockApi.getLevel(variantId)).isEqualTo(new StockLevel(variantId, 7, 0, 7));
    }

    @Test
    void setQuantityUpdatesSeededStock() {
        // Yerel veritabanındaki açık siparişler stok ayırmış olabilir; bu yüzden satılabilir adede değil toplam adede bakılır.
        assertThat(stockApi.getLevel(SEEDED_VARIANT).quantity()).isEqualTo(20);

        stockApi.setQuantity(SEEDED_VARIANT, 10);

        assertThat(stockApi.getLevel(SEEDED_VARIANT).quantity()).isEqualTo(10);
    }

    @Test
    void reserveHoldsStockForFifteenMinutes() {
        UUID variantId = newVariantWithStock(5);
        UUID orderId = UUID.randomUUID();
        Instant before = Instant.now();

        stockApi.reserve(orderId, Map.of(variantId, 2));

        assertThat(stockApi.getLevel(variantId)).isEqualTo(new StockLevel(variantId, 5, 2, 3));
        StockReservation reservation = reservationRepository.findAllByOrderIdOrderByVariantId(orderId).getFirst();
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.ACTIVE);
        assertThat(reservation.getExpiresAt()).isAfterOrEqualTo(before.plus(Duration.ofMinutes(15)));
    }

    @Test
    void reserveIsAllOrNothing() {
        UUID enough = newVariantWithStock(5);
        UUID notEnough = newVariantWithStock(1);
        UUID orderId = UUID.randomUUID();

        assertThatThrownBy(() -> stockApi.reserve(orderId, Map.of(enough, 2, notEnough, 2)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Yeterli stok yok");

        assertThat(stockApi.getLevel(enough).reserved()).isZero();
        assertThat(stockApi.getLevel(notEnough).reserved()).isZero();
        assertThat(reservationRepository.existsByOrderId(orderId)).isFalse();
    }

    @Test
    void reserveFailsForVariantWithoutStockRecord() {
        assertThatThrownBy(() -> stockApi.reserve(UUID.randomUUID(), Map.of(UUID.randomUUID(), 1)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void sameOrderCannotReserveTwice() {
        UUID variantId = newVariantWithStock(5);
        UUID orderId = UUID.randomUUID();
        stockApi.reserve(orderId, Map.of(variantId, 1));

        assertThatThrownBy(() -> stockApi.reserve(orderId, Map.of(variantId, 1)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void commitRemovesReservedUnitsFromStock() {
        UUID variantId = newVariantWithStock(5);
        UUID orderId = UUID.randomUUID();
        stockApi.reserve(orderId, Map.of(variantId, 2));

        stockApi.commit(orderId);
        stockApi.commit(orderId);

        assertThat(stockApi.getLevel(variantId)).isEqualTo(new StockLevel(variantId, 3, 0, 3));
    }

    @Test
    void releaseReturnsReservedUnitsToSale() {
        UUID variantId = newVariantWithStock(5);
        UUID orderId = UUID.randomUUID();
        stockApi.reserve(orderId, Map.of(variantId, 2));

        stockApi.release(orderId);
        stockApi.release(orderId);

        assertThat(stockApi.getLevel(variantId)).isEqualTo(new StockLevel(variantId, 5, 0, 5));
    }

    @Test
    void releasedReservationCannotBeCommitted() {
        UUID variantId = newVariantWithStock(5);
        UUID orderId = UUID.randomUUID();
        stockApi.reserve(orderId, Map.of(variantId, 2));
        stockApi.release(orderId);

        assertThatThrownBy(() -> stockApi.commit(orderId))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void committedReservationCannotBeReleased() {
        UUID variantId = newVariantWithStock(5);
        UUID orderId = UUID.randomUUID();
        stockApi.reserve(orderId, Map.of(variantId, 2));
        stockApi.commit(orderId);

        assertThatThrownBy(() -> stockApi.release(orderId))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void isReservedUntilChecksStatusAndExpiry() {
        UUID variantId = newVariantWithStock(5);
        UUID orderId = UUID.randomUUID();
        stockApi.reserve(orderId, Map.of(variantId, 1));
        Instant now = Instant.now();

        // 15 dakikalık rezervasyon 14 dakika sonra hâlâ geçerli, 16 dakika sonra değil.
        assertThat(stockApi.isReservedUntil(orderId, now.plus(Duration.ofMinutes(14)))).isTrue();
        assertThat(stockApi.isReservedUntil(orderId, now.plus(Duration.ofMinutes(16)))).isFalse();

        // Serbest kalmış rezervasyon süresi dolmasa da geçerli sayılmaz.
        stockApi.release(orderId);
        assertThat(stockApi.isReservedUntil(orderId, now)).isFalse();

        // Rezervasyonu olmayan sipariş.
        assertThat(stockApi.isReservedUntil(UUID.randomUUID(), now)).isFalse();
    }

    private UUID newVariantWithStock(int quantity) {
        UUID variantId = UUID.randomUUID();
        stockApi.setQuantity(variantId, quantity);
        return variantId;
    }
}
