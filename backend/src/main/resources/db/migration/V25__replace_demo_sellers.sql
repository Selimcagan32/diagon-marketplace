-- Uydurma demo mağazaların (Tekno Pazar, Sayfa Kitabevi, Yuva Store) yerine gerçek satıcılar.
-- Bilinen markanın ürünü markanın resmî mağazasında ya da o markayı satan perakendecide,
-- markası bilinmeyen ürünler ve kitaplar platformun kendi mağazası Diagon'da satılır.
-- Yeni mağazalar da V5'teki gibi Keycloak kullanıcısı değildir; kimlikleri sabittir (UUID v5).
-- Eski mağazalar silinmez: eski siparişlerin alt siparişleri onlara bağlıdır. Sadece ürünleri taşınır.

INSERT INTO seller.sellers (id, store_name, description, phone, status, reviewed_at, version, created_at, updated_at) VALUES
    ('e510741e-0098-5cd7-90d0-5c4977988993', 'Diagon', 'Diagon''un kendi mağazası: kitap, ev, spor ve günlük ihtiyaç ürünleri.', '08500000001', 'APPROVED', '2024-03-01', 0, '2024-03-01', now()),
    ('071773c9-fed2-5b6d-a645-0ae1158fb122', 'Apple', 'iPhone ve Mac ürünlerinde Apple Türkiye garantili resmî mağaza.', '08500000002', 'APPROVED', '2024-06-12', 0, '2024-06-12', now()),
    ('5fc80eda-e19f-5354-bd33-ddba9dfd6d3f', 'Samsung Türkiye', 'Galaxy telefonlarda Samsung Türkiye garantili resmî mağaza.', '08500000003', 'APPROVED', '2024-05-20', 0, '2024-05-20', now()),
    ('9db484b6-ae7d-52fc-ab3e-7b291932b00b', 'Teknosa', 'Bilgisayar, telefon ve teknoloji ürünlerinde yetkili satıcı.', '08500000004', 'APPROVED', '2024-09-03', 0, '2024-09-03', now()),
    ('caecfcf3-6eb0-5cbb-981e-182c4924c7da', 'Mavi', 'Jean, tişört ve kazakta Mavi''nin resmî mağazası.', '08500000005', 'APPROVED', '2024-04-15', 0, '2024-04-15', now()),
    ('47207b3b-9299-5451-851a-0355f051cd7e', 'Koton', 'Kadın ve erkek giyimde Koton''un resmî mağazası.', '08500000006', 'APPROVED', '2024-07-08', 0, '2024-07-08', now()),
    ('ee8232b0-b3c5-5a97-8d73-05585829dae1', 'Penti', 'İç giyim ve ev giyiminde Penti''nin resmî mağazası.', '08500000007', 'APPROVED', '2024-08-21', 0, '2024-08-21', now()),
    ('bcc595ab-cf18-5c6e-b7dd-2c745a4933cf', 'Boyner', 'Giyim, ayakkabı ve outdoor ürünlerinde dünya markaları.', '08500000008', 'APPROVED', '2025-01-14', 0, '2025-01-14', now()),
    ('2b6e857c-55f4-52a7-b513-a3ad3593757a', 'FLO', 'Nike, adidas, Puma ve New Balance spor ayakkabıları.', '08500000009', 'APPROVED', '2024-11-02', 0, '2024-11-02', now()),
    ('7e6d706c-791e-58c2-86c1-7453dac4213a', 'Koçtaş', 'Ev, mutfak, aydınlatma ve bahçe ürünleri.', '08500000010', 'APPROVED', '2025-02-10', 0, '2025-02-10', now());

-- Ürünler yeni satıcılarına taşınır.

