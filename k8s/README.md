# Kubernetes manifestleri

Canlı ortam tek düğümlü bir k3s kümesidir. Her şey `diagon` namespace'inde çalışır.

| Klasör | İçerik |
| --- | --- |
| `base` | Namespace, ortak ayar (`diagon-config`: sitenin adresi) ve ağ kuralları |
| `data` | PostgreSQL, Redis, Kafka, OpenSearch |
| `app` | Keycloak, backend, frontend, payment-simulator, log-consumer, ml-service |
| `monitoring` | OpenTelemetry Collector, Tempo, Prometheus, Grafana |

Kalıcı veri tutan servisler (PostgreSQL, Kafka, OpenSearch, Tempo, Prometheus, Grafana) StatefulSet'tir ve k3s'in varsayılan `local-path` diskini kullanır.

Realm dosyaları (`keycloak/`) ve gözlemlenebilirlik ayarları (`observability/`) Docker Compose ile ortaktır; kustomize bunları ConfigMap'e çevirir. Bu dosyalar `k8s/` dışında olduğu için `kubectl apply -k` çalışmaz; kurulum ve güncelleme `deploy.sh` ile yapılır.

## Kurulum ve güncelleme

CI, `main`'deki her commit'in imajlarını `sha-<commit>` etiketiyle GHCR'a yükler. Betik bulunulan commit'in imajlarını kurar; imajlar henüz yüklenmediyse hiçbir şeyi değiştirmeden durur. Önce [şifreler](#şifreler) hazırlanır, sonra repo klasöründe:

```sh
git pull && bash k8s/deploy.sh
```

Yeni sürümde sorun çıkarsa eski sürümün etiketi verilir. Veritabanı migration'ları geri alınmaz; yeni sürüm tabloları değiştirdiyse eski kodun yeni tablolarla çalıştığından emin olunur.

```sh
bash k8s/deploy.sh sha-<commit>
```

Çalışan sürüm: `kubectl -n diagon get deployments -o wide`

## Sunucu hazırlığı

Sunucu Oracle Cloud'da Ampere A1 (arm64), Ubuntu 24.04; Always Free sınırı 4 OCPU ve 24 GB bellek.

1. Oracle konsolunda sunucunun ağına (VCN → Security List → Ingress Rules) iki kural eklenir: kaynak `0.0.0.0/0`, TCP, hedef port `80` ve `443`. SSH (22) zaten açıktır. Kubernetes API (6443) açılmaz.
2. Sunucuda repo klonlanır ve betik çalıştırılır:

   ```sh
   git clone https://github.com/Selimcagan32/diagon-marketplace.git
   sudo bash diagon-marketplace/k8s/server-setup.sh
   ```

   Betik sunucunun kendi güvenlik duvarında (iptables) 80 ve 443'ü ve pod ağını açar, k3s'i kurar (`--secrets-encryption`: Secret'lar diskte şifreli) ve `kubectl`'i sudo'suz kullanılabilir yapar. Tekrar çalıştırmak zararsızdır.
3. Kontrol: sunucuda `kubectl get nodes` → `Ready`. Kendi bilgisayarından `curl http://<sunucu IP>` → Traefik'ten `404 page not found` (80 portu kümeye ulaşıyor demektir; site henüz yüklenmedi).

## Şifreler

Şifreler repoda durmaz. Uygulamadan önce sunucuda `base/secrets.env.example` dosyası `base/secrets.env` adıyla kopyalanır ve değerleri değiştirilir (`secrets.env` Git dışındadır). Kustomize bu dosyadan `diagon-secrets` Secret'ını üretir; dosya yoksa derleme hata verir. Bir şifre değişince Secret'ın adı da değişir ve onu kullanan pod'lar yeniden başlar.

Backend ve Keycloak veritabanına kendi kullanıcısıyla (`diagon`, `keycloak`) bağlanır; her biri sadece kendi veritabanına erişir. Bu kullanıcılar PostgreSQL'in ilk açılışında `secrets.env`'deki şifrelerle oluşur. Veritabanı şifresini sonradan değiştirmek için önce PostgreSQL'de de değiştirilir:

```sh
kubectl -n diagon exec -it postgres-0 -- psql -U postgres -c '\password diagon'
```

## Yedekler

`postgres-backup` CronJob'u her gün 03:00'te (UTC) `diagon` ve `keycloak` veritabanlarını Oracle Object Storage'a yükler. Kurulumdan önce Oracle konsolunda bir kez:

1. Storage → Buckets → Create Bucket: ad `diagon-backups`, görünürlük Private.
2. Bucket'ta Lifecycle Policy Rules: 14 günden eski nesneler silinir.
3. Bucket'ta Pre-Authenticated Requests: hedef Bucket, erişim "Permit object writes" (sadece yazma), bitiş tarihi bir yıl sonrası. Adres sadece bir kez gösterilir; `secrets.env`'deki `BACKUP_UPLOAD_URL`'e yazılır.

Adresin süresi dolunca yedek görevi hata verir; yenisi alınıp aynı yere yazılır. Hemen yedek almak ve sonucu görmek için:

```sh
kubectl -n diagon create job postgres-backup-now --from=cronjob/postgres-backup
kubectl -n diagon logs job/postgres-backup-now -c upload -f
```

Geri yükleme: dosya konsoldan indirilip sunucuya kopyalanır. Backend durdurulur, veritabanı yedekteki haline döner, backend yeniden açılır:

```sh
kubectl -n diagon scale deployment backend --replicas=0
kubectl -n diagon exec -i postgres-0 -- pg_restore -U postgres -d diagon --clean --if-exists --single-transaction < diagon-<tarih>.dump
kubectl -n diagon scale deployment backend --replicas=2
```

Keycloak için aynı komutlarda `diagon` veritabanı yerine `keycloak`, `backend` yerine `keycloak` (1 kopya) yazılır.

## Demo hesaplar

`musteri@diagon.dev` ve `satici@diagon.dev` hesaplarının şifreleri herkese açıktır. `demo-account-reset` CronJob'u bu iki hesabın şifresini, adını ve 2FA kayıtlarını 15 dakikada bir ilk haline döndürür. Hemen çalıştırmak için:

```sh
kubectl -n diagon create job demo-account-reset-now --from=cronjob/demo-account-reset
```

## Demo siparişler

`scripts/demo-orders.py` "Çok satanlar" ve öneri bölümlerini doldurur. Betik şifreyle doğrudan token veren `diagon-test` client'ını kullanır; bu client canlıda kapalıdır. Betikten önce açılır, iş bitince aynı komut `enabled=false` ile çalıştırılıp kapatılır:

```sh
kubectl -n diagon exec deploy/keycloak -- bash -c '
  kc() { /opt/keycloak/bin/kcadm.sh "$@" --config /tmp/kcadm.config; }
  kc config credentials --server http://localhost:8080/auth --realm master \
    --user "$KC_BOOTSTRAP_ADMIN_USERNAME" --password "$KC_BOOTSTRAP_ADMIN_PASSWORD"
  id=$(kc get clients -r diagon -q clientId=diagon-test --fields id --format csv --noquotes)
  kc update "clients/$id" -r diagon -s enabled=true
  rm /tmp/kcadm.config'
```

## Grafana panelini paylaşma

Grafana'ya giriş yönetici şifresiyle yapılır. Ziyaretçiler sadece "Diagon" panelini görür; panelin dışında sorgu çalıştıramaz, log ve iz göremez. Paylaşım Grafana'nın kendi diskinde durur, kurulumdan sonra bir kez açılır:

```sh
kubectl -n diagon exec grafana-0 -- sh -c 'curl -fsS -u "admin:$GF_SECURITY_ADMIN_PASSWORD" \
  -H "Content-Type: application/json" \
  -d "{\"uid\":\"diagon-public\",\"accessToken\":\"d1a90000000040008000000000000001\",\"isEnabled\":true,\"timeSelectionEnabled\":true,\"share\":\"public\"}" \
  http://localhost:3000/grafana/api/dashboards/uid/diagon-overview/public-dashboards'
```

Panelin adresi: `https://diagon.selimcagan.com/grafana/public-dashboards/d1a90000000040008000000000000001`

## Ağ kuralları

Namespace'e gelen bağlantılar varsayılan olarak kapalıdır; `base/network-policies.yaml` sadece gereken servis çiftlerini açar. Örneğin Redis'e yalnızca backend ve ml-service bağlanabilir. Dışarıdan gelen istekler sadece Traefik üzerinden frontend, backend, Keycloak ve Grafana'ya ulaşır.

## Yetkiler

Hiçbir konteyner root olarak çalışmaz ve sonradan yetki kazanamaz. Kısıtlar `kustomization.yaml` dosyasındaki yamayla bütün pod'lara uygulanır; root ile başlayan bir imaj açılmaz.

## Kopyalar, kaynaklar ve sağlık kontrolleri

- Backend 2 kopya çalışır. Güncellemede önce yeni pod hazır olur, sonra eskisi kapanır.
- Her konteynerin bellek isteği limitine eşittir; limiti aşan konteyner yeniden başlatılır. Toplam yaklaşık 10 GB. CPU'da sadece istek var, limit yok (boşta CPU varsa servis kullanabilir).
- Java servislerinde `-XX:MaxRAMPercentage=75`: heap konteyner belleğinin yüzde 75'i.
- `startupProbe`: açılışı yavaş servisler (backend, Keycloak, Kafka, OpenSearch) için; geçene kadar diğer kontroller beklemede.
- `livenessProbe`: başarısız olursa konteyner yeniden başlatılır. Sadece sürecin kendisine bakar.
- `readinessProbe`: başarısız olursa Service o pod'a istek göndermez.

| Servis | Sağlık kontrolü |
| --- | --- |
| backend | `/actuator/health/liveness`, `/actuator/health/readiness` |
| payment-simulator, log-consumer | `/actuator/health/liveness`, `/actuator/health/readiness` |
| keycloak | yönetim portu 9000: `/auth/health/started`, `/auth/health/live`, `/auth/health/ready` |
| ml-service | `/health` |
| frontend | `/` |
| postgres | `pg_isready` |
| redis | `redis-cli ping` |
| kafka, otel-collector | port açık mı (TCP) |
| opensearch | TCP; hazır olmak için küme en az `yellow` |
| tempo | `/ready` |
| prometheus | `/-/healthy`, `/-/ready` |
| grafana | `/api/health` |
