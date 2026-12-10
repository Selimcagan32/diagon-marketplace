package com.selimcagan.diagon.payment;

import com.selimcagan.diagon.common.api.ApiResponse;
import com.selimcagan.diagon.common.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Giriş yapmış müşterinin kendi siparişini ödemesi.
 */
@RestController
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    /** Ödeme denemesi açar; kart reddedilse de deneme kaydedilir ve FAILED olarak döner. */
    @PostMapping("/api/v1/orders/{orderId}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PaymentResponse> pay(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orderId,
                                            @Valid @RequestBody PaymentRequest request) {
        return ApiResponse.ok(paymentService.pay(CurrentUser.from(jwt).id(), orderId, request));
    }
}