-- Diagon (28 ürün)
UPDATE catalog.products SET seller_id = 'e510741e-0098-5cd7-90d0-5c4977988993', updated_at = now()
WHERE id IN (
    '3af4cf11-12d0-5e86-b0f1-58e64cf9df76', -- 1969 Vintage Baskılı Unisex Tişört Siyah
    '21ce9943-b4a1-5aa3-8368-445416e8f5e6', -- 9 Parça Rendeli Saklama ve Karıştırma Seti
    'e0eec169-6627-5b27-9754-71885fd8db30', -- Açlık Oyunları
    '5865423e-dc1c-5e39-af7a-212427549b55', -- Alacakaranlık
    '8bf0b6e5-2ab4-5e39-829d-39dc3c15355f', -- Beyaz Zambaklar Ülkesinde
    'c603d6f6-d451-5775-b6ff-a195b7574f82', -- Delta Grand Master Ayarlanabilir Bench
    'b5c5136b-1ff3-514d-b031-098d90870629', -- Direnç Bandı Seti 4'lü
    '65b5cf5c-b0c4-5726-99bb-387ea319eafe', -- Harry Potter Kutulu Set (7 Kitap)
    '7373fd06-fde3-5b9e-94e8-6ca163566b0b', -- İç Mekan Şerit LED 5 m Günışığı
    '242fb198-cefa-57b4-b613-fc1bd2b8b016', -- Kadın V Yaka Kısa Kollu Tişört Kırmızı
    'b084715f-7250-5b29-92fa-75e5f9891abd', -- Kamp Kutusu ve Masası 55 L Haki
    'cdd40894-877f-58aa-9765-56936df1d58b', -- Kamp Ocağı Başlığı ve 450 g Kartuş
    'c180fa0b-cc12-51e8-b1db-02b2ae6a77f2', -- Kapaklı Çelik Saklama Kabı Seti
    '50078788-c906-511f-9003-8996aa0a58d7', -- Katlanır Kamp Sandalyesi
    '0cada3da-c53e-5f5d-ad2d-9ff3ef4a364b', -- Kuyucaklı Yusuf
    '18ef9643-7e61-55a4-a75d-b9c1c682d3b9', -- Martin Eden
    'a6b5e012-ea02-52ca-867e-c264c80b0eb9', -- Odysseia
    '448687ff-1eb5-5eab-bd93-1107be9ccfa3', -- Papatya Model LED Avize 50 cm
    '705a8f55-82e2-57a1-bb71-c9babd938fde', -- Philips SFL3341 Şarjlı Kafa Lambası
    '790189a0-712f-52e3-932d-9615ea7901ce', -- Plastik Kettlebell
    '08eaf27f-1994-5882-98be-bfa44a73c106', -- Proforce Optimum Koşu Bandı
    'bc000156-f660-5286-a574-7c585074bc3b', -- Şarjlı Sensörlü Kabin Lambası
    '019ce9ff-8cee-523a-89a1-9e61cdb0ebf9', -- The Maze Runner
    'f606b32a-eff0-5f60-b7f9-be9c1fe8a9da', -- Üç Ayaklı Lambader Bej
    'f47c59af-0008-597c-b2aa-bd477d08c6d1', -- Uzun Hikâye
    '9cbf1f7e-88c3-5fac-a3fc-caf05b719626', -- Vinil Kaplı Dambıl (Tek Adet)
    'ff0c8dea-4853-5df4-9c56-fdf7ef8228bc', -- Volemi Şarjlı Kamp Lambası ve El Feneri
    '59e7d11f-79b3-519a-af7e-88d17e31a53f' -- Yüzüklerin Efendisi Üçlemesi
);

-- Apple (4 ürün)
UPDATE catalog.products SET seller_id = '071773c9-fed2-5b6d-a645-0ae1158fb122', updated_at = now()
WHERE id IN (
    '411ea8b4-1958-5772-bcb5-21d4ef21cb89', -- Apple iPhone 17 Pro Max Kozmik Turuncu
    '901e05f7-8fff-5085-a5c5-53cabd2d376c', -- Apple iPhone 18 Pro Max Burgonya
    '25a7a9f5-c3ab-51ed-8f15-abe800b0875a', -- Apple MacBook Pro M6 14 inç Uzay Siyahı
    '96715734-b112-5684-8d59-f332547a5d1e' -- Apple Mac Studio M4 Max
);

