-- Satıcı başvuruları ve onaylanmış satıcılar tek tabloda tutulur; farkı status belirler.
-- id, Keycloak'taki kullanıcı kimliğidir (token'daki sub): her kullanıcının en fazla bir satıcı kaydı olur.
CREATE TABLE seller.sellers (
                                id               UUID PRIMARY KEY,
                                store_name       VARCHAR(100) NOT NULL,
                                description      VARCHAR(500),
                                phone            VARCHAR(20)  NOT NULL,
                                status           VARCHAR(20)  NOT NULL,
                                rejection_reason VARCHAR(255),
                                reviewed_at      TIMESTAMPTZ,
                                version          BIGINT       NOT NULL,
                                created_at       TIMESTAMPTZ  NOT NULL,
                                updated_at       TIMESTAMPTZ  NOT NULL,
                                CONSTRAINT chk_sellers_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'))
);

-- Mağaza adı büyük/küçük harf farkı gözetmeden benzersizdir ("Kitapçı" ile "kitapçı" aynı sayılır).
CREATE UNIQUE INDEX uq_sellers_store_name ON seller.sellers (lower(store_name));

-- Admin bekleyen başvuruları duruma göre listeler.
CREATE INDEX idx_sellers_status ON seller.sellers (status);