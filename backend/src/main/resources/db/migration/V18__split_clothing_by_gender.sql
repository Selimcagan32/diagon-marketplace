-- "Giyim" ana kategorisi yerine "Kadın" ve "Erkek" gelir; ikisinin altında da Tişört, Pantolon, Kazak ve İç Giyim var.
-- Mevcut "Tişört" kategorisi kimliğini koruyarak Erkek'in altına taşınır; ürünlerin kategori kimliği değişmez.
-- "Ayakkabı" tek kategori olarak kalır ve ana kategori olur; menüde iki cinsiyetin altında da gösterilir.

-- Yeni ana kategoriler Giyim'in yerine girer; sonraki ana kategoriler bir sıra kayar.
UPDATE catalog.categories SET sort_order = sort_order + 1, updated_at = now()
WHERE parent_id IS NULL AND sort_order > 3;

INSERT INTO catalog.categories (id, parent_id, name, slug, sort_order, created_at, updated_at) VALUES
    ('ef1c957d-a21f-543b-b0f3-2f7d6becf4bd', NULL, 'Kadın', 'kadin', 3, now(), now()),
    ('fec215e9-29ce-5eea-8c20-6b4147bb74ae', NULL, 'Erkek', 'erkek', 4, now(), now()),
    ('2ba192ea-af34-5c5f-97cd-3fd2d1276220', 'ef1c957d-a21f-543b-b0f3-2f7d6becf4bd', 'Tişört', 'kadin-tisort', 1, now(), now()),
    ('0fad7bfb-7243-55cf-8602-12cc6852f421', 'ef1c957d-a21f-543b-b0f3-2f7d6becf4bd', 'Pantolon', 'kadin-pantolon', 2, now(), now()),
    ('9500ab03-7f04-5d6d-8456-0855e32cc794', 'ef1c957d-a21f-543b-b0f3-2f7d6becf4bd', 'Kazak', 'kadin-kazak', 3, now(), now()),
    ('f781ea76-4d6a-57f9-9238-8fe78f9ca2ee', 'ef1c957d-a21f-543b-b0f3-2f7d6becf4bd', 'İç Giyim', 'kadin-ic-giyim', 4, now(), now()),
    ('577b34a7-8db6-5ee1-b043-0b2fe86367df', 'fec215e9-29ce-5eea-8c20-6b4147bb74ae', 'Pantolon', 'erkek-pantolon', 2, now(), now()),
    ('2075e16b-9356-5801-b395-e1d5f18769a2', 'fec215e9-29ce-5eea-8c20-6b4147bb74ae', 'Kazak', 'erkek-kazak', 3, now(), now()),
    ('454596a8-8520-5bd0-b9c9-cb5e91983f6b', 'fec215e9-29ce-5eea-8c20-6b4147bb74ae', 'İç Giyim', 'erkek-ic-giyim', 4, now(), now());

UPDATE catalog.categories
SET parent_id = 'fec215e9-29ce-5eea-8c20-6b4147bb74ae', slug = 'erkek-tisort', sort_order = 1, updated_at = now()
WHERE id = '12d79cb9-b9a9-5c1f-9fdd-d9b6b021b991';

-- Ayakkabı en sona, ana kategori olarak.
UPDATE catalog.categories SET parent_id = NULL, sort_order = 7, updated_at = now()
WHERE id = '57192565-4960-5e45-8adc-d4def1ec5010';

-- Giyim artık boş: alt kategorisi ve ürünü yok.
DELETE FROM catalog.categories WHERE id = 'fa1e61a6-30f3-5845-b65b-1588cf1e5ace';
