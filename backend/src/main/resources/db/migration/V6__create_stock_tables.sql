-- Varyant başına stok. variant_id catalog modülünün kaydıdır; modüller arası yabancı anahtar kurulmaz.
-- quantity: depodaki toplam adet; reserved: ödemesi beklenen siparişlere ayrılmış adet.
-- Satılabilir adet = quantity - reserved.
CREATE TABLE stock.stocks (
    variant_id UUID PRIMARY KEY,
    quantity   INT         NOT NULL,
    reserved   INT         NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_stocks_quantity CHECK (quantity >= 0),
    CONSTRAINT chk_stocks_reserved CHECK (reserved >= 0 AND reserved <= quantity)
);

-- Bir siparişin bir varyant için ayırdığı adet. Süresi dolan ACTIVE kayıt serbest bırakılır.
-- order_id order modülünün kaydıdır; aynı sipariş aynı varyantı bir kez ayırır.
CREATE TABLE stock.stock_reservations (
    id         UUID PRIMARY KEY,
    order_id   UUID        NOT NULL,
    variant_id UUID        NOT NULL REFERENCES stock.stocks (variant_id),
    quantity   INT         NOT NULL,
    status     VARCHAR(20) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_stock_reservations_order_variant UNIQUE (order_id, variant_id),
    CONSTRAINT chk_stock_reservations_quantity CHECK (quantity > 0),
    CONSTRAINT chk_stock_reservations_status CHECK (status IN ('ACTIVE', 'COMMITTED', 'RELEASED'))
);

CREATE INDEX idx_stock_reservations_variant ON stock.stock_reservations (variant_id);

-- Zaman aşımı görevi sadece süresi dolmuş ACTIVE kayıtları arar; kısmi indeks sadece onları tutar.
CREATE INDEX idx_stock_reservations_active_expiry ON stock.stock_reservations (expires_at)
    WHERE status = 'ACTIVE';
