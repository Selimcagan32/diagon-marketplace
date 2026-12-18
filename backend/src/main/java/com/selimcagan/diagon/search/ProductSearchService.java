package com.selimcagan.diagon.search;

import com.selimcagan.diagon.catalog.CatalogApi;
import com.selimcagan.diagon.common.api.PageResponse;
import com.selimcagan.diagon.common.exception.ServiceUnavailableException;
import com.selimcagan.diagon.seller.SellerApi;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.json.JsonData;
import org.opensearch.client.opensearch._types.FieldValue;
import org.opensearch.client.opensearch._types.OpenSearchException;
import org.opensearch.client.opensearch._types.SortOptions;
import org.opensearch.client.opensearch._types.SortOrder;
import org.opensearch.client.opensearch._types.aggregations.Aggregate;
import org.opensearch.client.opensearch._types.query_dsl.Operator;
import org.opensearch.client.opensearch._types.query_dsl.Query;
import org.opensearch.client.opensearch._types.query_dsl.TextQueryType;
import org.opensearch.client.opensearch.core.SearchResponse;
import org.opensearch.client.opensearch.core.search.Hit;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Ürün araması. Veritabanına değil OpenSearch'teki ürün indeksine sorulur.
 *
 * Sorgu ürün adında, markada ve açıklamada; hem Türkçe alanlarda hem Türkçe karaktersiz ("folded")
 * alanlarda aranır. Yazım hatası toleransı: her kelime, uzunluğuna göre 1–2 harf farkla eşleşir
 * (fuzziness AUTO; "termoss" → "Termos"). İlk harf doğru olmalıdır; bu, alakasız eşleşmeleri
 * ve sorgu maliyetini azaltır. Kelimelerin hepsi aynı alanda geçmelidir (operator and).
 *
 * Varsayılan sıralama alaka puanıdır; adda geçen kelime açıklamada geçenden daha önemlidir.
 * İstenirse fiyata göre sıralanır; marka ve fiyat aralığıyla süzülebilir.
 */
@Service
public class ProductSearchService {

    static final int MAX_PAGE_SIZE = 50;

    /** OpenSearch'ün varsayılan sınırı: from + size en fazla 10.000 olabilir. */
    private static final int MAX_RESULT_WINDOW = 10_000;

    /** Marka süzgecinde en fazla kaç marka gösterilir (en çok ürünü olanlar). */
    private static final int MAX_BRANDS = 30;
    private static final String BRANDS = "brands";

    private static final int MAX_SUGGESTIONS = 10;
    private static final List<String> SUGGEST_FIELDS = List.of(
            "name^3", "name.folded^3", "brand^2", "brand.folded^2", "author", "author.folded");

    /** Kısa alanlar: yazım hatası toleransı bunlarda uygulanır ("termoss" → termos). */
    private static final List<String> SHORT_FIELDS = List.of(
            "name^3", "name.folded^3",
            "brand^2", "brand.folded^2",
            "author^2", "author.folded^2",
            "categories^2", "categories.folded^2");

    /**
     * Açıklama dahil bütün alanlar, tam kelimeyle. Uzun açıklamada yazım hatası toleransı gürültü üretir:
     * "termos" araması açıklamadaki "ters" ve "teras" kelimeleriyle hortum ve boxer getiriyordu.
     */
    private static final List<String> ALL_FIELDS = List.of(
            "name^3", "name.folded^3",
            "brand^2", "brand.folded^2",
            "author^2", "author.folded^2",
            "categories^2", "categories.folded^2",
            "description", "description.folded");

    private final OpenSearchClient client;
    private final ProductIndex productIndex;
    private final CatalogApi catalogApi;
    private final SellerApi sellerApi;

    public ProductSearchService(OpenSearchClient client, ProductIndex productIndex, CatalogApi catalogApi,
                                SellerApi sellerApi) {
        this.client = client;
        this.productIndex = productIndex;
        this.catalogApi = catalogApi;
        this.sellerApi = sellerApi;
    }

