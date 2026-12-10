package com.selimcagan.diagon.order;

import java.util.UUID;

/**
 * Sipariş modülünün dışarıya açtığı işlemler.
 * Diğer modüller (payment) sipariş tablolarına değil bu arayüze başvurur.
 */
public interface OrderApi {

    /**
     * Müşterinin ödenmeyi bekleyen siparişi. Başkasının siparişi NotFoundException (404),
     * CREATED dışındaki sipariş BusinessException (409) fırlatır.
     */
    PayableOrder getPayableOrder(UUID customerId, UUID orderId);
}
