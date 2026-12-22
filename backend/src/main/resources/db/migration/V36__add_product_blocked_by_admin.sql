-- Admin'in satıştan kaldırdığı ürün. Satıcı bu ürünü düzenleyebilir ama yeniden satışa açamaz;
-- sadece admin açabilir. Satıcının kendi kapattığı üründe değer false kalır.
ALTER TABLE catalog.products ADD COLUMN blocked_by_admin BOOLEAN NOT NULL DEFAULT FALSE;

-- Engellenen ürün satışta olamaz.
ALTER TABLE catalog.products
    ADD CONSTRAINT ck_products_blocked_not_active CHECK (NOT (blocked_by_admin AND active));
