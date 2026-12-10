-- Ana sipariş: müşterinin tek ödemesi. Teslimat adresi sipariş anındaki haliyle kopyalanır;
-- müşteri adresini sonradan değiştirse ya da silse de sipariş etkilenmez.
-- customer_id Keycloak kullanıcı kimliğidir (sub); modüller arası yabancı anahtar kurulmaz.
CREATE TABLE orders.orders (
    id                   UUID PRIMARY KEY,
    customer_id          UUID          NOT NULL,
    status               VARCHAR(20)   NOT NULL,
    total_amount         NUMERIC(12, 2) NOT NULL,
    ship_recipient_name  VARCHAR(100)  NOT NULL,
    ship_phone           VARCHAR(20)   NOT NULL,
    ship_city            VARCHAR(50)   NOT NULL,
    ship_district        VARCHAR(50)   NOT NULL,
    ship_address_line    VARCHAR(255)  NOT NULL,
    ship_postal_code     VARCHAR(10),
    version              BIGINT        NOT NULL,
    created_at           TIMESTAMPTZ   NOT NULL,
    updated_at           TIMESTAMPTZ   NOT NULL,
    CONSTRAINT chk_orders_total CHECK (total_amount >= 0),
    CONSTRAINT chk_orders_status CHECK (status IN ('CREATED', 'PAID', 'PREPARING', 'SHIPPED', 'DELIVERED', 'CANCELLED'))
);

-- Müşterinin sipariş geçmişi en yeniden eskiye listelenir.
CREATE INDEX idx_orders_customer_created ON orders.orders (customer_id, created_at DESC);

-- Alt sipariş: ana siparişin tek bir satıcıya düşen kısmı. Satıcı kendi alt siparişinin durumunu yönetir.
-- Mağaza adı sipariş anındaki haliyle kopyalanır.
CREATE TABLE orders.sub_orders (
    id           UUID PRIMARY KEY,
    order_id     UUID           NOT NULL REFERENCES orders.orders (id),
    seller_id    UUID           NOT NULL,
    seller_name  VARCHAR(100)   NOT NULL,
    status       VARCHAR(20)    NOT NULL,
    subtotal     NUMERIC(12, 2) NOT NULL,
    version      BIGINT         NOT NULL,
    created_at   TIMESTAMPTZ    NOT NULL,
    updated_at   TIMESTAMPTZ    NOT NULL,
    CONSTRAINT uq_sub_orders_order_seller UNIQUE (order_id, seller_id),
    CONSTRAINT chk_sub_orders_subtotal CHECK (subtotal >= 0),
    CONSTRAINT chk_sub_orders_status CHECK (status IN ('CREATED', 'PAID', 'PREPARING', 'SHIPPED', 'DELIVERED', 'CANCELLED'))
);

-- Satıcı kendi alt siparişlerini en yeniden eskiye listeler.
CREATE INDEX idx_sub_orders_seller_created ON orders.sub_orders (seller_id, created_at DESC);

-- Sipariş kalemi: ürün adı, varyant adı, görsel ve birim fiyat sipariş anındaki haliyle saklanır.
-- Satıcı ürünü sonradan değiştirse de eski sipariş aynı kalır; variant_id ve product_id sadece bağlantı içindir.
CREATE TABLE orders.order_items (
    id            UUID PRIMARY KEY,
    sub_order_id  UUID           NOT NULL REFERENCES orders.sub_orders (id),
    variant_id    UUID           NOT NULL,
    product_id    UUID           NOT NULL,
    product_name  VARCHAR(200)   NOT NULL,
    variant_name  VARCHAR(100)   NOT NULL,
    image_url     VARCHAR(300),
    unit_price    NUMERIC(12, 2) NOT NULL,
    quantity      INT            NOT NULL,
    line_total    NUMERIC(12, 2) NOT NULL,
    created_at    TIMESTAMPTZ    NOT NULL,
    CONSTRAINT uq_order_items_sub_order_variant UNIQUE (sub_order_id, variant_id),
    CONSTRAINT chk_order_items_quantity CHECK (quantity > 0),
    CONSTRAINT chk_order_items_unit_price CHECK (unit_price >= 0),
    CONSTRAINT chk_order_items_line_total CHECK (line_total >= 0)
);
