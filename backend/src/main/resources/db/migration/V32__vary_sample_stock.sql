-- Örnek veride bütün varyantların stoku 15-20 idi; "Son n ürün" ve "Tükendi" halleri hiç görünmüyordu.
-- Birkaç varyantın stoku düşürülür (1-4 adet), birkaçı sıfırlanır. Gardena budama makasının tek varyantı
-- tükenir; ürün listede kalır, ürün sayfasında "Tükendi" görünür. Rezerve adet olmadığı için (hepsi 0)
-- quantity doğrudan yazılabilir.

UPDATE stock.stocks s
SET quantity = t.quantity, updated_at = now()
FROM catalog.product_variants v
JOIN (VALUES
    -- Tükenenler
    ('MAVI-STAR-JEAN-PANTOLON-1', 0),
    ('KOTON-KADIN-BASIC-TRIKO-KAZAK-3', 0),
    ('MAVI-HUNTER-JEAN-PANTOLON-3', 0),
    ('PENTI-3LU-TUBE-BOXER-1', 0),
    ('NIKE-COURT-VISION-LO-4', 0),
    ('IPHONE-17-PRO-MAX-2', 0),
    ('GARDENA-PREMIUMCUT-BUDAMA-MAKASI-1', 0),
    -- Azalanlar
    ('MAVI-STAR-JEAN-PANTOLON-2', 3),
    ('KOTON-KADIN-BASIC-TRIKO-KAZAK-2', 2),
    ('KADIN-MAVI-EKRU-BASIC-TISORT-3', 2),
    ('MAVI-ALPAKA-EKRU-KAZAK-1', 3),
    ('JACK-JONES-OLLIE-KAZAK-3', 1),
    ('PENTI-INVISIBLE-SUTYEN-1', 4),
    ('NIKE-COURT-VISION-LO-3', 1),
    ('NIKE-INITIATOR-2', 4),
    ('NEW-BALANCE-109-KADIN-1', 2),
    ('GALAXY-S26-ULTRA-2', 3),
    ('MACBOOK-PRO-M6-2', 2),
    ('HARRY-POTTER-KUTULU-SET-1', 4),
    ('FISKARS-SOLID-KUREK-1', 3)
) AS t(sku, quantity) ON t.sku = v.sku
WHERE s.variant_id = v.id;
