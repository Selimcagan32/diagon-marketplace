-- Kafka'nın kabul etmediği olay (örneğin çok büyük mesaj) birkaç denemeden sonra kenara ayrılır;
-- yoksa arkasındaki bütün olaylar onu beklerdi. Sebebi last_error sütunundadır; sorun giderilince
-- failed_at boşaltılırsa yayıncı olayı yeniden gönderir.
ALTER TABLE outbox.events ADD COLUMN failed_at TIMESTAMPTZ;

DROP INDEX outbox.idx_outbox_events_unpublished;

CREATE INDEX idx_outbox_events_unpublished ON outbox.events (position)
    WHERE published_at IS NULL AND failed_at IS NULL;
