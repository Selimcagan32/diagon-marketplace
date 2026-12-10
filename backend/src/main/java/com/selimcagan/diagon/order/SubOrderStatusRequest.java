package com.selimcagan.diagon.order;

import jakarta.validation.constraints.NotNull;

/** Satıcının alt siparişe vereceği yeni durum: PREPARING, SHIPPED ya da DELIVERED. */
public record SubOrderStatusRequest(@NotNull OrderStatus status) {
}
