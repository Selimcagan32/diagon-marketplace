package com.selimcagan.paymentsimulator;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/charges")
@Validated
public class ChargeController {

    static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";
    static final String REPLAYED_HEADER = "Idempotent-Replayed";

    private final ChargeService chargeService;

    public ChargeController(ChargeService chargeService) {
        this.chargeService = chargeService;
    }

    @PostMapping
    public ResponseEntity<ChargeResponse> charge(
            @RequestHeader(IDEMPOTENCY_KEY_HEADER) @NotBlank @Size(max = 100) String idempotencyKey,
            @Valid @RequestBody ChargeRequest request) {
        ChargeService.ChargeResult result = chargeService.charge(idempotencyKey, request);
        return ResponseEntity.ok()
                .header(REPLAYED_HEADER, String.valueOf(result.replayed()))
                .body(result.response());
    }

    /**
     * Bu anahtarla gelen isteğin sonucu; cevabı alamayan istemci çekimin olup olmadığını buradan öğrenir.
     * İstek hâlâ işleniyorsa 202, bu anahtarla hiç istek gelmediyse 404 döner.
     */
    @GetMapping("/{idempotencyKey}")
    public ResponseEntity<ChargeResponse> find(@PathVariable String idempotencyKey) {
        ChargeService.ChargeLookup lookup = chargeService.find(idempotencyKey);
        return switch (lookup.state()) {
            case COMPLETED -> ResponseEntity.ok(lookup.response());
            case PROCESSING -> ResponseEntity.accepted().build();
            case NOT_FOUND -> ResponseEntity.notFound().build();
        };
    }

    @ExceptionHandler(IdempotencyConflictException.class)
    ProblemDetail handleConflict(IdempotencyConflictException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }
}
