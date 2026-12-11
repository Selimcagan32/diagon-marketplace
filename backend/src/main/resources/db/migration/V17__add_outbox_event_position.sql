-- Olayların gönderim sırası. Aynı transaction'da yazılan iki olayın created_at değeri aynı çıkabilir;
-- o zaman sıra rastgele kimliğe kalırdı. position veritabanının artan sayacıdır, her yeni satır
-- bir öncekinden büyük numara alır. Yayıncı olayları bu sıraya göre gönderir.
ALTER TABLE outbox.events ADD COLUMN position BIGINT GENERATED ALWAYS AS IDENTITY;

ALTER TABLE outbox.events ADD CONSTRAINT uq_outbox_events_position UNIQUE (position);

DROP INDEX outbox.idx_outbox_events_unpublished;

CREATE INDEX idx_outbox_events_unpublished ON outbox.events (position)
    WHERE published_at IS NULL;
