package com.selimcagan.diagon.order;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Ödenebilir siparişin ödeme modülünün ihtiyaç duyduğu bilgileri.
 */
public record PayableOrder(UUID orderId, UUID customerId, BigDecimal totalAmount) {
}