    /**
     * Aranan metin ve kategori sorguyu oluşturur; marka listesi bu sorgunun sonuçlarından hesaplanır.
     * Marka ve fiyat süzgeçleri "post_filter" olarak uygulanır: sadece dönen ürünleri daraltır,
     * marka listesini değiştirmez.
     */
    public ProductSearchResponse search(String text, SearchFilters filters, SearchSort sort, int page, int size) {
        int pageSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
        int pageNumber = Math.max(page, 0);
        long from = (long) pageNumber * pageSize;
        // Pencerenin dışındaki sayfa boş döner; toplam sayı yine gelir.
        boolean outOfWindow = from + pageSize > MAX_RESULT_WINDOW;

        Query query = buildQuery(text.strip(), filters.categoryId());
        SearchResponse<ProductDocument> response;
        try {
            response = client.search(s -> {
                s.index(productIndex.name())
                        .query(query)
                        .from(outOfWindow ? 0 : (int) from)
                        .size(outOfWindow ? 0 : pageSize)
                        .trackTotalHits(t -> t.enabled(true))
                        .sort(sortOptions(sort))
                        .aggregations(BRANDS, a -> a.terms(t -> t.field("brand.keyword").size(MAX_BRANDS)));
                postFilter(filters).ifPresent(s::postFilter);
                return s;
            }, ProductDocument.class);
        } catch (IOException | OpenSearchException e) {
            throw new ServiceUnavailableException("SEARCH_UNAVAILABLE",
                    "Arama şu an yapılamıyor, biraz sonra tekrar deneyin", e);
        }

        List<ProductDocument> documents = response.hits().hits().stream()
                .map(Hit::source)
                .filter(Objects::nonNull)
                .toList();
        // Mağaza adları indekste tutulmaz (adı değişince bütün ürünler yeniden indekslenmesin);
        // sayfadaki satıcıların adları tek sorguyla okunur.
        Map<UUID, String> storeNames = documents.isEmpty() ? Map.of()
                : sellerApi.findStoreNames(documents.stream().map(ProductDocument::sellerId).collect(Collectors.toSet()));
        List<ProductSearchHit> content = documents.stream()
                .map(document -> ProductSearchHit.from(document, storeNames.get(document.sellerId())))
                .toList();
        long total = response.hits().total() == null ? content.size() : response.hits().total().value();
        int totalPages = (int) ((total + pageSize - 1) / pageSize);
        return new ProductSearchResponse(new PageResponse<>(content, pageNumber, pageSize, total, totalPages),
                brands(response));
    }

    /**
     * Arama kutusu önerileri: yazılırken çağrılır, son kelime yarım olabilir ("kaza" → kazak).
     * Son kelime ön ek olarak, diğerleri tam kelime olarak aranır (bool_prefix); yalnız ad, marka, yazar.
     * Kart için mağaza adı gerekmez, okunmaz.
     */
    public List<ProductSearchHit> suggest(String text, int size) {
        int limit = Math.clamp(size, 1, MAX_SUGGESTIONS);
        Query query = Query.of(q -> q.multiMatch(m -> m
                .query(text.strip())
                .fields(SUGGEST_FIELDS)
                .type(TextQueryType.BoolPrefix)
                .operator(Operator.And)));
        try {
            return client.search(s -> s.index(productIndex.name()).query(query).size(limit), ProductDocument.class)
                    .hits().hits().stream()
                    .map(Hit::source)
                    .filter(Objects::nonNull)
                    .map(document -> ProductSearchHit.from(document, null))
                    .toList();
        } catch (IOException | OpenSearchException e) {
            throw new ServiceUnavailableException("SEARCH_UNAVAILABLE",
                    "Arama şu an yapılamıyor, biraz sonra tekrar deneyin", e);
        }
    }

