-- Outbox: Kafka'ya gidecek olaylar önce bu tabloya yazılır. Olay, onu doğuran değişiklikle
-- (örneğin sipariş kaydıyla) aynı transaction'da yazılır; ya ikisi birden kalır ya hiçbiri.
-- OutboxPublisher gönderilmemiş satırları sırayla okur, Kafka'ya iletir ve published_at'i doldurur.
-- Birden fazla modülün olayı burada durduğu için ortak bir şemadadır.
CREATE SCHEMA IF NOT EXISTS outbox;

CREATE TABLE outbox.events (
    id           UUID PRIMARY KEY,
    topic        VARCHAR(100) NOT NULL,
    -- Kafka mesaj anahtarı (örneğin sipariş kimliği): aynı anahtarlı olaylar aynı bölüme düşer ve sırası korunur.
    message_key  VARCHAR(100) NOT NULL,
    payload      JSONB        NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL,
    published_at TIMESTAMPTZ,
    attempts     INT          NOT NULL DEFAULT 0,
    last_error   VARCHAR(500),
    CONSTRAINT chk_outbox_events_attempts CHECK (attempts >= 0)
);

-- Yayıncı sadece gönderilmemiş satırları oluşma sırasıyla arar; kısmi indeks sadece onları tutar.
CREATE INDEX idx_outbox_events_unpublished ON outbox.events (created_at, id)
    WHERE published_at IS NULL;
