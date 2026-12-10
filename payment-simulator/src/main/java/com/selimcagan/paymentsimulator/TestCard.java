package com.selimcagan.paymentsimulator;

import java.util.Arrays;

/**
 * Simülatörün tanıdığı test kartları. Sonuç kart numarasına göre belirlenir.
 */
public enum TestCard {

    APPROVED("4242424242424242", PaymentStatus.APPROVED, null, false),
    DECLINED("4000000000000002", PaymentStatus.DECLINED, DeclineReason.CARD_DECLINED, false),
    SLOW("4000000000000101", PaymentStatus.APPROVED, null, true);

    private final String number;
    private final PaymentStatus status;
    private final DeclineReason declineReason;
    private final boolean slow;

    TestCard(String number, PaymentStatus status, DeclineReason declineReason, boolean slow) {
        this.number = number;
        this.status = status;
        this.declineReason = declineReason;
        this.slow = slow;
    }

    public static TestCard find(String number) {
        return Arrays.stream(values())
                .filter(card -> card.number.equals(number))
                .findFirst()
                .orElse(null);
    }

    public PaymentStatus status() {
        return status;
    }

    public DeclineReason declineReason() {
        return declineReason;
    }

    public boolean slow() {
        return slow;
    }
}
