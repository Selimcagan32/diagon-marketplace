package com.selimcagan.diagon.seller;

import com.selimcagan.diagon.common.api.ApiResponse;
import com.selimcagan.diagon.common.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Satıcının kendi mağaza ayarları. "/api/v1/seller/**" altında olduğu için sadece SELLER erişir. */
@RestController
@RequestMapping("/api/v1/seller/store")
public class SellerStoreController {

    private final SellerService sellerService;

    public SellerStoreController(SellerService sellerService) {
        this.sellerService = sellerService;
    }

    @GetMapping
    public ApiResponse<StoreResponse> get(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(sellerService.getOwnStore(CurrentUser.from(jwt).id()));
    }

    /** Örnek gövde: {"description": "...", "city": "İzmir", "logoUrl": "/images/stores/ornek.webp"} */
    @PutMapping
    public ApiResponse<StoreResponse> update(@AuthenticationPrincipal Jwt jwt,
                                             @Valid @RequestBody StoreSettingsRequest request) {
        return ApiResponse.ok(sellerService.updateOwnStore(CurrentUser.from(jwt).id(), request));
    }
}
