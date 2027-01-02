#!/usr/bin/env bash
# Yük testi kümesini kurar: k3d kümesi, bu koddan derlenen imajlar, bütün servisler ve 1000 test hesabı.
# Tekrar çalıştırılırsa imajları yeniden derler ve kümeyi günceller.
#
#   bash load-tests/cluster/up.sh
#   k3d cluster stop diagon-load     # durdur (veri kalır)
#   k3d cluster start diagon-load    # yeniden aç
set -euo pipefail

CLUSTER_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO="$(cd "$CLUSTER_DIR/../.." && pwd)"
BUILD="$REPO/load-tests/.build"
CLUSTER="diagon-load"
SERVICES=(backend frontend payment-simulator log-consumer ml-service)
kube() { kubectl --context "k3d-$CLUSTER" "$@"; }

# Şifreler ilk kurulumda rastgele üretilir ve sadece bu bilgisayarda, Git dışındaki .build klasöründe durur.
mkdir -p "$BUILD"
if [[ ! -f $BUILD/secrets.env ]]; then
  sed "s/=degistir$/=/" "$REPO/k8s/base/secrets.env.example" | while IFS= read -r line; do
    if [[ $line == *= ]]; then line+="$(openssl rand -hex 16)"; fi
    echo "$line"
  done > "$BUILD/secrets.env"
  echo "LOAD_PASSWORD=$(openssl rand -hex 16)" > "$BUILD/load.env"
fi

echo "==> İmajlar derleniyor"
pids=()
for service in "${SERVICES[@]}"; do
  args=()
  if [[ $service == frontend ]]; then args=(--build-arg VITE_KEYCLOAK_URL=http://localhost:8088/auth); fi
  docker build -q -t "diagon-$service:load" "${args[@]}" "$REPO/$service" > /dev/null &
  pids+=($!)
done
for pid in "${pids[@]}"; do wait "$pid"; done

if ! k3d cluster list "$CLUSTER" > /dev/null 2>&1; then
  echo "==> Küme kuruluyor"
  (cd "$CLUSTER_DIR" && k3d cluster create --config k3d.yaml)
fi

echo "==> İmajlar kümeye yükleniyor"
images=("${SERVICES[@]/#/diagon-}")
k3d image import --cluster "$CLUSTER" --mode direct "${images[@]/%/:load}"

echo "==> Manifestler uygulanıyor"
# k8s/ kendi dışındaki keycloak/ ve observability/ klasörlerini okur; şifre dosyası asıl klasöre yazılmasın
# diye üçü de .build altına kopyalanır.
rm -rf "$BUILD/k8s" "$BUILD/keycloak" "$BUILD/observability" "$BUILD/cluster"
cp -r "$REPO/k8s" "$REPO/keycloak" "$REPO/observability" "$CLUSTER_DIR" "$BUILD/"
cp "$BUILD/secrets.env" "$BUILD/k8s/base/secrets.env"
installed="$(kube -n diagon get deployment backend --ignore-not-found -o name)"
(cd "$BUILD" && kubectl kustomize --load-restrictor LoadRestrictionsNone cluster) | kube apply -f - > /dev/null
# Güncellemede etiket (load) aynı kalır; yeni imaj ancak pod yenilenince kullanılır.
if [[ -n $installed ]]; then
  kube -n diagon rollout restart "${SERVICES[@]/#/deployment/}" > /dev/null
fi

echo "==> Servislerin hazır olması bekleniyor"
for target in statefulset/postgres statefulset/kafka statefulset/opensearch deployment/redis deployment/keycloak \
  "${SERVICES[@]/#/deployment/}"; do
  kube -n diagon rollout status "$target" --timeout=600s
done

echo "==> Test hesapları"
set -a
source "$BUILD/load.env"
KEYCLOAK_ADMIN_PASSWORD="$(sed -n 's/^KEYCLOAK_ADMIN_PASSWORD=//p' "$BUILD/secrets.env")"
set +a
python "$REPO/load-tests/data.py" users --keycloak-url http://localhost:8088/auth
echo "==> Hazır: http://localhost:8088"
