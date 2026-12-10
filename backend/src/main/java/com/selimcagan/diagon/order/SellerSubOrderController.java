package com.selimcagan.diagon.order;

import com.selimcagan.diagon.common.api.ApiResponse;
import com.selimcagan.diagon.common.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Satıcının kendi alt siparişleri. "/api/v1/seller/**" altında olduğu için sadece SELLER erişir.
 */
@RestController
@RequestMapping("/api/v1/seller/sub-orders")
public class SellerSubOrderController {

    private final OrderService orderService;

    public SellerSubOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    /** Örnek gövde: {"status": "SHIPPED"} */
    @PutMapping("/{id}/status")
    public ApiResponse<SubOrderResponse> updateStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                                      @Valid @RequestBody SubOrderStatusRequest request) {
        return ApiResponse.ok(orderService.advanceSubOrder(CurrentUser.from(jwt).id(), id, request.status()));
    }
}
