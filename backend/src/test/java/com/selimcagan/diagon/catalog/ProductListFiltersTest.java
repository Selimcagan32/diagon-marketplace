package com.selimcagan.diagon.catalog;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Herkese açık ürün listesinin marka, fiyat ve satıcı süzgeçleri ile marka listesi.
 * Seed ürünleri kullanılır; beklenen sonuç aynı ürünlerden Java'da hesaplanıp sorguyla karşılaştırılır.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ProductListFiltersTest {

    private static final int ALL = 50;

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private MockMvcTester mvc;

    @Test
    void brandFilterKeepsOnlySelectedBrandsInCategory() {
        UUID erkek = categoryId("erkek");
        List<String> brands = List.of("Mavi", "Penti");

        List<ProductSummaryResponse> result = list(new ProductFilters(erkek, brands, null, null, null));

        Set<UUID> expected = activeIn(erkek, p -> brand(p) != null && brands.contains(brand(p)));
        assertThat(expected).isNotEmpty();
        assertThat(ids(result)).isEqualTo(expected);
    }

    @Test
    void priceFilterUsesCheapestVariant() {
        UUID erkek = categoryId("erkek");
        BigDecimal min = new BigDecimal("800");
        BigDecimal max = new BigDecimal("1300");

        List<ProductSummaryResponse> result = list(new ProductFilters(erkek, List.of(), min, max, null));

        Set<UUID> expected = activeIn(erkek, p -> {
            BigDecimal cheapest = cheapest(p);
            return cheapest.compareTo(min) >= 0 && cheapest.compareTo(max) <= 0;
        });
        assertThat(expected).isNotEmpty();
        assertThat(ids(result)).isEqualTo(expected);
        assertThat(result).allSatisfy(p -> assertThat(p.minPrice()).isBetween(min, max));
    }

    @Test
    void filtersCombineAndTotalMatchesContent() {
        UUID erkek = categoryId("erkek");
        BigDecimal max = new BigDecimal("1000");

        var page = productService.listActive(new ProductFilters(erkek, List.of("Mavi"), null, max, null),
                ProductSort.PRICE_ASC, 0, ALL);

        Set<UUID> expected = activeIn(erkek, p -> "Mavi".equals(brand(p)) && cheapest(p).compareTo(max) <= 0);
        assertThat(ids(page.content())).isEqualTo(expected);
        assertThat(page.totalElements()).isEqualTo(expected.size());
        assertThat(page.content()).isSortedAccordingTo(Comparator.comparing(ProductSummaryResponse::minPrice));
    }

    @Test
    void sellerFilterListsOnlyThatStoresProducts() {
        UUID mavi = productRepository.findAllByActiveTrue().stream()
                .filter(p -> "Mavi".equals(brand(p)))
                .findFirst()
                .orElseThrow()
                .getSellerId();

        List<ProductSummaryResponse> result = list(new ProductFilters(null, List.of(), null, null, mavi));

        Set<UUID> expected = productRepository.findAllByActiveTrue().stream()
                .filter(p -> p.getSellerId().equals(mavi))
                .map(Product::getId)
                .collect(Collectors.toSet());
        assertThat(expected).isNotEmpty();
        assertThat(ids(result)).isEqualTo(expected);
        // Kart marka ve mağaza adını da taşır.
        assertThat(result).allSatisfy(card -> {
            assertThat(card.storeName()).isEqualTo("Mavi");
            assertThat(card.sellerId()).isEqualTo(mavi);
        });
        assertThat(result).extracting(ProductSummaryResponse::brand).contains("Mavi");
    }

    @Test
    void brandsAreCountedPerCategoryMostFirst() {
        UUID erkek = categoryId("erkek");

        List<BrandCountResponse> brands = productService.listBrands(erkek);

        Map<String, Long> expected = activeProducts(erkek).stream()
                .map(ProductListFiltersTest::brand)
                .filter(Objects::nonNull)
                .collect(Collectors.groupingBy(b -> b, Collectors.counting()));
        assertThat(brands).extracting(BrandCountResponse::name).containsExactlyInAnyOrderElementsOf(expected.keySet());
        assertThat(brands).allSatisfy(b -> assertThat(b.count()).isEqualTo(expected.get(b.name())));
        assertThat(brands).isSortedAccordingTo(Comparator.comparingLong(BrandCountResponse::count).reversed());
    }

    @Test
    void booksAreFilteredByAuthorAndPublisher() {
        UUID kitap = categoryId("kitap");

        List<BrandCountResponse> publishers = productService.listFacet(FacetAttribute.YAYINEVI, kitap);
        Map<String, Long> expected = activeProducts(kitap).stream()
                .map(p -> (String) p.getAttributes().get("yayinevi"))
                .filter(Objects::nonNull)
                .collect(Collectors.groupingBy(b -> b, Collectors.counting()));
        assertThat(publishers).extracting(BrandCountResponse::name).containsExactlyInAnyOrderElementsOf(expected.keySet());
        assertThat(publishers).allSatisfy(b -> assertThat(b.count()).isEqualTo(expected.get(b.name())));
        assertThat(publishers).isSortedAccordingTo(Comparator.comparingLong(BrandCountResponse::count).reversed());

        String publisher = publishers.getFirst().name();
        List<ProductSummaryResponse> byPublisher = list(new ProductFilters(kitap, List.of(), List.of(),
                List.of(publisher), null, null, null));
        assertThat(byPublisher).hasSize((int) publishers.getFirst().count());

        String author = productService.listFacet(FacetAttribute.YAZAR, kitap).getFirst().name();
        List<ProductSummaryResponse> byAuthor = list(new ProductFilters(kitap, List.of(), List.of(author),
                List.of(), null, null, null));
        assertThat(byAuthor).isNotEmpty().allSatisfy(card -> assertThat(card.author()).isEqualTo(author));
    }

    @Test
    void productIsListedInItsExtraCategoryToo() {
        UUID kadinAyakkabi = categoryId("kadin-ayakkabi");
        Product unisex = productRepository.findAllByActiveTrue().stream()
                .filter(p -> p.getExtraCategoryIds().contains(kadinAyakkabi))
                .findFirst()
                .orElseThrow();

        assertThat(ids(list(ProductFilters.category(kadinAyakkabi)))).contains(unisex.getId());
        assertThat(ids(list(ProductFilters.category(categoryId("kadin"))))).contains(unisex.getId());
        assertThat(ids(list(ProductFilters.category(unisex.getCategoryId())))).contains(unisex.getId());
        assertThat(productService.listBrands(kadinAyakkabi)).extracting(BrandCountResponse::name).contains(brand(unisex));
    }

    @Test
    void endpointsArePublicAndValidatePrice() {
        assertThat(mvc.get().uri("/api/v1/products/brands").param("categoryId", categoryId("erkek").toString()))
                .hasStatusOk();
        assertThat(mvc.get().uri("/api/v1/products").param("brand", "Mavi").param("maxPrice", "1000"))
                .hasStatusOk();
        assertThat(mvc.get().uri("/api/v1/products").param("minPrice", "-1"))
                .hasStatus4xxClientError();
    }

    @Test
    void bookCardsCarryAuthor() {
        List<ProductSummaryResponse> books = list(ProductFilters.category(categoryId("kitap")));

        assertThat(books).isNotEmpty().allSatisfy(card -> assertThat(card.author()).isNotBlank());
    }

    private List<ProductSummaryResponse> list(ProductFilters filters) {
        return productService.listActive(filters, ProductSort.NEWEST, 0, ALL).content();
    }

    private UUID categoryId(String slug) {
        return categoryRepository.findAll().stream()
                .filter(c -> c.getSlug().equals(slug))
                .findFirst()
                .orElseThrow()
                .getId();
    }

    private List<Product> activeProducts(UUID categoryId) {
        Set<UUID> categories = categoryId == null ? null : categoryService.withDescendants(categoryId);
        return productRepository.findAllByActiveTrue().stream()
                .filter(p -> categories == null || categories.contains(p.getCategoryId())
                        || p.getExtraCategoryIds().stream().anyMatch(categories::contains))
                .toList();
    }

    private Set<UUID> activeIn(UUID categoryId, Predicate<Product> condition) {
        return activeProducts(categoryId).stream().filter(condition).map(Product::getId).collect(Collectors.toSet());
    }

    private static Set<UUID> ids(List<ProductSummaryResponse> products) {
        return products.stream().map(ProductSummaryResponse::id).collect(Collectors.toSet());
    }

    private static String brand(Product product) {
        Object brand = product.getAttributes().get("marka");
        return brand == null ? null : brand.toString();
    }

    private static BigDecimal cheapest(Product product) {
        return product.getVariants().stream().map(ProductVariant::getPrice).min(Comparator.naturalOrder()).orElseThrow();
    }
}
