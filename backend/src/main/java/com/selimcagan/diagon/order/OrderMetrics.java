package com.selimcagan.diagon.order;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Sipariş modülünün iş metrikleri. HTTP metrikleri "kaç istek geldi"yi söyler; bu sayaç "kaç sipariş oluştu"yu.
 * Prometheus'ta adı diagon_orders_created_total; Grafana'daki "saatlik sipariş" paneli bunu okur.
 *
 * Sayaç Micrometer'ın çalıştığı her kopyada ayrı tutulur; Prometheus'ta kopyaların toplamı alınır.
 */
@Component
public class OrderMetrics {

    static final String ORDERS_CREATED = "diagon.orders.created";

    private final Counter ordersCreated;

    public OrderMetrics(MeterRegistry registry) {
        this.ordersCreated = Counter.builder(ORDERS_CREATED)
                .description("Oluşturulan sipariş sayısı")
                .register(registry);
    }

    /**
     * Siparişi transaction commit olunca sayar. Stok yetmediği için geri alınan sipariş sayılmaz;
     * sayaç hemen artırılsaydı Grafana'da hiç oluşmamış siparişler görünürdü.
     * Açık bir transaction içinden çağrılmalıdır.
     */
    void countCreatedAfterCommit() {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                ordersCreated.increment();
            }
        });
    }
}
