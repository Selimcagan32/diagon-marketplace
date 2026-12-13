package com.selimcagan.diagon.recommendation;

import com.selimcagan.diagon.catalog.CatalogApi;
import com.selimcagan.diagon.catalog.ProductSummaryResponse;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * Ürün detayındaki "Bunu alanlar şunları da aldı" listesi. ml-service sadece ürün kimliklerini bilir;
 * ad, görsel ve fiyat katalogdan gelir. Satıştan kalkmış ürünler listeye girmez.
 */
@Service
public class RecommendationService {

    static final int MAX_RECOMMENDATIONS = 4;

    private final RecommendationClient client;
    private final CatalogApi catalogApi;

    public RecommendationService(RecommendationClient client, CatalogApi catalogApi) {
        this.client = client;
        this.catalogApi = catalogApi;
    }

    public List<ProductSummaryResponse> recommend(UUID productId) {
        List<UUID> productIds = client.recommend(productId, MAX_RECOMMENDATIONS);
        if (productIds.isEmpty()) {
            return List.of();
        }
        return catalogApi.findActiveSummaries(productIds);
    }
}
