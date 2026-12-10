-- Platformun her alt siparişten aldığı komisyon. Oran sipariş anındaki haliyle saklanır;
-- oran sonradan değişse de eski siparişlerin komisyonu değişmez.
-- seller_payout = subtotal - commission_amount (satıcıya ödenecek tutar).
ALTER TABLE orders.sub_orders
    ADD COLUMN commission_rate   NUMERIC(5, 4)  NOT NULL DEFAULT 0.10,
    ADD COLUMN commission_amount NUMERIC(12, 2) NOT NULL DEFAULT 0,
    ADD COLUMN seller_payout     NUMERIC(12, 2) NOT NULL DEFAULT 0;

-- Bu migration'dan önce oluşmuş alt siparişlerin tutarları varsayılan oranla hesaplanır.
UPDATE orders.sub_orders
SET commission_amount = round(subtotal * commission_rate, 2),
    seller_payout     = subtotal - round(subtotal * commission_rate, 2);

-- Varsayılanlar sadece eski satırları doldurmak içindi; yeni satırlarda değerleri uygulama verir.
ALTER TABLE orders.sub_orders
    ALTER COLUMN commission_rate DROP DEFAULT,
    ALTER COLUMN commission_amount DROP DEFAULT,
    ALTER COLUMN seller_payout DROP DEFAULT,
    ADD CONSTRAINT chk_sub_orders_commission_rate CHECK (commission_rate >= 0 AND commission_rate < 1),
    ADD CONSTRAINT chk_sub_orders_commission CHECK (commission_amount >= 0 AND commission_amount <= subtotal),
    ADD CONSTRAINT chk_sub_orders_payout CHECK (seller_payout = subtotal - commission_amount);
