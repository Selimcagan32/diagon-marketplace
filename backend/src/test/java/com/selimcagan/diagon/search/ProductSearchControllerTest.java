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
                "/images/products/test.webp", new BigDecimal("1500.00"));
        when(searchService.search("termos", null, 0, 20))
                .thenReturn(new PageResponse<>(List.of(hit), 0, 20, 1, 1));

        assertThat(mvc.get().uri("/api/v1/search/products?q=termos"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.data.content[0].name").isEqualTo("Stanley Termos");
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