-- Samsung Türkiye (3 ürün)
UPDATE catalog.products SET seller_id = '5fc80eda-e19f-5354-bd33-ddba9dfd6d3f', updated_at = now()
WHERE id IN (
    'b0b7b2ab-0bb3-5c43-9a4f-0a7a451b79b7', -- Samsung Galaxy S25 Ultra Gri Titanyum
    '3d72185a-3f51-5f8a-9d46-e5f66f7bf559', -- Samsung Galaxy S26 Ultra Gök Mavisi
    'dd6cb579-64db-565a-adde-70bfe0e838eb' -- Samsung Galaxy Z Fold8 Lavanta
);

-- Teknosa (3 ürün)
UPDATE catalog.products SET seller_id = '9db484b6-ae7d-52fc-ab3e-7b291932b00b', updated_at = now()
WHERE id IN (
    '746f9b5e-68ad-58f5-8197-cc06f02b715d', -- Asus ProArt P16 H7607BA
    '8dbcce8a-0641-5711-ac21-a7b3f718b909', -- Asus ROG Strix Scar 18 Oyun Bilgisayarı
    'd7ddd6eb-4faa-5f40-aab7-482e77631892' -- HP Omen 16 Oyun Bilgisayarı
);

-- Mavi (11 ürün)
UPDATE catalog.products SET seller_id = 'caecfcf3-6eb0-5cbb-981e-182c4924c7da', updated_at = now()
WHERE id IN (
    '46646839-cd69-5b44-9146-4f40efc35049', -- Mavi 177 Comfort Siyah Jean Pantolon
    '875c4561-2773-5684-8726-430b73dc3249', -- Mavi 2'li Basic Kadın Tişört
    'fd1a402d-573c-50ed-af21-11998e7d182f', -- Mavi 2'li Bisiklet Yaka Basic Tişört
    'f3ac77aa-308e-5ef6-974c-7f7c3f7f6790', -- Mavi 3'lü Bol Kesim Basic Tişört
    'eec20f2e-da08-5936-86d0-c8227c142441', -- Mavi Alpaka Karışımlı Ekru Kazak
    '5c621412-52d4-5da8-87e8-bfa6909957d4', -- Mavi Ekru Basic Tişört
    '9649bb1e-89d3-56c1-b5cb-8344f3b305bc', -- Mavi Hunter 90'lar Jean Pantolon
    '3c5a43a3-1b97-5476-b19a-e2df6195b7b1', -- Mavi Jakarlı Bisiklet Yaka Kazak
    '84e8400f-a8c5-53d0-a219-e4da69c1b5b1', -- Mavi Molly Everyday Jean Pantolon
    '028e1f96-a0aa-515c-af28-9b05c9b1dd00', -- Mavi Star Jean Pantolon
    'bdc3fa46-b143-5225-8dce-b638cf7e6dad' -- Mavi Yarım Fermuarlı Lacivert Kazak
);

-- Koton (4 ürün)
UPDATE catalog.products SET seller_id = '47207b3b-9299-5451-851a-0355f051cd7e', updated_at = now()
WHERE id IN (
    '0a204e1b-efe8-5743-a3d3-89d31fecfb67', -- Koton Bisiklet Yaka Basic Triko Kazak
    '0a3c1cf4-7d81-5915-9ba4-e09d0d29fea7', -- Koton Kısa Kollu Triko Kazak
    '9195f7b6-e2c8-5c1c-a381-88b4d0a0a7e2', -- Koton Regular Fit Chino Pantolon
    '09ff589a-4e6d-521b-b3e1-388c71779ac2' -- Koton Yüksek Bel Geniş Paça Kumaş Pantolon
);

