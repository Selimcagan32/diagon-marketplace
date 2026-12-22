package com.selimcagan.diagon.order;

import com.selimcagan.diagon.common.api.ApiResponse;
import com.selimcagan.diagon.common.api.PageResponse;
import com.selimcagan.diagon.common.ratelimit.RateLimit;
import com.selimcagan.diagon.common.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Giriş yapmış müşterinin kendi siparişleri.
 */
@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    /**
     * Kullanıcının sepetinden sipariş oluşturur; başarılı olursa sepet boşalır.
     * İstemci her sipariş denemesi için yeni bir Idempotency-Key üretir; aynı anahtarla tekrar gelen
     * istek yeni sipariş açmaz, ilk siparişi alır.
     */
    @RateLimit(name = "order-create", perMinute = 10)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<OrderResponse> create(@AuthenticationPrincipal Jwt jwt,
                                             @RequestHeader(IDEMPOTENCY_KEY_HEADER) @NotBlank @Size(max = 100)
                                             String idempotencyKey,
                                             @Valid @RequestBody OrderCreateRequest request) {
        return ApiResponse.ok(orderService.create(userId(jwt), idempotencyKey, request));
    }

    @GetMapping
    public ApiResponse<PageResponse<OrderSummaryResponse>> list(@AuthenticationPrincipal Jwt jwt,
                                                                @RequestParam(defaultValue = "0") int page,
                                                                @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(orderService.listMine(userId(jwt), page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<OrderResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return ApiResponse.ok(orderService.getMine(userId(jwt), id));
    }

    /** Ödenmemiş siparişi iptal eder, ayrılan stok satışa döner. */
    @PostMapping("/{id}/cancel")
    public ApiResponse<OrderResponse> cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return ApiResponse.ok(orderService.cancelMine(userId(jwt), id));
    }

    /** Kullanıcı kimliği her zaman token'dan alınır, istekten değil. */
    private UUID userId(Jwt jwt) {
        return CurrentUser.from(jwt).id();
    }
}
