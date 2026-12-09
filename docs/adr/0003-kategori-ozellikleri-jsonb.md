# ADR-003: Kategoriye özel özellikler için PostgreSQL JSONB

**Durum:** Kabul edildi (9 Aralık 2026)

## Bağlam
Her kategorinin ürün özellikleri farklıdır: kitapta yazar ve sayfa sayısı, telefonda ekran ve hafıza, tişörtte kumaş ve beden. Özellik listesi kategori eklendikçe değişir. Her özelliğe ayrı sütun açmak tabloyu boş sütunlarla doldurur; EAV (ayrı satırlarda anahtar-değer) tablosu ise bir ürünü okumak için çok sayıda satır ve karmaşık sorgu ister.

## Karar
Ürün ve varyant özellikleri `catalog.products.attributes` ve `catalog.product_variants.attributes` sütunlarında JSONB olarak tutulur. Ortak alanlar (ad, kategori, fiyat, SKU) normal sütunlardadır. Java tarafında özellikler `Map<String, Object>` olarak okunur ve yazılır.

## Neden
- Yeni kategori ya da özellik için migration gerekmez.
- Ürün tek satırda okunur; EAV'deki gibi birleştirme sorgusu yoktur.
- JSONB, PostgreSQL'de sorgulanabilir ve gerektiğinde GIN indeksiyle hızlandırılabilir; ayrı bir NoSQL veritabanı gerekmez.

## Sonuçlar
- Özelliklerin türü ve zorunluluğu veritabanında denetlenmez; istekte en fazla 30 özellik sınırı vardır.
- Ürün listesi özelliklere göre filtrelenmez; metin araması OpenSearch'te yapılır.
- Fiyat ve stok gibi iş kuralı taşıyan alanlar JSONB'ye konmaz.
