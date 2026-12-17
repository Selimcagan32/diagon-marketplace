-- Herkese açık mağaza sayfası için satıcıya üç alan:
-- slug (adres: /magaza/<slug>), şehir ve resmî mağaza işareti (markanın kendi mağazası).

ALTER TABLE seller.sellers
    ADD COLUMN slug     VARCHAR(120),
    ADD COLUMN city     VARCHAR(50),
    ADD COLUMN official BOOLEAN NOT NULL DEFAULT false;

-- Var olan kayıtların slug'ı mağaza adından üretilir (uygulamadaki Seller.slugOf ile aynı kural):
-- Türkçe harfler sadeleşir, harf ve rakam dışındaki her şey tireye döner.
UPDATE seller.sellers
SET slug = trim(BOTH '-' FROM regexp_replace(
        lower(translate(store_name, 'çğıİöşüÇĞÖŞÜâÂ', 'cgiiosucgosuaa')), '[^a-z0-9]+', '-', 'g'));

ALTER TABLE seller.sellers ALTER COLUMN slug SET NOT NULL;
CREATE UNIQUE INDEX uq_sellers_slug ON seller.sellers (slug);

-- V25'teki mağazaların şehri ve resmî mağaza işareti.
UPDATE seller.sellers SET city = 'İstanbul'
WHERE id IN ('e510741e-0098-5cd7-90d0-5c4977988993', -- Diagon
             '071773c9-fed2-5b6d-a645-0ae1158fb122', -- Apple
             '5fc80eda-e19f-5354-bd33-ddba9dfd6d3f', -- Samsung Türkiye
             '9db484b6-ae7d-52fc-ab3e-7b291932b00b', -- Teknosa
             'caecfcf3-6eb0-5cbb-981e-182c4924c7da', -- Mavi
             '47207b3b-9299-5451-851a-0355f051cd7e', -- Koton
             'ee8232b0-b3c5-5a97-8d73-05585829dae1', -- Penti
             'bcc595ab-cf18-5c6e-b7dd-2c745a4933cf', -- Boyner
             '7e6d706c-791e-58c2-86c1-7453dac4213a'); -- Koçtaş
UPDATE seller.sellers SET city = 'Kocaeli'
WHERE id = '2b6e857c-55f4-52a7-b513-a3ad3593757a'; -- FLO

UPDATE seller.sellers SET official = true
WHERE id IN ('e510741e-0098-5cd7-90d0-5c4977988993', -- Diagon
             '071773c9-fed2-5b6d-a645-0ae1158fb122', -- Apple
             '5fc80eda-e19f-5354-bd33-ddba9dfd6d3f', -- Samsung Türkiye
             'caecfcf3-6eb0-5cbb-981e-182c4924c7da', -- Mavi
             '47207b3b-9299-5451-851a-0355f051cd7e', -- Koton
             'ee8232b0-b3c5-5a97-8d73-05585829dae1'); -- Penti
