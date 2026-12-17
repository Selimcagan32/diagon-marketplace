package com.selimcagan.diagon.order;

import com.selimcagan.diagon.common.api.ApiResponse;
import com.selimcagan.diagon.common.security.CurrentUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Satıcı panelinin açılış sayfası. "/api/v1/seller/**" altında olduğu için sadece SELLER erişir. */
@RestController
public class SellerOverviewController {

    private final SellerOverviewService overviewService;

    public SellerOverviewController(SellerOverviewService overviewService) {
        this.overviewService = overviewService;
    }

    @GetMapping("/api/v1/seller/overview")
    public ApiResponse<SellerOverviewResponse> overview(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(overviewService.overview(CurrentUser.from(jwt).id()));
    }
}
