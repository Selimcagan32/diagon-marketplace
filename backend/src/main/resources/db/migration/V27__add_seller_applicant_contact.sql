-- Başvuranın adı ve e-postası başvuru anında kaydedilir; admin başvuruyu kimin yaptığını görür.
-- Bu bilgiler Keycloak'tadır; başvuruyla birlikte saklanınca liste için Keycloak'a gidilmez.
-- Eski kayıtlarda boş kalır.
ALTER TABLE seller.sellers
    ADD COLUMN applicant_name  VARCHAR(200),
    ADD COLUMN applicant_email VARCHAR(255);
