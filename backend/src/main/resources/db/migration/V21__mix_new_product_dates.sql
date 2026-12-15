-- V20'deki yeni ürünlerin eklenme zamanları karıştırılır: ana sayfadaki "Yeni eklenenler" en yeni 8 ürünü
-- gösterir; bu 8 ürün farklı kategorilerden gelir, iç giyim ürünleri yeni ürünlerin en eskisi olur.
-- Sayı, ürünün kaç dakika önce eklenmiş sayılacağıdır.
UPDATE catalog.products p
SET created_at = now() - make_interval(mins => o.minutes_ago),
    updated_at = now() - make_interval(mins => o.minutes_ago)
FROM (VALUES
    ('eec20f2e-da08-5936-86d0-c8227c142441'::uuid, 10), -- Mavi Alpaka Karışımlı Ekru Kazak
    ('44004d2e-61a7-5b9e-9963-fdda29545175'::uuid, 20), -- Gardena Classic Hortum Seti 20 m
    ('028e1f96-a0aa-515c-af28-9b05c9b1dd00'::uuid, 30), -- Mavi Star Jean Pantolon
    ('0302c45c-e97c-56b5-b350-06069d8c5636'::uuid, 40), -- Jack & Jones Ollie Bisiklet Yaka Kazak
    ('5c621412-52d4-5da8-87e8-bfa6909957d4'::uuid, 50), -- Mavi Ekru Basic Tişört
    ('d0fbeec5-0bec-5c6e-a3ae-b844ab95e4cc'::uuid, 60), -- Fiskars Solid Çok Amaçlı Kürek
    ('9649bb1e-89d3-56c1-b5cb-8344f3b305bc'::uuid, 70), -- Mavi Hunter 90'lar Jean Pantolon
    ('0a204e1b-efe8-5743-a3d3-89d31fecfb67'::uuid, 80), -- Koton Bisiklet Yaka Basic Triko Kazak
    ('9195f7b6-e2c8-5c1c-a381-88b4d0a0a7e2'::uuid, 90), -- Koton Regular Fit Chino Pantolon
    ('bdc3fa46-b143-5225-8dce-b638cf7e6dad'::uuid, 100), -- Mavi Yarım Fermuarlı Lacivert Kazak
    ('09ff589a-4e6d-521b-b3e1-388c71779ac2'::uuid, 110), -- Koton Yüksek Bel Geniş Paça Kumaş Pantolon
    ('3e7d9cd5-0184-57a9-bd13-c51b555fceab'::uuid, 120), -- Gardena PremiumCut Budama Makası
    ('875c4561-2773-5684-8726-430b73dc3249'::uuid, 130), -- Mavi 2'li Basic Kadın Tişört
    ('3c5a43a3-1b97-5476-b19a-e2df6195b7b1'::uuid, 140), -- Mavi Jakarlı Bisiklet Yaka Kazak
    ('84e8400f-a8c5-53d0-a219-e4da69c1b5b1'::uuid, 150), -- Mavi Molly Everyday Jean Pantolon
    ('0a3c1cf4-7d81-5915-9ba4-e09d0d29fea7'::uuid, 160), -- Koton Kısa Kollu Triko Kazak
    ('46646839-cd69-5b44-9146-4f40efc35049'::uuid, 170), -- Mavi 177 Comfort Siyah Jean Pantolon
    ('45e00f08-f851-5871-96e9-85f654257434'::uuid, 180), -- Penti Invisible Dikişsiz Sütyen
    ('7da57e72-b3da-52ea-b05a-988bce2510d7'::uuid, 190), -- Penti 3'lü Basic Tube Boxer
    ('fdf86941-76de-5633-8986-658f9e07ef93'::uuid, 200), -- Penti Pamuklu İnce Askılı Atlet
    ('300053db-26fe-5cd9-aacc-075770060a56'::uuid, 210), -- Jack & Jones Connor 3'lü Boxer
    ('c3088fc8-509e-5fbf-a32d-c1ac13ad5ab1'::uuid, 220), -- Penti Cover 3'lü Pamuklu Slip Külot
    ('b31f4a41-24e7-5e1d-8ccf-076cf8d1a1ec'::uuid, 230) -- Penti 5'li Basic Boxer
) AS o (id, minutes_ago)
WHERE p.id = o.id;
