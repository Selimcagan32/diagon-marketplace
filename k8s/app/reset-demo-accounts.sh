#!/usr/bin/env bash
# Demo hesaplarını ilk haline döndürür. Şifreleri herkese açıktır; bir ziyaretçi şifreyi değiştirir ya da
# 2FA eklerse hesap diğer ziyaretçilere kapanır. Şifre, ad ve 2FA kayıtları her çalışmada sıfırlanır.
set -euo pipefail

CONFIG=/tmp/kcadm.config

kcadm() {
  /opt/keycloak/bin/kcadm.sh "$@" --config "$CONFIG"
}

kcadm config credentials --server "$KEYCLOAK_URL" --realm diagon \
  --client diagon-backend --secret "$DIAGON_BACKEND_CLIENT_SECRET"

reset_account() {
  local email=$1 password=$2 first_name=$3 last_name=$4 id credential
  id=$(kcadm get users -r diagon -q "username=$email" -q exact=true --fields id --format csv --noquotes)
  if [ -z "$id" ]; then
    echo "Hesap bulunamadı: $email" >&2
    return 1
  fi

  kcadm update "users/$id" -r diagon -s "firstName=$first_name" -s "lastName=$last_name" -s 'requiredActions=[]'
  kcadm set-password -r diagon --userid "$id" --new-password "$password"

  # Şifre dışındaki giriş bilgileri (2FA) silinir.
  kcadm get "users/$id/credentials" -r diagon --fields id,type --format csv --noquotes |
    { grep -v ',password$' || true; } | cut -d, -f1 |
    while read -r credential; do
      kcadm delete "users/$id/credentials/$credential" -r diagon < /dev/null
    done
  echo "Sıfırlandı: $email"
}

# Değerler keycloak/diagon-users-0.json ile aynıdır.
reset_account musteri@diagon.dev Musteri1234 Deneme Müşteri
reset_account satici@diagon.dev Satici1234 Deneme Satıcı
