package com.selimcagan.diagon.order;

import com.selimcagan.diagon.common.api.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Yönetim panelinin genel bakışı; /api/v1/admin/** sadece ADMIN rolüne açık (SecurityConfig). */
@RestController
@RequestMapping("/api/v1/admin/overview")
public class AdminOverviewController {

    private final AdminOverviewService overviewService;

    public AdminOverviewController(AdminOverviewService overviewService) {
        this.overviewService = overviewService;
    }

    @GetMapping
    public ApiResponse<AdminOverviewResponse> overview() {
        return ApiResponse.ok(overviewService.overview());
    }
}
