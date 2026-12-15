# Kubernetes manifestleri

Canlı ortam tek düğümlü bir k3s kümesidir. Her şey `diagon` namespace'inde çalışır.

| Klasör | İçerik |
| --- | --- |
| `base` | Namespace ve ortak ayar (`diagon-config`: sitenin adresi) |
| `data` | PostgreSQL, Redis, Kafka, OpenSearch |
| `app` | Keycloak, backend, frontend, payment-simulator, log-consumer, ml-service |
| `monitoring` | OpenTelemetry Collector, Tempo, Prometheus, Grafana |

Kalıcı veri tutan servisler (PostgreSQL, Kafka, OpenSearch, Tempo, Prometheus, Grafana) StatefulSet'tir ve k3s'in varsayılan `local-path` diskini kullanır.

Realm dosyaları (`keycloak/`) ve gözlemlenebilirlik ayarları (`observability/`) Docker Compose ile ortaktır; kustomize bunları ConfigMap'e çevirir. Bu dosyalar `k8s/` dışında olduğu için `kubectl apply -k` yerine şu komut kullanılır:

```sh
kubectl kustomize --load-restrictor LoadRestrictionsNone k8s | kubectl apply -f -
```

## Şifreler

Şifreler repoda durmaz. Uygulamadan önce sunucuda `base/secrets.env.example` dosyası `base/secrets.env` adıyla kopyalanır ve değerleri değiştirilir (`secrets.env` Git dışındadır). Kustomize bu dosyadan `diagon-secrets` Secret'ını üretir; dosya yoksa derleme hata verir. Bir şifre değişince Secret'ın adı da değişir ve onu kullanan pod'lar yeniden başlar.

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
