-- Ödeme denemesi: bir sipariş için kart ile yapılan her deneme ayrı satırdır.
-- Kart numarası saklanmaz, sadece son 4 hanesi tutulur.
-- order_id ve customer_id başka modüllere aittir; modüller arası yabancı anahtar kurulmaz.
CREATE TABLE payment.payments (
    id                   UUID PRIMARY KEY,
    order_id             UUID           NOT NULL,
    customer_id          UUID           NOT NULL,
    amount               NUMERIC(12, 2) NOT NULL,
    currency             VARCHAR(3)     NOT NULL,
    card_last4           VARCHAR(4)     NOT NULL,
    status               VARCHAR(20)    NOT NULL,
    provider_payment_id  VARCHAR(100),
    failure_reason       VARCHAR(50),
    version              BIGINT         NOT NULL,
    created_at           TIMESTAMPTZ    NOT NULL,
    updated_at           TIMESTAMPTZ    NOT NULL,
    CONSTRAINT chk_payments_amount CHECK (amount > 0),
    CONSTRAINT chk_payments_status CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED'))
);

-- Bir siparişin ödeme denemeleri.
CREATE INDEX idx_payments_order ON payment.payments (order_id);
