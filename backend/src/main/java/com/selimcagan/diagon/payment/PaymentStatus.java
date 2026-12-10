package com.selimcagan.diagon.payment;

/**
 * Ödeme denemesinin durumu. PENDING'den sadece SUCCEEDED ya da FAILED'a geçilir; sonrası değişmez.
 */
public enum PaymentStatus {
    /** Kayıt açıldı, sağlayıcının cevabı bekleniyor. */
    PENDING,
    /** Sağlayıcı ödemeyi onayladı. */
    SUCCEEDED,
    /** Kart reddedildi ya da sağlayıcıya ulaşılamadı. */
    FAILED
}
