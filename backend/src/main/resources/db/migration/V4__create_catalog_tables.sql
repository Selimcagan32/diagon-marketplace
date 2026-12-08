-- Kategori ağacı: parent_id boşsa kök kategoridir.
CREATE TABLE catalog.categories (
    id         UUID PRIMARY KEY,
    parent_id  UUID REFERENCES catalog.categories (id),
    name       VARCHAR(100) NOT NULL,
    slug       VARCHAR(120) NOT NULL,
    sort_order INT          NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ  NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_categories_slug UNIQUE (slug)
);

CREATE INDEX idx_categories_parent ON catalog.categories (parent_id);

-- Ürün. seller_id başka modülün kaydıdır; modüller arası yabancı anahtar kurulmaz, sadece kimlik saklanır.
-- attributes: kategoriye göre değişen özellikler (örneğin {"yazar": "...", "sayfa": 320}).
CREATE TABLE catalog.products (
    id          UUID PRIMARY KEY,
    seller_id   UUID          NOT NULL,
    category_id UUID          NOT NULL REFERENCES catalog.categories (id),
    name        VARCHAR(200)  NOT NULL,
    description VARCHAR(2000),
    attributes  JSONB         NOT NULL DEFAULT '{}',
    active      BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ   NOT NULL,
    updated_at  TIMESTAMPTZ   NOT NULL
);

CREATE INDEX idx_products_seller ON catalog.products (seller_id);
CREATE INDEX idx_products_category ON catalog.products (category_id);

-- Varyant: ürünün satılan hali (renk, beden gibi). Fiyat ve stok varyant bazındadır.
CREATE TABLE catalog.product_variants (
    id         UUID PRIMARY KEY,
    product_id UUID           NOT NULL REFERENCES catalog.products (id),
    sku        VARCHAR(64)    NOT NULL,
    name       VARCHAR(100)   NOT NULL,
    price      NUMERIC(12, 2) NOT NULL,
    attributes JSONB          NOT NULL DEFAULT '{}',
    created_at TIMESTAMPTZ    NOT NULL,
    updated_at TIMESTAMPTZ    NOT NULL,
    CONSTRAINT uq_product_variants_sku UNIQUE (sku),
    CONSTRAINT chk_product_variants_price CHECK (price > 0)
);

CREATE INDEX idx_product_variants_product ON catalog.product_variants (product_id);
