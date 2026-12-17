package com.selimcagan.diagon.catalog;

import com.selimcagan.diagon.stock.StockApi;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Ürün sayfasındaki stok durumu: adet yalnızca azken söylenir. Stok değişiklikleri test sonunda geri alınır. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProductAvailabilityTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private StockApi stockApi;

    @Test
    void reportsInStockLowAndOutOfStockWithoutExactCountWhenPlenty() {
        Product product = productRepository.findAllByActiveTrue().stream()
                .filter(p -> p.getVariants().size() >= 3)
                .findFirst()
                .orElseThrow();
        UUID plenty = product.getVariants().get(0).getId();
        UUID low = product.getVariants().get(1).getId();
        UUID out = product.getVariants().get(2).getId();
        stockApi.setQuantity(plenty, 40);
        stockApi.setQuantity(low, 3);
        stockApi.setQuantity(out, 0);

        var body = assertThat(mvc.get().uri("/api/v1/products/{id}/availability", product.getId()))
                .hasStatusOk().bodyJson();

        body.extractingPath("$.data[?(@.variantId == '%s')].status".formatted(plenty)).asArray().containsExactly("IN_STOCK");
        body.extractingPath("$.data[?(@.variantId == '%s')].remaining".formatted(plenty)).asArray().containsExactly((Object) null);
        body.extractingPath("$.data[?(@.variantId == '%s')].status".formatted(low)).asArray().containsExactly("LOW");
        body.extractingPath("$.data[?(@.variantId == '%s')].remaining".formatted(low)).asArray().containsExactly(3);
        body.extractingPath("$.data[?(@.variantId == '%s')].status".formatted(out)).asArray().containsExactly("OUT_OF_STOCK");
    }

    @Test
    void unknownProductIsNotFound() {
        assertThat(mvc.get().uri("/api/v1/products/{id}/availability", UUID.randomUUID())).hasStatus(404);
    }
}
