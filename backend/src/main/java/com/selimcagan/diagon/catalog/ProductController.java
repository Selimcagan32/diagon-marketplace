package com.selimcagan.diagon.catalog;

import com.selimcagan.diagon.common.api.ApiResponse;
import com.selimcagan.diagon.common.api.PageResponse;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Herkese açık ürün listesi ve detayı (SecurityConfig GET /api/v1/products/** adresini açık bırakır).
 */
@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    /**
     * Örnek: /api/v1/products?categoryId=...&brand=Mavi&brand=Koton&author=...&publisher=...&minPrice=100&maxPrice=500&sort=PRICE_ASC&page=0&size=20
     * Mağaza sayfası: /api/v1/products?sellerId=...
     */
    @GetMapping
    public ApiResponse<PageResponse<ProductSummaryResponse>> list(
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(name = "brand", required = false) List<String> brands,
            @RequestParam(name = "author", required = false) List<String> authors,
            @RequestParam(name = "publisher", required = false) List<String> publishers,
            @RequestParam(required = false) @PositiveOrZero(message = "Fiyat negatif olamaz") BigDecimal minPrice,
            @RequestParam(required = false) @PositiveOrZero(message = "Fiyat negatif olamaz") BigDecimal maxPrice,
            @RequestParam(required = false) UUID sellerId,
            @RequestParam(defaultValue = "NEWEST") ProductSort sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        ProductFilters filters = new ProductFilters(categoryId, brands, authors, publishers, minPrice, maxPrice, sellerId);
        return ApiResponse.ok(productService.listActive(filters, sort, page, size));
    }

    /** Marka süzgecinin seçenekleri. Örnek: /api/v1/products/brands?categoryId=... */
    @GetMapping("/brands")
    public ApiResponse<List<BrandCountResponse>> brands(@RequestParam(required = false) UUID categoryId) {
        return ApiResponse.ok(productService.listBrands(categoryId));
    }

    /** Marka, yazar ya da yayınevi süzgecinin seçenekleri. Örnek: /api/v1/products/facets?attribute=YAZAR&categoryId=... */
    @GetMapping("/facets")
    public ApiResponse<List<BrandCountResponse>> facets(@RequestParam FacetAttribute attribute,
                                                        @RequestParam(required = false) UUID categoryId) {
        return ApiResponse.ok(productService.listFacet(attribute, categoryId));
    }

    /** Varyantların stok durumu: stokta, az (kalan adetle) ya da tükendi. */
    @GetMapping("/{id}/availability")
    public ApiResponse<List<VariantAvailability>> availability(@PathVariable UUID id) {
        return ApiResponse.ok(productService.getAvailability(id));
    }

    @GetMapping("/{id}")
    public ApiResponse<ProductResponse> get(@PathVariable UUID id) {
        return ApiResponse.ok(productService.getActive(id));
    }
}
