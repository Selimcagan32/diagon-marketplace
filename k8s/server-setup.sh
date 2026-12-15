#!/usr/bin/env bash
# Oracle Cloud sunucusunun hazırlığı (Ubuntu 24.04, arm64): güvenlik duvarında 80 ve 443 portları,
# Kubernetes pod ağına izin ve k3s kurulumu. Sunucuda çalıştırılır; tekrar çalıştırmak zararsızdır.
#
#   sudo bash server-setup.sh
set -euo pipefail

K3S_VERSION="v1.37.3+k3s1"
# k3s'in varsayılan pod ve Service ağları.
POD_CIDR="10.42.0.0/16"
SERVICE_CIDR="10.43.0.0/16"
# Açılışta yüklenen güvenlik duvarı kuralları (iptables-persistent).
RULES_FILE="${RULES_FILE:-/etc/iptables/rules.v4}"

# Kuralı zincirin en başına ekler: hemen uygulanır ve rules.v4 dosyasına yazılır.
# Kural zaten varsa bir şey yapmaz.
allow() {
  local chain=$1
  shift
  if ! iptables -C "$chain" "$@" 2>/dev/null; then
    iptables -I "$chain" 1 "$@"
  fi

  local line="-A $chain $*"
  if [[ -f $RULES_FILE ]] && ! grep -qxF -- "$line" "$RULES_FILE"; then
    # filter tablosunda zincirin ilk kuralından önceye; zincirde kural yoksa tablonun sonuna (COMMIT'ten önce).
    awk -v chain="$chain" -v line="$line" '
      /^\*/ { table = $0 }
      !done && table == "*filter" && (index($0, "-A " chain " ") == 1 || $0 == "COMMIT") { print line; done = 1 }
      { print }
    ' "$RULES_FILE" > "$RULES_FILE.tmp"
    mv "$RULES_FILE.tmp" "$RULES_FILE"
  fi
}

# Oracle'ın Ubuntu imajında iptables, SSH (22) dışındaki her girişi ve sunucudan geçen her paketi reddeder
# (INPUT ve FORWARD zincirlerinin sonunda REJECT). Oracle'ın ağ kuralları (Security List) ayrıca konsoldan açılır.
# Kurallar dosyaya tek tek yazılır; "netfilter-persistent save" kullanılmaz, çünkü k3s kurulduktan sonra
# çalışırsa k3s'in kendi kurallarını da dosyaya yazar.
open_firewall() {
  # Site: HTTP (Let's Encrypt doğrulaması ve HTTPS'e yönlendirme) ve HTTPS.
  allow INPUT -p tcp --dport 80 -j ACCEPT
  allow INPUT -p tcp --dport 443 -j ACCEPT
  # Pod'lar sunucunun kendisiyle konuşur (Kubernetes API, DNS).
  allow INPUT -s "$POD_CIDR" -j ACCEPT
  allow INPUT -s "$SERVICE_CIDR" -j ACCEPT
  # Pod'lar arası ve dışarıdan pod'a giden trafik sunucunun üzerinden geçer.
  allow FORWARD -s "$POD_CIDR" -j ACCEPT
  allow FORWARD -d "$POD_CIDR" -j ACCEPT
}

# k3s: tek düğümlü Kubernetes. Traefik (Ingress) ve ServiceLB birlikte gelir; Traefik 80 ve 443'ü dinler.
# Kubernetes API (6443) internete açılmaz; kubectl sunucuda çalıştırılır.
install_k3s() {
  if command -v k3s > /dev/null; then
    echo "k3s zaten kurulu: $(k3s --version | head -1)"
  else
    # --secrets-encryption: Secret'lar k3s'in veritabanında şifreli saklanır (varsayılan sadece base64).
    curl -sfL https://get.k3s.io | INSTALL_K3S_VERSION="$K3S_VERSION" sh -s - server \
      --secrets-encryption \
      --write-kubeconfig-mode 0600
  fi

  # kubectl sudo'suz çalışsın: ayar dosyası betiği çalıştıran kullanıcıya kopyalanır.
  local user="${SUDO_USER:-ubuntu}"
  local home
  home=$(getent passwd "$user" | cut -d: -f6)
  install -d -m 700 -o "$user" -g "$user" "$home/.kube"
  install -m 600 -o "$user" -g "$user" /etc/rancher/k3s/k3s.yaml "$home/.kube/config"

  k3s kubectl wait --for=condition=Ready node --all --timeout=180s
  k3s kubectl get nodes -o wide
}

main() {
  if [[ $EUID -ne 0 ]]; then
    echo "sudo ile çalıştır: sudo bash $0" >&2
    exit 1
  fi
  if [[ $(uname -m) != aarch64 ]]; then
    echo "Uyarı: sunucu arm64 değil ($(uname -m)); imajlar sadece arm64 için kuruluyor." >&2
  fi

  echo "==> Güvenlik duvarı"
  open_firewall
  echo "==> k3s $K3S_VERSION"
  install_k3s
  echo "==> Hazır. Kontrol: kubectl get nodes"
}

# Dosya "source" ile okunursa (test) sadece fonksiyonlar tanımlanır.
if [[ ${BASH_SOURCE[0]} == "$0" ]]; then
  main "$@"
fi
