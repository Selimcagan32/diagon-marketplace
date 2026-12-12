package com.selimcagan.diagon.search;

import com.selimcagan.diagon.catalog.CatalogApi;
import com.selimcagan.diagon.common.api.PageResponse;
import com.selimcagan.diagon.common.exception.ServiceUnavailableException;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.FieldValue;
import org.opensearch.client.opensearch._types.OpenSearchException;
import org.opensearch.client.opensearch._types.query_dsl.Operator;
import org.opensearch.client.opensearch._types.query_dsl.Query;
import org.opensearch.client.opensearch._types.query_dsl.TextQueryType;
import org.opensearch.client.opensearch.core.SearchResponse;
import org.opensearch.client.opensearch.core.search.Hit;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Ürün araması. Veritabanına değil OpenSearch'teki ürün indeksine sorulur.
 *
 * Sorgu ürün adında, markada ve açıklamada; hem Türkçe alanlarda hem Türkçe karaktersiz ("folded")
 * alanlarda aranır. Yazım hatası toleransı: her kelime, uzunluğuna göre 1–2 harf farkla eşleşir
 * (fuzziness AUTO; "termoss" → "Termos"). İlk harf doğru olmalıdır; bu, alakasız eşleşmeleri
 * ve sorgu maliyetini azaltır. Kelimelerin hepsi aynı alanda geçmelidir (operator and).
 *
 * Sonuçlar alaka puanına göre sıralanır; adda geçen kelime açıklamada geçenden daha önemlidir.
 */
@Service
public class ProductSearchService {

    static final int MAX_PAGE_SIZE = 50;

    /** OpenSearch'ün varsayılan sınırı: from + size en fazla 10.000 olabilir. */
    private static final int MAX_RESULT_WINDOW = 10_000;

    private static final List<String> FIELDS = List.of(
            "name^3", "name.folded^3",
            "brand^2", "brand.folded^2",
            "description", "description.folded");

    private final OpenSearchClient client;
    private final ProductIndex productIndex;
    private final CatalogApi catalogApi;

    public ProductSearchService(OpenSearchClient client, ProductIndex productIndex, CatalogApi catalogApi) {
        this.client = client;
        this.productIndex = productIndex;
        this.catalogApi = catalogApi;
    }

    /**
     * @param text       aranan metin
     * @param categoryId verilirse sadece bu kategori ve alt kategorilerindeki ürünler
     */
    public PageResponse<ProductSearchHit> search(String text, UUID categoryId, int page, int size) {
        int pageSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
        int pageNumber = Math.max(page, 0);
        long from = (long) pageNumber * pageSize;
        // Pencerenin dışındaki sayfa boş döner; toplam sayı yine gelir.
        boolean outOfWindow = from + pageSize > MAX_RESULT_WINDOW;

        Query query = buildQuery(text.strip(), categoryId);
        SearchResponse<ProductDocument> response;
        try {
            response = client.search(s -> s.index(productIndex.name())
                    .query(query)
                    .from(outOfWindow ? 0 : (int) from)
                    .size(outOfWindow ? 0 : pageSize)
                    .trackTotalHits(t -> t.enabled(true)), ProductDocument.class);
        } catch (IOException | OpenSearchException e) {
            throw new ServiceUnavailableException("SEARCH_UNAVAILABLE",
                    "Arama şu an yapılamıyor, biraz sonra tekrar deneyin", e);
        }

        List<ProductSearchHit> content = response.hits().hits().stream()
                .map(Hit::source)
                .filter(Objects::nonNull)
                .map(ProductSearchHit::from)
                .toList();
        long total = response.hits().total() == null ? content.size() : response.hits().total().value();
        int totalPages = (int) ((total + pageSize - 1) / pageSize);
        return new PageResponse<>(content, pageNumber, pageSize, total, totalPages);
    }

    private Query buildQuery(String text, UUID categoryId) {
        Query match = Query.of(q -> q.multiMatch(m -> m
                .query(text)
                .fields(FIELDS)
                .type(TextQueryType.BestFields)
                .operator(Operator.And)
                .fuzziness("AUTO")
                .prefixLength(1)));
        if (categoryId == null) {
            return match;
        }
        // Kategori puanı etkilemez, sadece süzer (filter); alt kategoriler de dahildir.
        List<FieldValue> categoryIds = new ArrayList<>();
        for (UUID id : catalogApi.findCategoryWithDescendants(categoryId)) {
            categoryIds.add(FieldValue.of(id.toString()));
        }
        return Query.of(q -> q.bool(b -> b
                .must(match)
                .filter(f -> f.terms(t -> t.field("categoryId").terms(v -> v.value(categoryIds))))));
    }
}
