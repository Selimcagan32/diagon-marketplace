-- "Ayakkabı" tek ana kategori olmaktan çıkar; Kadın ve Erkek'in altında ayrı "Ayakkabı" kategorileri olur
-- (V18'deki giyim ayrımıyla aynı yapı). Böylece Erkek sayfası erkek ayakkabılarını da sayar ve listeler,
-- kadın ayakkabıları erkek ayakkabıları arasında görünmez.
-- Mevcut kategori kimliğini koruyarak Erkek'in altına taşınır; unisex ürünler orada kalır.
UPDATE catalog.categories
SET parent_id = 'fec215e9-29ce-5eea-8c20-6b4147bb74ae', slug = 'erkek-ayakkabi', sort_order = 5, updated_at = now()
WHERE id = '57192565-4960-5e45-8adc-d4def1ec5010';

INSERT INTO catalog.categories (id, parent_id, name, slug, sort_order, created_at, updated_at) VALUES
    ('edc7dd04-b54c-572f-b89d-0094dd6e67b8', 'ef1c957d-a21f-543b-b0f3-2f7d6becf4bd', 'Ayakkabı', 'kadin-ayakkabi', 5, now(), now());

-- Kadın modelleri yeni kategoriye: adidas Handball Spezial Kadın ve Salomon X Ultra 360 W.
UPDATE catalog.products
SET category_id = 'edc7dd04-b54c-572f-b89d-0094dd6e67b8', updated_at = now()
WHERE id IN ('ef722b0e-13fb-557d-ae4b-56bb37993571', '2acdbc56-02d1-55f1-8eb4-07376a78c536');

-- Kategorisi değişen ürünler için "product.changed" olayı yazılır (uygulamanın yazdığıyla aynı biçim);
-- outbox bunları Kafka'ya gönderir, arama indeksi de yeni kategoriyi alır.
INSERT INTO outbox.events (id, topic, message_key, payload, created_at)
SELECT gen_random_uuid(),
       'product.changed',
       p.id::text,
       jsonb_build_object(
           'productId', p.id,
           'sellerId', p.seller_id,
           'categoryId', p.category_id,
           'name', p.name,
           'description', p.description,
           'attributes', p.attributes,
           'imageUrl', p.image_url,
           'active', p.active,
           'variants', (SELECT jsonb_agg(jsonb_build_object(
                                'variantId', v.id, 'sku', v.sku, 'name', v.name, 'price', v.price)
                            ORDER BY v.sku)
                        FROM catalog.product_variants v WHERE v.product_id = p.id),
           'occurredAt', to_char(now() AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"')),
       now()
FROM catalog.products p
WHERE p.id IN ('ef722b0e-13fb-557d-ae4b-56bb37993571', '2acdbc56-02d1-55f1-8eb4-07376a78c536');
