package com.selimcagan.diagon.payment;

/**
 * Sağlayıcının kesin cevabı: onay ya da ret.
 *
 * @param providerPaymentId sağlayıcının ödemeye verdiği kimlik
 * @param declineReason     ret nedeni; onayda null
 */
public record ChargeResult(boolean approved, String providerPaymentId, String declineReason) {

    public static ChargeResult approved(String providerPaymentId) {
        return new ChargeResult(true, providerPaymentId, null);
    }

    public static ChargeResult declined(String providerPaymentId, String declineReason) {
        return new ChargeResult(false, providerPaymentId, declineReason);
    }
}
