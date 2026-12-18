package com.selimcagan.diagon.search;

import com.selimcagan.diagon.common.api.ApiResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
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

    /** Arama kutusu önerileri; son kelime yarım olabilir. Örnek: /api/v1/search/suggestions?q=kaza */
    @GetMapping("/suggestions")
    public ApiResponse<List<ProductSearchHit>> suggest(
            @RequestParam
            @NotBlank(message = "Arama metni boş olamaz")
            @Size(max = 100, message = "Arama metni en fazla 100 karakter olabilir")
            String q,
            @RequestParam(defaultValue = "5") int size) {
        return ApiResponse.ok(searchService.suggest(q, size));
    }

    /** Örnek: /api/v1/search/products?q=tisort&categoryId=...&brand=Mavi&minPrice=100&maxPrice=500&sort=PRICE_ASC */
    @GetMapping("/products")
    public ApiResponse<ProductSearchResponse> search(
            @RequestParam
            @NotBlank(message = "Arama metni boş olamaz")
            @Size(max = 100, message = "Arama metni en fazla 100 karakter olabilir")
            String q,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(name = "brand", required = false) List<String> brands,
            @RequestParam(required = false) @PositiveOrZero(message = "Fiyat negatif olamaz") BigDecimal minPrice,
            @RequestParam(required = false) @PositiveOrZero(message = "Fiyat negatif olamaz") BigDecimal maxPrice,
            @RequestParam(defaultValue = "RELEVANCE") SearchSort sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        SearchFilters filters = new SearchFilters(categoryId, brands, minPrice, maxPrice);
        return ApiResponse.ok(searchService.search(q, filters, sort, page, size));
    }
}
