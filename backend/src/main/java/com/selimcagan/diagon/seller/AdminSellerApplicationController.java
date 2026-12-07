package com.selimcagan.diagon.seller;

import com.selimcagan.diagon.common.api.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Admin'in satıcı başvurularını listelediği ve değerlendirdiği adresler.
 * "/api/v1/admin/**" altında olduğu için SecurityConfig sadece ADMIN rolüne izin verir.
 */
@RestController
@RequestMapping("/api/v1/admin/seller-applications")
public class AdminSellerApplicationController {

    private final SellerService sellerService;

    public AdminSellerApplicationController(SellerService sellerService) {
        this.sellerService = sellerService;
    }

    /** Varsayılan olarak bekleyen başvurular, en eskisi önce. */
    @GetMapping
    public ApiResponse<List<SellerResponse>> list(
            @RequestParam(defaultValue = "PENDING") SellerStatus status) {
        return ApiResponse.ok(sellerService.listByStatus(status));
    }

    @GetMapping("/{id}")
    public ApiResponse<SellerResponse> get(@PathVariable UUID id) {
        return ApiResponse.ok(sellerService.get(id));
    }

    @PostMapping("/{id}/approve")
    public ApiResponse<SellerResponse> approve(@PathVariable UUID id) {
        return ApiResponse.ok(sellerService.approve(id));
    }

    @PostMapping("/{id}/reject")
    public ApiResponse<SellerResponse> reject(@PathVariable UUID id,
                                              @Valid @RequestBody SellerRejectRequest request) {
        return ApiResponse.ok(sellerService.reject(id, request));
    }
}
