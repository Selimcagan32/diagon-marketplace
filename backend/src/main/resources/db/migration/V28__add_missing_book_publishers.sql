-- Yayınevi bilgisi eksik iki kitaba Türkçe baskılarının yayınevi eklenir.
-- Ürün sayfası kitaplarda yazarı ve yayınevini başlığın altında gösterir.
-- Ürün önbelleği en geç 10 dakikada yenilenir; arama indeksi yayınevini tutmaz.
UPDATE catalog.products
SET attributes = attributes || '{"yayinevi": "Pegasus Yayınları"}'::jsonb,
    updated_at = now()
WHERE id = 'e0eec169-6627-5b27-9754-71885fd8db30';  -- Açlık Oyunları

UPDATE catalog.products
SET attributes = attributes || '{"yayinevi": "Metis Yayınları"}'::jsonb,
    updated_at = now()
WHERE id = '59e7d11f-79b3-519a-af7e-88d17e31a53f';  -- Yüzüklerin Efendisi Üçlemesi
