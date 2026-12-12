package com.selimcagan.diagon.search;

import com.selimcagan.diagon.common.api.ApiResponse;
import com.selimcagan.diagon.common.api.PageResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Herkese açık ürün araması (SecurityConfig GET /api/v1/search/** adresini açık bırakır).
 * Parametrelerdeki @NotBlank ve @Size kurallarını Spring MVC çağrıdan önce denetler.
 */
@RestController
@RequestMapping("/api/v1/search")
public class ProductSearchController {

    private final ProductSearchService searchService;

    public ProductSearchController(ProductSearchService searchService) {
        this.searchService = searchService;
    }

    /** Örnek: /api/v1/search/products?q=kulaklik&categoryId=...&page=0&size=20 */
    @GetMapping("/products")
    public ApiResponse<PageResponse<ProductSearchHit>> search(
            @RequestParam
            @NotBlank(message = "Arama metni boş olamaz")
            @Size(max = 100, message = "Arama metni en fazla 100 karakter olabilir")
            String q,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(searchService.search(q, categoryId, page, size));
    }
}
