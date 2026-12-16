-- Ürünün ana kategorisi dışında da listelendiği kategoriler (ör. unisex bir ayakkabı hem Erkek hem Kadın altında).
-- Ana kategori (products.category_id) ürün kartında ve kategori yolunda görünür; ek kategoriler sadece
-- listeleme, marka sayımı ve aramada sayılır.
CREATE TABLE catalog.product_extra_categories (
    product_id  UUID NOT NULL REFERENCES catalog.products (id) ON DELETE CASCADE,
    category_id UUID NOT NULL REFERENCES catalog.categories (id),
    PRIMARY KEY (product_id, category_id)
);

-- Bir kategorinin ürünleri listelenirken kategori kimliğiyle aranır.
CREATE INDEX idx_product_extra_categories_category ON catalog.product_extra_categories (category_id);

-- Puma Speedcat Kadın > Ayakkabı'ya taşınır.
UPDATE catalog.products SET category_id = 'edc7dd04-b54c-572f-b89d-0094dd6e67b8', updated_at = now()
WHERE id = 'efcdfe67-f35a-58fa-857b-0890bdaea25f';

-- New Balance 530 unisex: ana kategorisi Erkek > Ayakkabı, Kadın > Ayakkabı'da da listelenir.
INSERT INTO catalog.product_extra_categories (product_id, category_id) VALUES
    ('e48bbd7f-27c1-536d-82b6-28dad0d81a2f', 'edc7dd04-b54c-572f-b89d-0094dd6e67b8');

-- Değişen ürünler için "product.changed" olayı (uygulamanın yazdığıyla aynı biçim); arama indeksi güncellenir.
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
           'variants', (SELECT jsonb_agg(jsonb_build_object(
                                'variantId', v.id, 'sku', v.sku, 'name', v.name, 'price', v.price)
                            ORDER BY v.sku)
                        FROM catalog.product_variants v WHERE v.product_id = p.id),
           'occurredAt', to_char(now() AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"')),
       now()
FROM catalog.products p
WHERE p.id IN ('efcdfe67-f35a-58fa-857b-0890bdaea25f', 'e48bbd7f-27c1-536d-82b6-28dad0d81a2f');
