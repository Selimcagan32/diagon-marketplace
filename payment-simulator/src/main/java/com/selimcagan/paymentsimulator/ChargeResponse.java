package com.selimcagan.paymentsimulator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ChargeResponse(
        UUID paymentId,
        String reference,
        PaymentStatus status,
        DeclineReason declineReason,
        BigDecimal amount,
        String currency,
        String cardLast4,
        Instant processedAt) {
}
