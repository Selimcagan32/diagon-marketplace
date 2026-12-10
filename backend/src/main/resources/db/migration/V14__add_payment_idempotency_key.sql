-- Çift ödeme koruması: istemci her ödeme denemesi için benzersiz bir anahtar gönderir.
-- Aynı müşteri aynı anahtarla ikinci kez gelirse yeni ödeme açılmaz, ilk ödeme döner.
-- Anahtar müşteri başına benzersizdir; başka müşterinin anahtarıyla çakışma olmaz.
ALTER TABLE payment.payments ADD COLUMN idempotency_key VARCHAR(100);

-- Bu migration'dan önce açılmış denemeler kendi kimliklerini anahtar olarak alır.
UPDATE payment.payments SET idempotency_key = id::text WHERE idempotency_key IS NULL;

ALTER TABLE payment.payments ALTER COLUMN idempotency_key SET NOT NULL;

-- Eşzamanlı iki istekte de ikinci kayıt veritabanında reddedilir.
ALTER TABLE payment.payments
    ADD CONSTRAINT uq_payments_customer_idempotency_key UNIQUE (customer_id, idempotency_key);
