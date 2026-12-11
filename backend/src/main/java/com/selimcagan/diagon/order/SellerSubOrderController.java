package com.selimcagan.diagon.order;

import com.selimcagan.diagon.common.api.ApiResponse;
import com.selimcagan.diagon.common.api.PageResponse;
import com.selimcagan.diagon.common.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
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

    /** Ödenmiş alt siparişler, en yeniden eskiye; status ile tek duruma süzülür (ör. ?status=PAID). */
    @GetMapping
    public ApiResponse<PageResponse<SellerSubOrderResponse>> list(@AuthenticationPrincipal Jwt jwt,
                                                                  @RequestParam(required = false) OrderStatus status,
                                                                  @RequestParam(defaultValue = "0") int page,
                                                                  @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(orderService.listSellerSubOrders(CurrentUser.from(jwt).id(), status, page, size));
    }

    /** Örnek gövde: {"status": "SHIPPED"} */
    @PutMapping("/{id}/status")
    public ApiResponse<SubOrderResponse> updateStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                                      @Valid @RequestBody SubOrderStatusRequest request) {
        return ApiResponse.ok(orderService.advanceSubOrder(CurrentUser.from(jwt).id(), id, request.status()));
    }
}
