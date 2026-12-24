#!/usr/bin/env bash
# Sistemi kümeye kurar ya da günceller. Uygulama imajları commit'e bağlı etiketle (sha-xxxxxxx) kurulur:
# hangi kodun çalıştığı bellidir ve eski sürüme dönülebilir. Sunucuda, main güncelken çalıştırılır:
#
#   git pull && bash k8s/deploy.sh          # bulunulan commit'in imajları
#   bash k8s/deploy.sh sha-<commit>        # belirli bir sürüm (geri dönüş)
set -euo pipefail

K8S_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REGISTRY="ghcr.io"
OWNER="selimcagan32"
SERVICES=(backend frontend payment-simulator log-consumer ml-service)
# app/kustomization.yaml'daki yer tutucu.
PLACEHOLDER="surum-yok"

TAG="${1:-sha-$(git -C "$K8S_DIR" rev-parse --short=7 HEAD)}"
if [[ ! $TAG =~ ^sha-[0-9a-f]{7}$ ]]; then
  echo "Geçersiz sürüm: $TAG (örnek: sha-1a2b3c4)" >&2
  exit 1
fi

# İmajları CI, main'e birleştirmeden birkaç dakika sonra yükler. Biri eksikse hiçbir şey değiştirilmez.
image_exists() {
  local repo="$OWNER/diagon-$1" token
  token=$(curl -fsS "https://$REGISTRY/token?scope=repository:$repo:pull" | sed 's/.*"token":"\([^"]*\)".*/\1/')
  curl -fsS -o /dev/null -I -H "Authorization: Bearer $token" \
    -H "Accept: application/vnd.oci.image.index.v1+json" \
    "https://$REGISTRY/v2/$repo/manifests/$TAG" 2> /dev/null
}

echo "==> Sürüm: $TAG"
for service in "${SERVICES[@]}"; do
  if ! image_exists "$service"; then
    echo "İmaj bulunamadı: diagon-$service:$TAG (CI bitti mi?)" >&2
    exit 1
  fi
done

echo "==> Manifestler uygulanıyor"
kubectl kustomize --load-restrictor LoadRestrictionsNone "$K8S_DIR" |
  sed "s|\(image: $REGISTRY/$OWNER/diagon-[a-z-]*\):$PLACEHOLDER\$|\1:$TAG|" |
  kubectl apply -f -

echo "==> Yeni sürümün hazır olması bekleniyor"
for service in keycloak "${SERVICES[@]}"; do
  kubectl -n diagon rollout status "deployment/$service" --timeout=300s
done
echo "==> Hazır: $TAG"
