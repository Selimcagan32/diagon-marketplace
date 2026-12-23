package com.selimcagan.diagon.payment;

/**
 * Ödeme denemesinin durumu. PENDING'den sadece SUCCEEDED ya da FAILED'a geçilir; sonrası değişmez.
 */
public enum PaymentStatus {
    /** Sağlayıcının cevabı bekleniyor ya da sonuç belirsiz; para çekilmiş olabilir. */
    PENDING,
    /** Sağlayıcı ödemeyi onayladı. */
    SUCCEEDED,
    /** Kart reddedildi ya da ödeme sağlayıcıya hiç ulaşmadı; para çekilmedi. */
    FAILED
}
