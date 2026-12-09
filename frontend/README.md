# Diagon Frontend

React + Vite arayüzü. Giriş Keycloak üzerinden (Authorization Code + PKCE) yapılır.

## Çalıştırma

Önce ana klasörde `docker compose up -d` ile Keycloak açılmalı.

```bash
npm install
npm run dev
```

Uygulama `http://localhost:5173` adresinde açılır.

## Ayarlar

Varsayılanlar yerel geliştirme içindir; gerekirse `.env.local` dosyasında değiştirilir.

| Değişken | Varsayılan |
| --- | --- |
| `VITE_KEYCLOAK_URL` | `http://localhost:8081` |
| `VITE_KEYCLOAK_REALM` | `diagon` |
| `VITE_KEYCLOAK_CLIENT_ID` | `diagon-frontend` |
