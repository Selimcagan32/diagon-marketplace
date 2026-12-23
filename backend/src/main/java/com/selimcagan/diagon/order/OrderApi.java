package com.selimcagan.diagon.order;

import java.util.UUID;

/**
 * Sipariş modülünün dışarıya açtığı işlemler.
 * Diğer modüller (payment) sipariş tablolarına değil bu arayüze başvurur.
 */
public interface OrderApi {

    /**
     * Ödemeyi başlatır: sipariş "ödeme sürüyor" olarak işaretlenir. markPaid, cancelUnpaid ya da
     * endPayment çağrılana kadar iptal edilemez, zaman aşımına uğramaz ve ikinci ödeme başlamaz.
     * Çağıranın transaction'ına katılır; ödeme kaydıyla birlikte yazılır.
     *
     * Başkasının siparişi NotFoundException (404), CREATED dışındaki sipariş ORDER_NOT_PAYABLE (409),
     * ödemesi süren sipariş PAYMENT_IN_PROGRESS (409) fırlatır.
     * Rezervasyonun süresi dolmuş ya da bir dakikadan az kalmışsa RESERVATION_EXPIRED (409) fırlatır;
     * böylece süresi dolmuş sipariş için para çekilmez.
     */
    PayableOrder startPayment(UUID customerId, UUID orderId);

    /**
     * Ödeme onaylandı: sipariş PAID olur, ayrılan stok depodan düşer.
     * Çağıranın transaction'ına katılır; ödeme kaydı, sipariş ve stok birlikte yazılır.
     */
    void markPaid(UUID orderId);

    /**
     * Ödeme kesin olarak reddedildi: sipariş iptal edilir, ayrılan stok satışa döner.
     * Çağıranın transaction'ına katılır.
     */
    void cancelUnpaid(UUID orderId);

    /**
     * Ödeme sonuçsuz bitti: sipariş CREATED kalır, tekrar ödenebilir ya da iptal edilebilir.
     * Çağıranın transaction'ına katılır.
     */
    void endPayment(UUID orderId);
}
