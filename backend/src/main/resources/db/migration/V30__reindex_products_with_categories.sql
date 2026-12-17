-- Arama indeksine kategori adları ve kitap yazarı eklendi ("kitap" araması bütün kitapları,
-- "sabahattin ali" araması yazarın kitaplarını bulur). Yeni alanlar indekse açılışta eklenir;
-- var olan belgeler ancak ürün olayı yeniden gelince dolar. Bu yüzden her aktif ürün için
-- product.changed olayı outbox'a yazılır (V25 ve V29'daki gibi).
INSERT INTO outbox.events (id, topic, message_key, payload, created_at)
SELECT gen_random_uuid(),
       'product.changed',
       p.id::text,
       jsonb_build_object(
           'productId', p.id,
           'sellerId', p.seller_id,
           'categoryId', p.category_id,
           'extraCategoryIds', COALESCE((SELECT jsonb_agg(e.category_id ORDER BY e.category_id)
                                         FROM catalog.product_extra_categories e WHERE e.product_id = p.id),
                                        '[]'::jsonb),
           'name', p.name,
           'description', p.description,
           'attributes', p.attributes,
           'imageUrl', p.image_url,
           'active', p.active,
           'variants', COALESCE((SELECT jsonb_agg(jsonb_build_object(
                                         'variantId', v.id, 'sku', v.sku, 'name', v.name, 'price', v.price)
                                     ORDER BY v.sku)
                                 FROM catalog.product_variants v WHERE v.product_id = p.id),
                                '[]'::jsonb),
           'createdAt', to_char(p.created_at AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"'),
           'occurredAt', to_char(now() AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"')),
       now()
FROM catalog.products p
WHERE p.active;
