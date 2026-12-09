-- Demo verisi: 3 demo mağazanın her varyantına 20 adet stok.
-- Stok kimliği varyant kimliğidir; V5'teki sabit varyant kimlikleri sayesinde her ortamda aynı veri oluşur.
INSERT INTO stock.stocks (variant_id, quantity, reserved, created_at, updated_at)
SELECT v.id, 20, 0, now(), now()
FROM catalog.product_variants v
JOIN catalog.products p ON p.id = v.product_id
WHERE p.seller_id IN (
    '674ae086-e01b-5e8f-9311-e0a8638a66e2',
    '531c5fb5-69dc-573d-8d60-cbf735509b8f',
    '7e570993-508b-578a-a309-496eac5a4fb4'
);
