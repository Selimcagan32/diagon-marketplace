package com.selimcagan.diagon.order;

/**
 * Ana siparişin ve alt siparişin durumu.
 */
public enum OrderStatus {
    CREATED,
    PAID,
    PREPARING,
    SHIPPED,
    DELIVERED,
    CANCELLED
}
