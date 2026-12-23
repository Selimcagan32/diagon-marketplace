-- Çift sipariş koruması: istemci her sipariş denemesi için benzersiz bir anahtar gönderir.
-- Aynı müşteri aynı anahtarla tekrar gelirse yeni sipariş açılmaz, ilk sipariş döner.
-- Bu migration'dan önceki siparişlerin anahtarı yoktur (NULL); benzersizlik onları etkilemez.
ALTER TABLE orders.orders ADD COLUMN idempotency_key VARCHAR(100);

-- Eşzamanlı iki istekte de ikinci sipariş veritabanında reddedilir.
ALTER TABLE orders.orders
    ADD CONSTRAINT uq_orders_customer_idempotency_key UNIQUE (customer_id, idempotency_key);
