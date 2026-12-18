-- Mağaza logosu: satıcı panelindeki mağaza ayarlarından girilir. Boşsa mağaza adının baş harfi gösterilir.
ALTER TABLE seller.sellers ADD COLUMN logo_url VARCHAR(300);
