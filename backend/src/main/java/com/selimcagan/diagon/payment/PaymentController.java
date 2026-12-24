package com.selimcagan.diagon.payment;

import com.selimcagan.diagon.common.api.ApiResponse;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Giriş yapmış müşterinin kendi siparişini ödemesi.
 */
@RestController
public class PaymentController {

    static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    /** Siparişin başarılı ödemesi: tutar, tarih ve kartın son 4 hanesi. */
    @GetMapping("/api/v1/orders/{orderId}/payment")
    public ApiResponse<PaymentResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orderId) {
        return ApiResponse.ok(paymentService.getSucceeded(CurrentUser.from(jwt).id(), orderId));
    }

    /**
     * Ödeme denemesinin durumu. Sonucu belirsiz (PENDING) ödemede istemci sonucu buradan sorar;
     * çekim yapmadığı için ödeme isteğinin sınırına sayılmaz.
     */
    @GetMapping("/api/v1/orders/{orderId}/payments/{paymentId}")
    public ApiResponse<PaymentResponse> getAttempt(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orderId,
                                                   @PathVariable UUID paymentId) {
        return ApiResponse.ok(paymentService.get(CurrentUser.from(jwt).id(), orderId, paymentId));
    }

    /**
     * Ödeme denemesi açar; kart reddedilse de deneme kaydedilir ve FAILED olarak döner.
     * İstemci her deneme için yeni bir Idempotency-Key üretir; aynı anahtarla tekrar gelen istek
     * yeni ödeme açmaz, ilk ödemeyi alır. İstek sınırı, çalıntı kart numaralarının denenmesini yavaşlatır.
     */
    @RateLimit(name = "payment", perMinute = 10)
    @PostMapping("/api/v1/orders/{orderId}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PaymentResponse> pay(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orderId,
                                            @RequestHeader(IDEMPOTENCY_KEY_HEADER) @NotBlank @Size(max = 100)
                                            String idempotencyKey,
                                            @Valid @RequestBody PaymentRequest request) {
        return ApiResponse.ok(paymentService.pay(CurrentUser.from(jwt).id(), orderId, idempotencyKey, request));
    }
}
