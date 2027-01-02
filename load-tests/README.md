# Yük testleri

[k6](https://k6.io) 2.4.0 ile yazıldı. Testler bu bilgisayarda ayrı bir Kubernetes kümesinde (k3d) ve kendi veritabanıyla çalışır; geliştirme verisine dokunmaz. Küme canlının manifestlerini (`k8s/`) kullanır: backend 2 kopya, istekler Traefik üzerinden gelir.

| Dosya | İş |
| --- | --- |
| `cluster/up.sh` | Kümeyi kurar ya da günceller, 1000 test hesabını açar |
| `cluster/kustomization.yaml` | Canlıdan farklar: yerel adres ve imajlar, test girişi, kapalı zamanlanmış görevler |
| `run.sh` | Bir koşu: veriyi sıfırlar, k6'yı çalıştırır, tutarlılığı kontrol eder |
| `data.py` | Test hesapları, başlangıç durumu, tutarlılık kontrolü |
| `lib/` | Giriş ve token yenileme, sitedeki kullanıcı adımları |
| `scenarios/` | Senaryolar |

## Çalıştırma

Docker (en az 15 GB bellek), [k3d](https://k3d.io) 5.9 ve Python gerekir. k6 kendi Docker imajıyla çalışır. Betikler bash ile çalışır (Windows'ta Git Bash).

```sh
bash load-tests/cluster/up.sh

# Ön kontrol: 5 kullanıcı her adımı bir kez yapar
bash load-tests/run.sh 00-smoke

# Gerçekçi alışveriş: 100, 500 ya da 1000 kullanıcı
bash load-tests/run.sh 01-shopping USERS=500

k3d cluster stop diagon-load    # durdur, veri kalır
k3d cluster start diagon-load   # yeniden aç
```

Her koşunun sonucu `results/<tarih>-<senaryo>/` klasörüne yazılır. Grafana: `http://localhost:8088/grafana`. Şifreler ilk kurulumda rastgele üretilir ve `.build/` klasöründe durur; ikisi de Git dışındadır.

Koşu bütün siparişleri siler. `data.py` yanlış veritabanında çalışmamak için test kümesinin işaretini arar; içinde sipariş olan bir veritabanını da test ortamı olarak kabul etmez.
