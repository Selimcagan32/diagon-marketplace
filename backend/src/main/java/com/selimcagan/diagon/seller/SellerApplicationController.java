package com.selimcagan.diagon.seller;

import com.selimcagan.diagon.common.api.ApiResponse;
import com.selimcagan.diagon.common.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Giriş yapmış kullanıcının satıcı başvurusu: başvurur ve durumunu görür.
 */
@RestController
@RequestMapping("/api/v1/seller-applications")
public class SellerApplicationController {

    private final SellerService sellerService;

    public SellerApplicationController(SellerService sellerService) {
        this.sellerService = sellerService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<SellerResponse> apply(@AuthenticationPrincipal Jwt jwt,
                                             @Valid @RequestBody SellerApplicationRequest request) {
        return ApiResponse.ok(sellerService.apply(CurrentUser.from(jwt).id(), request));
    }

    @GetMapping("/me")
    public ApiResponse<SellerResponse> myApplication(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(sellerService.getOwnApplication(CurrentUser.from(jwt).id()));
    }
}
