package com.selimcagan.diagon.seller;

import com.selimcagan.diagon.common.api.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Herkese açık mağaza sayfası. Giriş gerekmez.
 */
@RestController
@RequestMapping("/api/v1/stores")
public class StoreController {

    private final SellerService sellerService;

    public StoreController(SellerService sellerService) {
        this.sellerService = sellerService;
    }

    /** Örnek: /api/v1/stores/samsung-turkiye */
    @GetMapping("/{slug}")
    public ApiResponse<StoreResponse> get(@PathVariable String slug) {
        return ApiResponse.ok(sellerService.getStore(slug));
    }
}