-- Penti (5 ürün)
UPDATE catalog.products SET seller_id = 'ee8232b0-b3c5-5a97-8d73-05585829dae1', updated_at = now()
WHERE id IN (
    '7da57e72-b3da-52ea-b05a-988bce2510d7', -- Penti 3'lü Basic Tube Boxer
    'b31f4a41-24e7-5e1d-8ccf-076cf8d1a1ec', -- Penti 5'li Basic Boxer
    'c3088fc8-509e-5fbf-a32d-c1ac13ad5ab1', -- Penti Cover 3'lü Pamuklu Slip Külot
    '45e00f08-f851-5871-96e9-85f654257434', -- Penti Invisible Dikişsiz Sütyen
    'fdf86941-76de-5633-8986-658f9e07ef93' -- Penti Pamuklu İnce Askılı Atlet
);

-- Boyner (4 ürün)
UPDATE catalog.products SET seller_id = 'bcc595ab-cf18-5c6e-b7dd-2c745a4933cf', updated_at = now()
WHERE id IN (
    '300053db-26fe-5cd9-aacc-075770060a56', -- Jack & Jones Connor 3'lü Boxer
    '12130a06-f58f-5d77-9dfd-398fa31c1f27', -- Jack & Jones Milano Polo Yaka Triko Tişört Siyah
    '0302c45c-e97c-56b5-b350-06069d8c5636', -- Jack & Jones Ollie Bisiklet Yaka Kazak
    '2acdbc56-02d1-55f1-8eb4-07376a78c536' -- Salomon X Ultra 360 W Bej
);

-- FLO (4 ürün)
UPDATE catalog.products SET seller_id = '2b6e857c-55f4-52a7-b513-a3ad3593757a', updated_at = now()
WHERE id IN (
    'ef722b0e-13fb-557d-ae4b-56bb37993571', -- adidas Handball Spezial Kadın Pembe
    'e48bbd7f-27c1-536d-82b6-28dad0d81a2f', -- New Balance 530 Beyaz
    '6e8d1640-6e1b-542d-9170-fa46d86446ec', -- Nike Air Jordan 1 Mid
    'efcdfe67-f35a-58fa-857b-0890bdaea25f' -- Puma Speedcat OG Kırmızı
);

-- Koçtaş (7 ürün)
UPDATE catalog.products SET seller_id = '7e6d706c-791e-58c2-86c1-7453dac4213a', updated_at = now()
WHERE id IN (
    'd0fbeec5-0bec-5c6e-a3ae-b844ab95e4cc', -- Fiskars Solid Çok Amaçlı Kürek
    '7dfa0391-7a49-5ddc-b658-980962260295', -- Fissler Vitaquick Düdüklü Tencere 6 L
    '44004d2e-61a7-5b9e-9963-fdda29545175', -- Gardena Classic Hortum Seti 20 m
    '3e7d9cd5-0184-57a9-bd13-c51b555fceab', -- Gardena PremiumCut Budama Makası
    'd4cfbb58-ff5a-543a-9ba7-4ef295ea7519', -- Stanley Classic Vakumlu Termos 1,9 L
    '5930d96c-a512-53c1-ae6b-68105b5b2e99', -- TP-Link Tapo L530E Akıllı LED Ampul
    '9ebedb12-3104-5c8f-9de2-ca7f3251291d' -- Zagori 60 Parça Çatal Kaşık Takımı
);

-- Arama indeksindeki belgelerde satıcı kimliği de güncellensin diye taşınan her ürün için
-- "product.changed" olayı (uygulamanın yazdığıyla aynı biçim) yazılır.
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
WHERE p.seller_id IN (
                      'e510741e-0098-5cd7-90d0-5c4977988993',
                      '071773c9-fed2-5b6d-a645-0ae1158fb122',
                      '5fc80eda-e19f-5354-bd33-ddba9dfd6d3f',
                      '9db484b6-ae7d-52fc-ab3e-7b291932b00b',
                      'caecfcf3-6eb0-5cbb-981e-182c4924c7da',
                      '47207b3b-9299-5451-851a-0355f051cd7e',
                      'ee8232b0-b3c5-5a97-8d73-05585829dae1',
                      'bcc595ab-cf18-5c6e-b7dd-2c745a4933cf',
                      '2b6e857c-55f4-52a7-b513-a3ad3593757a',
                      '7e6d706c-791e-58c2-86c1-7453dac4213a'
);
