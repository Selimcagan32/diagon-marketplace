package com.selimcagan.diagon.search;

import com.selimcagan.diagon.common.api.PageResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Arama adresi: giriş istemez, sorgu metni doğrulanır. Servis taklit edilir; aramanın kendisi
 * ProductSearchServiceTest'te denenir.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ProductSearchControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private ProductSearchService searchService;

    @Test
    void searchIsPublic() {
        ProductSearchHit hit = new ProductSearchHit(UUID.randomUUID(), "Stanley Termos", UUID.randomUUID(),
                "/images/products/test.webp", new BigDecimal("1500.00"), "Stanley", UUID.randomUUID(), "Diagon");
        when(searchService.search("termos", SearchFilters.none(), SearchSort.RELEVANCE, 0, 20))
                .thenReturn(new ProductSearchResponse(new PageResponse<>(List.of(hit), 0, 20, 1, 1),
                        List.of(new ProductSearchResponse.BrandCount("Stanley", 1))));

        var response = assertThat(mvc.get().uri("/api/v1/search/products?q=termos")).hasStatusOk().bodyJson();
        response.extractingPath("$.data.results.content[0].name").isEqualTo("Stanley Termos");
        response.extractingPath("$.data.brands[0].name").isEqualTo("Stanley");
    }

    @Test
    void passesFiltersAndSort() {
        SearchFilters filters = new SearchFilters(null, List.of("Mavi", "Nike"),
                new BigDecimal("100"), new BigDecimal("500"));
        when(searchService.search("tisort", filters, SearchSort.PRICE_ASC, 0, 20))
                .thenReturn(new ProductSearchResponse(new PageResponse<>(List.of(), 0, 20, 0, 0), List.of()));

        assertThat(mvc.get().uri("/api/v1/search/products?q=tisort&brand=Mavi&brand=Nike"
                + "&minPrice=100&maxPrice=500&sort=PRICE_ASC"))
                .hasStatusOk();
        verify(searchService).search("tisort", filters, SearchSort.PRICE_ASC, 0, 20);
    }

    @Test
    void negativePriceIsRejected() {
        assertThat(mvc.get().uri("/api/v1/search/products?q=tisort&minPrice=-1"))
                .hasStatus(400);
        verifyNoInteractions(searchService);
    }

    @Test
    void blankQueryIsRejected() {
        assertThat(mvc.get().uri("/api/v1/search/products").param("q", "  "))
                .hasStatus(400)
                .bodyJson()
                .extractingPath("$.error.fieldErrors.q").isEqualTo("Arama metni boş olamaz");
        verifyNoInteractions(searchService);
    }
}
