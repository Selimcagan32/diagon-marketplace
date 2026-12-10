package com.selimcagan.diagon.order;

import com.selimcagan.diagon.common.exception.BusinessException;

/**
 * Ana siparişin ve alt siparişin durumu; izin verilen geçişleri de bilir (durum makinesi).
 *
 * <pre>
 * CREATED ──ödeme──▶ PAID ──▶ PREPARING ──▶ SHIPPED ──▶ DELIVERED
 *    │
 *    └──iptal / süre doldu──▶ CANCELLED
 * </pre>
 *
 * Sadece ödenmemiş sipariş iptal edilir; projede iade olmadığı için ödenmiş sipariş iptal edilemez.
 * DELIVERED ve CANCELLED son durumlardır, buradan hiçbir yere geçilmez.
 */
public enum OrderStatus {
    CREATED,
    PAID,
    PREPARING,
    SHIPPED,
    DELIVERED,
    CANCELLED;

    /** Bu durumdan verilen duruma geçilebilir mi? */
    public boolean canTransitionTo(OrderStatus next) {
        return switch (this) {
            case CREATED -> next == PAID || next == CANCELLED;
            case PAID -> next == PREPARING;
            case PREPARING -> next == SHIPPED;
            case SHIPPED -> next == DELIVERED;
            case DELIVERED, CANCELLED -> false;
        };
    }

    /** Geçiş geçerliyse yeni durumu döner, değilse 409 INVALID_STATUS_TRANSITION fırlatır. */
    public OrderStatus transitionTo(OrderStatus next) {
        if (!canTransitionTo(next)) {
            throw new BusinessException("INVALID_STATUS_TRANSITION",
                    "Sipariş durumu " + this + " iken " + next + " yapılamaz");
        }
        return next;
    }
}
