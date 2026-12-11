-- Zamanlanmış görevlerin kilidi (ShedLock). Backend birden fazla kopya çalıştığında
-- aynı görevi aynı anda sadece bir kopya çalıştırır: görev başlamadan önce kendi adıyla
-- bu tabloya kilit yazar, kilit başkasındaysa o turu atlar.
-- Bir modülün verisi değil, ortak altyapı olduğu için public şemadadır.
CREATE TABLE public.shedlock (
    name       VARCHAR(64)  PRIMARY KEY,
    lock_until TIMESTAMP    NOT NULL,
    locked_at  TIMESTAMP    NOT NULL,
    locked_by  VARCHAR(255) NOT NULL
);
