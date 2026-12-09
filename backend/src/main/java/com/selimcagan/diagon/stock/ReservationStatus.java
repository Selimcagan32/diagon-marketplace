package com.selimcagan.diagon.stock;

/**
 * Rezervasyonun durumu.
 * ACTIVE: adet ayrıldı, ödeme bekleniyor. COMMITTED: ödeme geldi, adet stoktan düştü.
 * RELEASED: sipariş iptal edildi ya da süre doldu, adet satışa geri döndü.
 */
public enum ReservationStatus {
    ACTIVE,
    COMMITTED,
    RELEASED
}
