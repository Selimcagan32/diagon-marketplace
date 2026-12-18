package com.selimcagan.diagon.seller;

import com.selimcagan.diagon.common.api.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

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

    /** Onaylı mağazalar, ada göre sıralı. Örnek: /api/v1/stores?official=true (ana sayfadaki resmî mağazalar) */
    @GetMapping
    public ApiResponse<List<StoreResponse>> list(@RequestParam(defaultValue = "false") boolean official) {
        return ApiResponse.ok(sellerService.listStores(official));
    }

    /** Örnek: /api/v1/stores/samsung-turkiye */
    @GetMapping("/{slug}")
    public ApiResponse<StoreResponse> get(@PathVariable String slug) {
        return ApiResponse.ok(sellerService.getStore(slug));
    }
}
