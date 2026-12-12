package com.selimcagan.diagon.order;

import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Sipariş sayacı sadece commit edilen siparişleri sayar. Test @Transactional değildir; commit ve
 * geri alma TransactionTemplate ile gerçekten yapılır. Veritabanına bir şey yazılmaz.
 */
@SpringBootTest
class OrderMetricsTest {

    @Autowired
    private OrderMetrics metrics;

    @Autowired
    private MeterRegistry registry;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Test
    void committedOrderIsCounted() {
        double before = count();

        transactionTemplate.executeWithoutResult(status -> {
            metrics.countCreatedAfterCommit();
            // Commit'ten önce sayaç artmamış olmalı.
            assertThat(count()).isEqualTo(before);
        });

        assertThat(count()).isEqualTo(before + 1);
    }

    @Test
    void rolledBackOrderIsNotCounted() {
        double before = count();

        transactionTemplate.executeWithoutResult(status -> {
            metrics.countCreatedAfterCommit();
            status.setRollbackOnly();
        });

        assertThat(count()).isEqualTo(before);
    }

    @Test
    void mustBeCalledInsideTransaction() {
        assertThatThrownBy(() -> metrics.countCreatedAfterCommit()).isInstanceOf(IllegalStateException.class);
    }

    private double count() {
        return registry.get(OrderMetrics.ORDERS_CREATED).counter().count();
    }
}
