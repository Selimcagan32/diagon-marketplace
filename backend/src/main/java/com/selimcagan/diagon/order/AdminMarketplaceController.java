package com.selimcagan.diagon.order;

import com.selimcagan.diagon.common.api.ApiResponse;
import com.selimcagan.diagon.common.api.PageResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Yönetim panelinin mağaza ve sipariş listeleri; "/api/v1/admin/**" sadece ADMIN'e açık. */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminMarketplaceController {

    private final AdminMarketplaceService marketplaceService;

    public AdminMarketplaceController(AdminMarketplaceService marketplaceService) {
        this.marketplaceService = marketplaceService;
    }

    @GetMapping("/stores")
    public ApiResponse<List<AdminStoreResponse>> stores() {
        return ApiResponse.ok(marketplaceService.stores());
    }

    /** Örnek: /api/v1/admin/orders?status=PAID&page=0&size=20; geçersiz durum 400 döner. */
    @GetMapping("/orders")
    public ApiResponse<PageResponse<AdminOrderResponse>> orders(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(marketplaceService.orders(status, page, size));
    }
}
