package com.selimcagan.diagon.recommendation;

import com.selimcagan.diagon.catalog.ProductSummaryResponse;
import com.selimcagan.diagon.common.api.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Herkese açık öneri adresi (SecurityConfig GET /api/v1/products/** adresini açık bırakır).
 * Öneri yoksa ya da ml-service'e ulaşılamıyorsa boş liste döner, hiçbir zaman hata dönmez.
 */
@RestController
public class RecommendationController {

    private final RecommendationService recommendationService;

    public RecommendationController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @GetMapping("/api/v1/products/{id}/recommendations")
    public ApiResponse<List<ProductSummaryResponse>> recommendations(@PathVariable UUID id) {
        return ApiResponse.ok(recommendationService.recommend(id));
    }
}
