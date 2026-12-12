package com.selimcagan.diagon.search;

import com.selimcagan.diagon.catalog.CatalogApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boş indeksin katalogdaki seed ürünleriyle doldurulması, test indeksinde denenir.
 */
@SpringBootTest(properties = {
        "diagon.search.product-index=" + ProductIndexTest.TEST_INDEX,
        "spring.kafka.listener.auto-startup=false"})
class ProductIndexInitializerTest {

    @Autowired
    private ProductIndexInitializer initializer;

    @Autowired
    private CatalogApi catalogApi;

    @Autowired
    private OpenSearchClient client;

    @BeforeEach
    @AfterEach
    void deleteTestIndex() throws IOException {
        client.indices().delete(d -> d.index(ProductIndexTest.TEST_INDEX).ignoreUnavailable(true));
    }

    @Test
    void fillsEmptyIndexWithActiveProductsOnlyOnce() throws IOException {
        long sellable = catalogApi.findActiveProductSnapshots().stream()
                .filter(product -> !product.variants().isEmpty())
                .count();

        assertThat(initializer.fillIfEmpty()).isPositive();

        client.indices().refresh(r -> r.index(ProductIndexTest.TEST_INDEX));
        assertThat(client.count(c -> c.index(ProductIndexTest.TEST_INDEX)).count()).isEqualTo(sellable);
        assertThat(initializer.fillIfEmpty()).isZero();
    }
}
