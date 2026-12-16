package com.selimcagan.diagon.recommendation;

import com.selimcagan.diagon.catalog.ProductFilters;
import com.selimcagan.diagon.catalog.ProductService;
import com.selimcagan.diagon.catalog.ProductSort;
import com.selimcagan.diagon.catalog.ProductSummaryResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Öneri adresi: giriş istemez; ml-service'ten gelen kimlikler katalogdan ürün kartına çevrilir.
 * ml-service istemcisi taklit edilir, katalog gerçek veritabanından (seed ürünleri) okunur.
 */
@SpringBootTest
@AutoConfigureMockMvc
class RecommendationControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private ProductService productService;

    @MockitoBean
    private RecommendationClient client;

    @Test
    void recommendationsArePublicAndKeepServiceOrder() {
        List<ProductSummaryResponse> products = productService.listActive(ProductFilters.none(), ProductSort.NEWEST, 0, 3).content();
        UUID product = products.get(0).id();
        UUID first = products.get(2).id();
        UUID second = products.get(1).id();
        when(client.recommend(product, RecommendationService.MAX_RECOMMENDATIONS)).thenReturn(List.of(first, second));

        assertThat(mvc.get().uri("/api/v1/products/{id}/recommendations", product))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.data[*].id").isEqualTo(List.of(first.toString(), second.toString()));
    }

    @Test
    void unknownProductsAreLeftOut() {
        List<ProductSummaryResponse> products = productService.listActive(ProductFilters.none(), ProductSort.NEWEST, 0, 2).content();
        UUID product = products.get(0).id();
        UUID known = products.get(1).id();
        when(client.recommend(product, RecommendationService.MAX_RECOMMENDATIONS))
                .thenReturn(List.of(UUID.randomUUID(), known));

        assertThat(mvc.get().uri("/api/v1/products/{id}/recommendations", product))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.data[*].id").isEqualTo(List.of(known.toString()));
    }

    @Test
    void noRecommendationsReturnsEmptyList() {
        UUID product = UUID.randomUUID();
        when(client.recommend(product, RecommendationService.MAX_RECOMMENDATIONS)).thenReturn(List.of());

        assertThat(mvc.get().uri("/api/v1/products/{id}/recommendations", product))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.data").isEqualTo(List.of());
    }
}
