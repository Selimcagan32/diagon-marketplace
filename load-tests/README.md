# Yük testleri

[k6](https://k6.io) 2.4.0 ile yazıldı. Testler kendi ortamında ve kendi veritabanıyla çalışır; geliştirme verisine dokunmaz.

| Dosya | İş |
| --- | --- |
| `data.py` | Test hesapları, başlangıç durumu, koşu sonrası tutarlılık kontrolü |
| `lib/` | Giriş ve token yenileme, sitedeki kullanıcı adımları |
| `scenarios/00-smoke.js` | Ön kontrol: 5 kullanıcı her adımı bir kez yapar |
| `scenarios/01-shopping.js` | Gerçekçi alışveriş: 100, 500 ya da 1000 kullanıcı |

## Çalıştırma

`data.py` veritabanına ve Redis'e `--psql` ve `--redis` ile verilen komutlarla bağlanır; varsayılan `k3d-diagon-load` kümesidir. `LOAD_PASSWORD` test hesaplarının ortak şifresidir.

```sh
# Bir kez: 1000 test hesabı (KEYCLOAK_ADMIN_PASSWORD de gerekir)
python load-tests/data.py users --keycloak-url <keycloak adresi>

# Her koşu: sıfırla, çalıştır, kontrol et
python load-tests/data.py reset
k6 run -e API_URL=<site> -e KEYCLOAK_URL=<keycloak adresi> -e LOAD_PASSWORD -e USERS=500 \
  --console-output=paid.txt load-tests/scenarios/01-shopping.js
python load-tests/data.py check --paid-file paid.txt
```

k6 `paid.txt` dosyasının sonuna ekler; her koşudan önce eski dosya silinir.

`reset` bütün siparişleri siler. Yanlış veritabanında çalışmaması için `users` komutunun koyduğu işareti arar; `users` da içinde sipariş olan bir veritabanını işaretlemez.
