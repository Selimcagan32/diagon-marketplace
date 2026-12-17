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

    /** Örnek veride (V25) olan satıcı; kartta mağaza adının dolduğu görülsün diye. */
    private static final UUID DIAGON_SELLER = UUID.fromString("e510741e-0098-5cd7-90d0-5c4977988993");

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
    private String parentCategoryName;
    private UUID childCategory;
    private UUID otherCategory;

    /** Her indekslenen ürün bir öncekinden bir dakika sonra eklenmiş sayılır. */
    private Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");

    @BeforeEach
    void indexProducts() throws IOException {
        deleteIndex();
        productIndex.ensureExists();

        List<CategoryTreeResponse> roots = categoryService.tree();
        CategoryTreeResponse parent = roots.stream().filter(c -> !c.children().isEmpty()).findFirst().orElseThrow();
        parentCategory = parent.id();
        parentCategoryName = parent.name();
        childCategory = parent.children().getFirst().id();
        otherCategory = roots.stream().filter(c -> !c.id().equals(parentCategory)).findFirst().orElseThrow().id();

        index("Stanley Classic Vakumlu Termos 1,9 L", "Stanley", childCategory, "1500.00");
        index("Sony WH-1000XM6 Kablosuz Kulaklık", "Sony", childCategory, "12999.00");
        index("Yüzüklerin Efendisi Üçlemesi", null, otherCategory, "950.00");
        index("Kadın V Yaka Kısa Kollu Tişört Kırmızı", null, otherCategory, "299.90");
        index("Mavi 3'lü Bol Kesim Basic Tişört", "Mavi", otherCategory, "499.90");
        index("Mavi Bisiklet Yaka Tişört", "Mavi", otherCategory, "199.90");
        index("Nike Spor Tişört", "Nike", otherCategory, "899.90");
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
                "Kadın V Yaka Kısa Kollu Tişört Kırmızı", "Mavi 3'lü Bol Kesim Basic Tişört",
                "Mavi Bisiklet Yaka Tişört", "Nike Spor Tişört");
    }

    @Test
    void everyWordMustMatch() {
        assertThat(names(search("sony termos"))).isEmpty();
        assertThat(names(search("basic tişört"))).containsExactly("Mavi 3'lü Bol Kesim Basic Tişört");
    }

    @Test
    void returnsCardFields() {
        ProductSearchHit hit = search("termos").content().getFirst();

        assertThat(hit.id()).isNotNull();
        assertThat(hit.categoryId()).isEqualTo(childCategory);
        assertThat(hit.minPrice()).isEqualByComparingTo("1500.00");
        assertThat(hit.imageUrl()).isEqualTo("/images/products/test.webp");
        assertThat(hit.brand()).isEqualTo("Stanley");
        assertThat(hit.storeName()).isEqualTo("Diagon");
    }

    @Test
    void categoryFilterIncludesSubcategories() {
        assertThat(names(searchService.search("termos", SearchFilters.category(parentCategory), SearchSort.RELEVANCE, 0, 20).results()))
                .containsExactly("Stanley Classic Vakumlu Termos 1,9 L");
        assertThat(names(searchService.search("termos", SearchFilters.category(otherCategory), SearchSort.RELEVANCE, 0, 20).results())).isEmpty();
    }

    @Test
    void findsProductsByCategoryNameIncludingSubcategories() {
        // Ürünler alt kategoride; üst kategorinin adıyla aranınca da bulunur ("kitap" → romanlar).
        assertThat(names(search(parentCategoryName))).contains(
                "Stanley Classic Vakumlu Termos 1,9 L", "Sony WH-1000XM6 Kablosuz Kulaklık");
    }

    @Test
    void findsBooksByAuthor() throws IOException {
        consumer.apply(new ProductChangedEvent(UUID.randomUUID(), DIAGON_SELLER, otherCategory, List.of(),
                "Kuyucaklı Yusuf", null, Map.of("yazar", "Sabahattin Ali"), "/images/products/test.webp", true,
                List.of(new ProductChangedEvent.Variant(UUID.randomUUID(), "SKU", "Tek", new BigDecimal("195.00"))),
                nextCreatedAt(), Instant.now()));
        client.indices().refresh(r -> r.index(ProductIndexTest.TEST_INDEX));

        assertThat(names(search("sabahattin ali"))).containsExactly("Kuyucaklı Yusuf");
    }

    @Test
    void descriptionMatchesOnlyWholeWords() throws IOException {
        consumer.apply(new ProductChangedEvent(UUID.randomUUID(), DIAGON_SELLER, otherCategory, List.of(),
                "Pamuklu Boxer", "Renginin korunması için ters çevrilerek yıkanmalıdır.", Map.of(),
                "/images/products/test.webp", true,
                List.of(new ProductChangedEvent.Variant(UUID.randomUUID(), "SKU", "Tek", new BigDecimal("199.00"))),
                nextCreatedAt(), Instant.now()));
        client.indices().refresh(r -> r.index(ProductIndexTest.TEST_INDEX));

        // "ters", "termos"a iki harf uzak; açıklamada yazım hatası toleransı yok, boxer gelmez.
        assertThat(names(search("termos"))).containsExactly("Stanley Classic Vakumlu Termos 1,9 L");
        assertThat(names(search("çevrilerek"))).containsExactly("Pamuklu Boxer");
    }

    @Test
    void suggestionsCompleteTheLastWord() {
        assertThat(searchService.suggest("term", 5)).extracting(ProductSearchHit::name)
                .containsExactly("Stanley Classic Vakumlu Termos 1,9 L");
        assertThat(searchService.suggest("mavi tiş", 5)).extracting(ProductSearchHit::name)
                .containsExactlyInAnyOrder("Mavi 3'lü Bol Kesim Basic Tişört", "Mavi Bisiklet Yaka Tişört");
        assertThat(searchService.suggest("yuzuk", 5)).extracting(ProductSearchHit::name)
                .containsExactly("Yüzüklerin Efendisi Üçlemesi");
    }

    @Test
    void unknownCategoryIsNotFound() {
        assertThatThrownBy(() -> searchService.search("termos", SearchFilters.category(UUID.randomUUID()),
                SearchSort.RELEVANCE, 0, 20))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void pagesResults() {
        PageResponse<ProductSearchHit> second = searchService.search("tişört", SearchFilters.none(),
                SearchSort.RELEVANCE, 1, 1).results();

        assertThat(second.content()).hasSize(1);
        assertThat(second.page()).isEqualTo(1);
        assertThat(second.totalElements()).isEqualTo(4);
        assertThat(second.totalPages()).isEqualTo(4);
    }

    @Test
    void pageBeyondResultWindowIsEmptyButCountsTotal() {
        PageResponse<ProductSearchHit> far = searchService.search("tişört", SearchFilters.none(),
                SearchSort.RELEVANCE, 10_000, 20).results();

        assertThat(far.content()).isEmpty();
        assertThat(far.totalElements()).isEqualTo(4);
    }

    @Test
    void filtersByBrand() {
        assertThat(names(search("tişört", filters(List.of("Mavi"), null, null), SearchSort.RELEVANCE)))
                .containsExactlyInAnyOrder("Mavi 3'lü Bol Kesim Basic Tişört", "Mavi Bisiklet Yaka Tişört");
        assertThat(names(search("tişört", filters(List.of("Mavi", "Nike"), null, null), SearchSort.RELEVANCE)))
                .hasSize(3);
    }

    @Test
    void filtersByPriceRangeInclusive() {
        assertThat(names(search("tişört", filters(List.of(), "299.90", "499.90"), SearchSort.RELEVANCE)))
                .containsExactlyInAnyOrder("Kadın V Yaka Kısa Kollu Tişört Kırmızı", "Mavi 3'lü Bol Kesim Basic Tişört");
        assertThat(names(search("tişört", filters(List.of(), "800", null), SearchSort.RELEVANCE)))
                .containsExactly("Nike Spor Tişört");
    }

    @Test
    void sortsByPrice() {
        assertThat(names(search("tişört", SearchFilters.none(), SearchSort.PRICE_ASC))).containsExactly(
                "Mavi Bisiklet Yaka Tişört", "Kadın V Yaka Kısa Kollu Tişört Kırmızı",
                "Mavi 3'lü Bol Kesim Basic Tişört", "Nike Spor Tişört");
        assertThat(names(search("tişört", SearchFilters.none(), SearchSort.PRICE_DESC)).getFirst())
                .isEqualTo("Nike Spor Tişört");
    }

    @Test
    void sortsByNewest() {
        assertThat(names(search("tişört", SearchFilters.none(), SearchSort.NEWEST))).containsExactly(
                "Nike Spor Tişört", "Mavi Bisiklet Yaka Tişört", "Mavi 3'lü Bol Kesim Basic Tişört",
                "Kadın V Yaka Kısa Kollu Tişört Kırmızı");
    }

    @Test
    void sortsByNameInTurkishAlphabeticalOrder() throws IOException {
        index("Zarf Dosya", null, otherCategory, "10.00");
        index("Şeffaf Dosya", null, otherCategory, "10.00");
        index("Sarı Dosya", null, otherCategory, "10.00");
        index("çizgili dosya", null, otherCategory, "10.00");
        client.indices().refresh(r -> r.index(ProductIndexTest.TEST_INDEX));

        assertThat(names(search("dosya", SearchFilters.none(), SearchSort.NAME)))
                .containsExactly("çizgili dosya", "Sarı Dosya", "Şeffaf Dosya", "Zarf Dosya");
    }

    @Test
    void brandListCountsMatchesAndIgnoresBrandAndPriceFilters() {
        ProductSearchResponse response = searchService.search("tişört", filters(List.of("Nike"), "500", null),
                SearchSort.RELEVANCE, 0, 20);

        assertThat(names(response.results())).containsExactly("Nike Spor Tişört");
        // Ürünü markasız olan sayılmaz; seçili marka ve fiyat listeyi daraltmaz.
        assertThat(response.brands()).containsExactly(
                new ProductSearchResponse.BrandCount("Mavi", 2), new ProductSearchResponse.BrandCount("Nike", 1));
    }

    @Test
    void missingIndexMeansSearchUnavailable() throws IOException {
        deleteIndex();

        assertThatThrownBy(() -> search("termos"))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("Arama");
    }

    private PageResponse<ProductSearchHit> search(String text) {
        return search(text, SearchFilters.none(), SearchSort.RELEVANCE);
    }

    private PageResponse<ProductSearchHit> search(String text, SearchFilters filters, SearchSort sort) {
        return searchService.search(text, filters, sort, 0, 20).results();
    }

    @Test
    void categoryFilterIncludesExtraCategories() throws IOException {
        index("New Balance 530 Unisex Ayakkabı", "New Balance", otherCategory, List.of(childCategory), "4499.00");
        client.indices().refresh(r -> r.index(ProductIndexTest.TEST_INDEX));

        assertThat(names(searchService.search("ayakkabı", SearchFilters.category(parentCategory),
                SearchSort.RELEVANCE, 0, 20).results())).containsExactly("New Balance 530 Unisex Ayakkabı");
        assertThat(names(searchService.search("ayakkabı", SearchFilters.category(otherCategory),
                SearchSort.RELEVANCE, 0, 20).results())).containsExactly("New Balance 530 Unisex Ayakkabı");
    }

    private static SearchFilters filters(List<String> brands, String minPrice, String maxPrice) {
        return new SearchFilters(null, brands, minPrice == null ? null : new BigDecimal(minPrice),
                maxPrice == null ? null : new BigDecimal(maxPrice));
    }

    private static List<String> names(PageResponse<ProductSearchHit> page) {
        return page.content().stream().map(ProductSearchHit::name).toList();
    }

    private void index(String name, String brand, UUID categoryId, String price) throws IOException {
        index(name, brand, categoryId, List.of(), price);
    }

    private void index(String name, String brand, UUID categoryId, List<UUID> extraCategoryIds, String price)
            throws IOException {
        Map<String, Object> attributes = brand == null ? Map.of() : Map.of("marka", brand);
        consumer.apply(new ProductChangedEvent(UUID.randomUUID(), DIAGON_SELLER, categoryId, extraCategoryIds,
                name, null,
                attributes, "/images/products/test.webp", true,
                List.of(new ProductChangedEvent.Variant(UUID.randomUUID(), "SKU", "Tek", new BigDecimal(price))),
                nextCreatedAt(), Instant.now()));
    }

    private Instant nextCreatedAt() {
        createdAt = createdAt.plusSeconds(60);
        return createdAt;
    }
}
