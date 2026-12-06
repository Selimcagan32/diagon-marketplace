package com.selimcagan.diagon.seller;

/**
 * Satıcı kaydının durumu.
 * PENDING: başvuru admin onayı bekliyor.
 * APPROVED: onaylandı, kullanıcı artık satıcı.
 * REJECTED: reddedildi; kullanıcı yeniden başvurabilir.
 */
public enum SellerStatus {
    PENDING,
    APPROVED,
    REJECTED
}
