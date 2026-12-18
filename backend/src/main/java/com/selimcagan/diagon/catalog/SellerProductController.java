package com.selimcagan.diagon.catalog;

import com.selimcagan.diagon.common.api.ApiResponse;
import com.selimcagan.diagon.common.security.CurrentUser;
import com.selimcagan.diagon.stock.StockLevel;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Satıcının kendi ürünleri. "/api/v1/seller/**" altında olduğu için sadece SELLER erişir.
 */
@RestController
@RequestMapping("/api/v1/seller/products")
public class SellerProductController {

    private final ProductService productService;

    public SellerProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public ApiResponse<List<SellerProductRow>> list(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(productService.listOwn(sellerId(jwt)));
    }

    @GetMapping("/{id}")
    public ApiResponse<ProductResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return ApiResponse.ok(productService.getOwn(sellerId(jwt), id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ProductResponse> create(@AuthenticationPrincipal Jwt jwt,
                                               @Valid @RequestBody ProductCreateRequest request) {
        return ApiResponse.ok(productService.create(sellerId(jwt), request));
    }

    @PutMapping("/{id}")
    public ApiResponse<ProductResponse> update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                               @Valid @RequestBody ProductUpdateRequest request) {
        return ApiResponse.ok(productService.update(sellerId(jwt), id, request));
    }

    @PostMapping("/{id}/variants")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<VariantResponse> addVariant(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                                   @Valid @RequestBody VariantRequest request) {
        return ApiResponse.ok(productService.addVariant(sellerId(jwt), id, request));
    }

    @PutMapping("/{id}/variants/{variantId}")
    public ApiResponse<VariantResponse> updateVariant(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                                      @PathVariable UUID variantId,
                                                      @Valid @RequestBody VariantRequest request) {
        return ApiResponse.ok(productService.updateVariant(sellerId(jwt), id, variantId, request));
    }

    @GetMapping("/{id}/variants/{variantId}/stock")
    public ApiResponse<StockLevel> getStock(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                            @PathVariable UUID variantId) {
        return ApiResponse.ok(productService.getVariantStock(sellerId(jwt), id, variantId));
    }

    @PutMapping("/{id}/variants/{variantId}/stock")
    public ApiResponse<StockLevel> updateStock(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                               @PathVariable UUID variantId,
                                               @Valid @RequestBody StockUpdateRequest request) {
        return ApiResponse.ok(productService.updateVariantStock(sellerId(jwt), id, variantId, request.quantity()));
    }

    /** Satıcı kimliği her zaman token'dan alınır, istekten değil. */
    private UUID sellerId(Jwt jwt) {
        return CurrentUser.from(jwt).id();
    }
}
