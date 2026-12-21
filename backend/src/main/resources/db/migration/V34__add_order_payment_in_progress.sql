-- Ödeme sağlayıcısının cevabı beklenirken true olur. Bu sırada sipariş iptal edilemez,
-- zaman aşımına uğramaz ve ikinci bir ödeme başlamaz.
ALTER TABLE orders.orders ADD COLUMN payment_in_progress BOOLEAN NOT NULL DEFAULT FALSE;

-- Son güvence: bir siparişin aynı anda en fazla bir bekleyen ödemesi olur. İkinci bir başarılı ödeme de
-- yazılamaz: ödeme ve sipariş aynı transaction'da değişir, sipariş sadece CREATED iken PAID olabilir.
CREATE UNIQUE INDEX uq_payments_order_pending
    ON payment.payments (order_id) WHERE status = 'PENDING';
