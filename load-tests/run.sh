#!/usr/bin/env bash
# Bir senaryoyu baştan sona koşar: veriyi sıfırlar, k6'yı çalıştırır, tutarlılığı kontrol eder.
# Sonuçlar load-tests/results/<tarih>-<senaryo>/ klasörüne yazılır.
#
#   bash load-tests/run.sh 00-smoke
#   bash load-tests/run.sh 01-shopping USERS=500 HOLD_SECONDS=60
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && (pwd -W 2> /dev/null || pwd))"
K6_IMAGE="grafana/k6:2.4.0"
# k6 kümenin ağında çalışır ve Traefik'e doğrudan bağlanır.
SITE="http://k3d-diagon-load-server-0"

SCENARIO="${1:?Senaryo adı gerekli, örnek: 01-shopping}"
shift
[[ -f $ROOT/scenarios/$SCENARIO.js ]] || { echo "Senaryo yok: $SCENARIO" >&2; exit 1; }
[[ -f $ROOT/.build/load.env ]] || { echo "Önce küme kurulmalı: bash load-tests/cluster/up.sh" >&2; exit 1; }
settings=()
for setting in "$@"; do settings+=(-e "$setting"); done

RESULT="$ROOT/results/$(date +%Y%m%d-%H%M%S)-$SCENARIO"
mkdir -p "$RESULT"
set -a
source "$ROOT/.build/load.env"
set +a
# Git Bash, konteynerin içindeki yolları (/tests) Windows yoluna çevirmesin.
export MSYS_NO_PATHCONV=1

python "$ROOT/data.py" reset

# k6'nın işlemci payı: çok yükselirse yavaşlık siteden değil k6'dan gelebilir.
CONTAINER="diagon-load-k6"
CORES="$(docker info --format '{{.NCPU}}')"
(
  while sleep 5; do docker stats --no-stream --format '{{.CPUPerc}}' "$CONTAINER" 2> /dev/null || true; done
) > "$RESULT/k6-cpu.txt" &
SAMPLER=$!
trap 'kill "$SAMPLER" 2> /dev/null || true' EXIT

k6_exit=0
docker run --rm --name "$CONTAINER" --network k3d-diagon-load --user 0 \
  -v "$ROOT:/tests:ro" -v "$RESULT:/out" -e LOAD_PASSWORD -e NO_COLOR=1 \
  "$K6_IMAGE" run --quiet -e "API_URL=$SITE" -e "KEYCLOAK_URL=$SITE/auth" "${settings[@]}" \
  --console-output=/out/paid.txt --summary-export=/out/summary.json \
  "/tests/scenarios/$SCENARIO.js" 2>&1 | tee "$RESULT/k6.txt" || k6_exit=$?
kill "$SAMPLER" 2> /dev/null || true

awk -v cores="$CORES" '/^[0-9.]+%/ { v = $1 / cores; sum += v; n++; if (v > max) max = v }
  END { if (n) printf "k6 işlemcinin ortalama %%%.1f, en çok %%%.1f kadarını kullandı\n", sum / n, max }' \
  "$RESULT/k6-cpu.txt"

check_exit=0
python "$ROOT/data.py" check --paid-file "$RESULT/paid.txt" | tee "$RESULT/check.txt" || check_exit=$?
echo "Sonuçlar: $RESULT"
if (( k6_exit || check_exit )); then
  echo "KALDI: k6 çıkış kodu $k6_exit, tutarlılık $check_exit" >&2
  exit 1
fi
echo "GEÇTİ"
