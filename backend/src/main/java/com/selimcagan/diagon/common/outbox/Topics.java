package com.selimcagan.diagon.common.outbox;

/**
 * Kafka konularının adları. Olayı yazan modül ve dinleyen servisler aynı adı kullanır.
 */
public final class Topics {

    /** Sipariş oluştu, stok ayrıldı. Anahtar: sipariş kimliği. */
    public static final String ORDER_CREATED = "order.created";

    /** Sipariş ödendi, stok kesinleşti. Anahtar: sipariş kimliği. */
    public static final String ORDER_PAID = "order.paid";

    /** Sipariş iptal edildi (müşteri, kart reddi ya da süre doldu). Anahtar: sipariş kimliği. */
    public static final String ORDER_CANCELLED = "order.cancelled";

    /** Ürün eklendi ya da değişti; olay ürünün son halini taşır. Anahtar: ürün kimliği. */
    public static final String PRODUCT_CHANGED = "product.changed";

    private Topics() {
    }

    /** Konunun işlenemeyen mesajlarının taşındığı konu (dead letter topic). */
    public static String deadLetter(String topic) {
        return topic + ".dlt";
    }
}
