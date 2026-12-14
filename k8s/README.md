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

Uygulamadan önce `diagon-secrets` Secret'ı oluşturulmalıdır. Anahtarları: `POSTGRES_USER`, `POSTGRES_PASSWORD`, `KEYCLOAK_ADMIN`, `KEYCLOAK_ADMIN_PASSWORD`, `DIAGON_ADMIN_PASSWORD`, `DIAGON_BACKEND_CLIENT_SECRET`, `GRAFANA_ADMIN_PASSWORD`.
