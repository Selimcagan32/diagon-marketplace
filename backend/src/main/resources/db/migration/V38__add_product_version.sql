-- İyimser kilit: ürün her değiştiğinde artar. Aynı ürünü aynı anda değiştiren iki istekten
-- ikincisi eski sürümü gördüğü için reddedilir; ilkinin değişikliği sessizce ezilmez.
ALTER TABLE catalog.products ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
