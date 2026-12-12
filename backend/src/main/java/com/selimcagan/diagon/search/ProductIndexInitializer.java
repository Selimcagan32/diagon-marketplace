package com.selimcagan.diagon.search;

import com.selimcagan.diagon.catalog.CatalogApi;
import com.selimcagan.diagon.catalog.ProductChangedEvent;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;

/**
 * Uygulama açılınca ürün indeksini hazırlar: indeks yoksa oluşturur, boşsa katalogdaki aktif
 * ürünlerle doldurur. Seed verisi (Flyway) product.changed olayı üretmediği için ilk dolum
 * olaylardan gelemez; sonraki her değişiklik ProductIndexConsumer ile gelir.
 *
 * Doldurma ProductIndexConsumer.apply'ı kullanır; belge, olaydan nasıl yazılıyorsa öyle yazılır.
 * Aynı anda gelen bir olay varsa sürüm kuralı yeni olanı korur.
 *
 * OpenSearch kapalıysa uygulama yine açılır; sadece arama çalışmaz.
 */
@Component
class ProductIndexInitializer {

    private static final Logger log = LoggerFactory.getLogger(ProductIndexInitializer.class);

    private final ProductIndex productIndex;
    private final ProductIndexConsumer consumer;
    private final CatalogApi catalogApi;
    private final OpenSearchClient client;

    ProductIndexInitializer(ProductIndex productIndex, ProductIndexConsumer consumer, CatalogApi catalogApi,
                            OpenSearchClient client) {
        this.productIndex = productIndex;
        this.consumer = consumer;
        this.catalogApi = catalogApi;
        this.client = client;
    }

    @EventListener(ApplicationReadyEvent.class)
    void onStartup() {
        try {
            fillIfEmpty();
        } catch (IOException | RuntimeException e) {
            log.warn("Ürün indeksi hazırlanamadı ({}); arama OpenSearch açılana kadar çalışmaz: {}",
                    productIndex.name(), e.getMessage());
        }
    }

    /**
     * @return indekse yazılan ürün sayısı; indeks boş değilse 0
     */
    int fillIfEmpty() throws IOException {
        productIndex.ensureExists();
        long count = client.count(c -> c.index(productIndex.name())).count();
        if (count > 0) {
            return 0;
        }
        List<ProductChangedEvent> products = catalogApi.findActiveProductSnapshots();
        for (ProductChangedEvent product : products) {
            consumer.apply(product);
        }
        log.info("Ürün indeksi katalogdan dolduruldu: {} ürün", products.size());
        return products.size();
    }
}
