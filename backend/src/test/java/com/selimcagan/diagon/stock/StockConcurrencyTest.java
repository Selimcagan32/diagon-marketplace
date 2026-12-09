package com.selimcagan.diagon.stock;

import com.selimcagan.diagon.common.exception.BusinessException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Son ürünü aynı anda birden fazla kişi almaya çalışırsa ne olur?
 * Test kasıtlı olarak @Transactional değildir: her istek kendi transaction'ını açar ve commit eder,
 * gerçek eşzamanlı siparişler gibi.
 */
@SpringBootTest
class StockConcurrencyTest {

    private static final int REQUESTS = 10;

    @Autowired
    private StockApi stockApi;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final UUID variantId = UUID.randomUUID();

    @AfterEach
    void cleanUp() {
        // Bu testin açtığı kayıtlar silinir; başka veriye dokunulmaz.
        jdbcTemplate.update("DELETE FROM stock.stock_reservations WHERE variant_id = ?", variantId);
        jdbcTemplate.update("DELETE FROM stock.stocks WHERE variant_id = ?", variantId);
    }

    @Test
    void tenConcurrentRequestsForLastUnitSellExactlyOne() throws Exception {
        stockApi.setQuantity(variantId, 1);

        ExecutorService pool = Executors.newFixedThreadPool(REQUESTS);
        CountDownLatch ready = new CountDownLatch(REQUESTS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();

        for (int i = 0; i < REQUESTS; i++) {
            results.add(pool.submit(() -> {
                ready.countDown();
                start.await();          // Bütün iş parçacıkları hazır olunca aynı anda başlar.
                try {
                    stockApi.reserve(UUID.randomUUID(), Map.of(variantId, 1));
                    return true;
                } catch (BusinessException ex) {
                    return false;       // "Yeterli stok yok"
                }
            }));
        }

        assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        int succeeded = 0;
        int failed = 0;
        for (Future<Boolean> result : results) {
            if (result.get(30, TimeUnit.SECONDS)) {
                succeeded++;
            } else {
                failed++;
            }
        }
        pool.shutdown();

        assertThat(succeeded).isEqualTo(1);
        assertThat(failed).isEqualTo(REQUESTS - 1);
        assertThat(stockApi.getLevel(variantId)).isEqualTo(new StockLevel(variantId, 1, 1, 0));
        Integer reservations = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM stock.stock_reservations WHERE variant_id = ?", Integer.class, variantId);
        assertThat(reservations).isEqualTo(1);
    }
}