    private Query buildQuery(String text, UUID categoryId) {
        // Ürün, iki koşuldan birine uyarsa bulunur: kısa alanlarda yazım hatasıyla ya da açıklama dahil tam kelimeyle.
        // Her iki koşulda da bütün kelimeler eşleşmeli (AND).
        Query fuzzy = Query.of(q -> q.multiMatch(m -> m
                .query(text)
                .fields(SHORT_FIELDS)
                .type(TextQueryType.BestFields)
                .operator(Operator.And)
                .fuzziness("AUTO")
                .prefixLength(1)));
        Query exact = Query.of(q -> q.multiMatch(m -> m
                .query(text)
                .fields(ALL_FIELDS)
                .type(TextQueryType.BestFields)
                .operator(Operator.And)));
        Query match = Query.of(q -> q.bool(b -> b.should(fuzzy, exact).minimumShouldMatch("1")));
        if (categoryId == null) {
            return match;
        }
        // Kategori puanı etkilemez, sadece süzer (filter); alt kategoriler ve ürünün ek kategorileri de dahildir.
        List<FieldValue> categoryIds = new ArrayList<>();
        for (UUID id : catalogApi.findCategoryWithDescendants(categoryId)) {
            categoryIds.add(FieldValue.of(id.toString()));
        }
        return Query.of(q -> q.bool(b -> b
                .must(match)
                .filter(f -> f.bool(c -> c
                        .should(s -> s.terms(t -> t.field("categoryId").terms(v -> v.value(categoryIds))))
                        .should(s -> s.terms(t -> t.field("extraCategoryIds").terms(v -> v.value(categoryIds))))
                        .minimumShouldMatch("1")))));
    }

    /** Marka ve fiyat süzgeçleri; ikisi de yoksa boş. */
    private static Optional<Query> postFilter(SearchFilters filters) {
        List<Query> conditions = new ArrayList<>();
        if (!filters.brands().isEmpty()) {
            List<FieldValue> brands = filters.brands().stream().map(FieldValue::of).toList();
            conditions.add(Query.of(q -> q.terms(t -> t.field("brand.keyword").terms(v -> v.value(brands)))));
        }
        if (filters.minPrice() != null || filters.maxPrice() != null) {
            conditions.add(Query.of(q -> q.range(r -> {
                r.field("minPrice");
                if (filters.minPrice() != null) {
                    r.gte(JsonData.of(filters.minPrice()));
                }
                if (filters.maxPrice() != null) {
                    r.lte(JsonData.of(filters.maxPrice()));
                }
                return r;
            })));
        }
        if (conditions.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(Query.of(q -> q.bool(b -> b.filter(conditions))));
    }

    private static List<SortOptions> sortOptions(SearchSort sort) {
        SortOptions byScore = SortOptions.of(o -> o.score(sc -> sc.order(SortOrder.Desc)));
        SortOptions byId = SortOptions.of(o -> o.field(f -> f.field("productId").order(SortOrder.Asc)));
        return switch (sort) {
            case RELEVANCE -> List.of(byScore, byId);
            case PRICE_ASC -> List.of(byPrice(SortOrder.Asc), byScore, byId);
            case PRICE_DESC -> List.of(byPrice(SortOrder.Desc), byScore, byId);
            case NEWEST -> List.of(byField("createdAt", SortOrder.Desc), byId);
            case NAME -> List.of(byField("nameSort", SortOrder.Asc), byId);
        };
    }

    private static SortOptions byPrice(SortOrder order) {
        return byField("minPrice", order);
    }

    /** Alanı olmayan belgeler (ör. eski olaydan yazılmış) sıralamada sona düşer. */
    private static SortOptions byField(String field, SortOrder order) {
        return SortOptions.of(o -> o.field(f -> f.field(field).order(order).missing(FieldValue.of("_last"))));
    }

    private static List<ProductSearchResponse.BrandCount> brands(SearchResponse<ProductDocument> response) {
        Aggregate aggregate = response.aggregations().get(BRANDS);
        if (aggregate == null || !aggregate.isSterms()) {
            return List.of();
        }
        return aggregate.sterms().buckets().array().stream()
                .map(b -> new ProductSearchResponse.BrandCount(b.key(), b.docCount()))
                .toList();
    }
}
