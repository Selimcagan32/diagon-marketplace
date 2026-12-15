package com.selimcagan.diagon.order;

import com.selimcagan.diagon.catalog.ProductSummaryResponse;
import com.selimcagan.diagon.common.api.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Herkese açık çok satanlar listesi (SecurityConfig GET /api/v1/products/** adresini açık bırakır).
 * "best-sellers" sabit bir yol olduğu için /api/v1/products/{id} adresiyle karışmaz.
 */
@RestController
public class BestSellerController {

    private final BestSellerService bestSellerService;

    public BestSellerController(BestSellerService bestSellerService) {
        this.bestSellerService = bestSellerService;
    }

    @GetMapping("/api/v1/products/best-sellers")
    public ApiResponse<List<ProductSummaryResponse>> bestSellers() {
        return ApiResponse.ok(bestSellerService.bestSellers());
    }
}
