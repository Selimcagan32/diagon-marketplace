package com.selimcagan.diagon.stock;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Gerçek veritabanıyla çalışır; her test sonunda transaction geri alınır. */
@SpringBootTest
@Transactional
class StockServiceTest {

    /** V7 ile 20 adet stok verilen demo varyant (Nova X5, 128 GB). */
    private static final UUID SEEDED_VARIANT = UUID.fromString("bf13bd0b-aab8-52f7-b7bc-99875713877d");

    @Autowired
    private StockApi stockApi;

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
        assertThat(stockApi.getLevel(SEEDED_VARIANT).available()).isEqualTo(20);

        stockApi.setQuantity(SEEDED_VARIANT, 3);

        assertThat(stockApi.getLevel(SEEDED_VARIANT).available()).isEqualTo(3);
    }
}
