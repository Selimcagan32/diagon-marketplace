package com.selimcagan.diagon.search;

import com.selimcagan.diagon.catalog.CategoryService;
import com.selimcagan.diagon.catalog.CategoryTreeResponse;
import com.selimcagan.diagon.catalog.ProductChangedEvent;
import com.selimcagan.diagon.common.api.PageResponse;
import com.selimcagan.diagon.common.exception.NotFoundException;
import com.selimcagan.diagon.common.exception.ServiceUnavailableException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Arama gerçek OpenSearch'te, test indeksinde denenir. Kategoriler seed verisinden gelir:
 * bir ana kategori, onun bir alt kategorisi ve başka bir ana kategori.
 */
@SpringBootTest(properties = {
        "diagon.search.product-index=" + ProductIndexTest.TEST_INDEX,
        "spring.kafka.listener.auto-startup=false"})
class ProductSearchServiceTest {

    @Autowired
    private ProductSearchService searchService;

    @Autowired
    private ProductIndexConsumer consumer;

    @Autowired
    private ProductIndex productIndex;

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private OpenSearchClient client;

    private UUID parentCategory;
    private UUID childCategory;
    private UUID otherCategory;

    @BeforeEach
    void indexProducts() throws IOException {
        deleteIndex();
        productIndex.ensureExists();

        List<CategoryTreeResponse> roots = categoryService.tree();
        CategoryTreeResponse parent = roots.stream().filter(c -> !c.children().isEmpty()).findFirst().orElseThrow();
        parentCategory = parent.id();
        childCategory = parent.children().getFirst().id();
        otherCategory = roots.stream().filter(c -> !c.id().equals(parentCategory)).findFirst().orElseThrow().id();

        index("Stanley Classic Vakumlu Termos 1,9 L", "Stanley", childCategory, "1500.00");
        index("Sony WH-1000XM6 Kablosuz Kulaklık", "Sony", childCategory, "12999.00");
        index("Yüzüklerin Efendisi Üçlemesi", null, otherCategory, "950.00");
        index("Kadın V Yaka Kısa Kollu Tişört Kırmızı", null, otherCategory, "299.90");
        index("Mavi 3'lü Bol Kesim Basic Tişört", "Mavi", otherCategory, "499.90");
        client.indices().refresh(r -> r.index(ProductIndexTest.TEST_INDEX));
    }

    @AfterEach
    void deleteIndex() throws IOException {
        client.indices().delete(d -> d.index(ProductIndexTest.TEST_INDEX).ignoreUnavailable(true));
    }

    @Test
    void toleratesTyposAndMissingTurkishCharacters() {
        assertThat(names(search("termoss"))).containsExactly("Stanley Classic Vakumlu Termos 1,9 L");
        assertThat(names(search("kulaklik"))).containsExactly("Sony WH-1000XM6 Kablosuz Kulaklık");
        assertThat(names(search("yuzuklerin efendsi"))).containsExactly("Yüzüklerin Efendisi Üçlemesi");
    }

    @Test
    void findsSuffixedWords() {
        assertThat(names(search("tişörtler"))).containsExactlyInAnyOrder(
                "Kadın V Yaka Kısa Kollu Tişört Kırmızı", "Mavi 3'lü Bol Kesim Basic Tişört");
    }

    @Test
    void everyWordMustMatch() {
        assertThat(names(search("sony termos"))).isEmpty();
        assertThat(names(search("mavi tişört"))).containsExactly("Mavi 3'lü Bol Kesim Basic Tişört");
    }

    @Test
    void returnsCardFields() {
        ProductSearchHit hit = search("termos").content().getFirst();

        assertThat(hit.id()).isNotNull();
        assertThat(hit.categoryId()).isEqualTo(childCategory);
        assertThat(hit.minPrice()).isEqualByComparingTo("1500.00");
        assertThat(hit.imageUrl()).isEqualTo("/images/products/test.webp");
    }

    @Test
    void categoryFilterIncludesSubcategories() {
        assertThat(names(searchService.search("termos", parentCategory, 0, 20)))
                .containsExactly("Stanley Classic Vakumlu Termos 1,9 L");
        assertThat(names(searchService.search("termos", otherCategory, 0, 20))).isEmpty();
    }

    @Test
    void unknownCategoryIsNotFound() {
        assertThatThrownBy(() -> searchService.search("termos", UUID.randomUUID(), 0, 20))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void pagesResults() {
        PageResponse<ProductSearchHit> second = searchService.search("tişört", null, 1, 1);

        assertThat(second.content()).hasSize(1);
        assertThat(second.page()).isEqualTo(1);
        assertThat(second.totalElements()).isEqualTo(2);
        assertThat(second.totalPages()).isEqualTo(2);
    }

    @Test
    void pageBeyondResultWindowIsEmptyButCountsTotal() {
        PageResponse<ProductSearchHit> far = searchService.search("tişört", null, 10_000, 20);

        assertThat(far.content()).isEmpty();
        assertThat(far.totalElements()).isEqualTo(2);
    }

    @Test
    void missingIndexMeansSearchUnavailable() throws IOException {
        deleteIndex();

        assertThatThrownBy(() -> search("termos"))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("Arama");
    }

    private PageResponse<ProductSearchHit> search(String text) {
        return searchService.search(text, null, 0, 20);
    }

    private static List<String> names(PageResponse<ProductSearchHit> page) {
        return page.content().stream().map(ProductSearchHit::name).toList();
    }

    private void index(String name, String brand, UUID categoryId, String price) throws IOException {
        Map<String, Object> attributes = brand == null ? Map.of() : Map.of("marka", brand);
        consumer.apply(new ProductChangedEvent(UUID.randomUUID(), UUID.randomUUID(), categoryId, name, null,
                attributes, "/images/products/test.webp", true,
                List.of(new ProductChangedEvent.Variant(UUID.randomUUID(), "SKU", "Tek", new BigDecimal(price))),
                Instant.now()));
    }
}
