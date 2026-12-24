"""
Demo alışverişleri: deneme müşterisi API üzerinden gerçek siparişler verir ve test kartıyla öder.

Siparişler sitenin normal akışından geçer (sepet, sipariş, stok rezervasyonu, ödeme, order.paid olayı);
böylece ana sayfadaki "Çok satanlar" ve ürün detayındaki "Bunu alanlar şunları da aldı" bölümleri dolar.
Veritabanına doğrudan hiçbir şey yazılmaz.

Sadece Python standart kütüphanesi kullanılır. Şifre ortam değişkeninden okunur:

    $env:DEMO_PASSWORD = "<musteri@diagon.dev şifresi>"
    python scripts/demo-orders.py
    python scripts/demo-orders.py --api-url https://<site> --keycloak-url https://<keycloak>

Backend dakikada 10 sipariş kabul eder; betik sınıra takılınca bekler ve yaklaşık 3 dakikada biter.
Betik bir kez çalıştırılır; ikinci kez çalıştırılırsa satış sayıları ikiye katlanır (sıra değişmez).
"""

import argparse
import json
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid

REALM = "diagon"
CLIENT_ID = "diagon-test"
APPROVED_CARD = "4242424242424242"

# Çok satanlar sırası: satılan adet 1'den 8'e azalır (10, 9, 8, ..., 3).
PRODUCTS = {
    "fold8": "dd6cb579-64db-565a-adde-70bfe0e838eb",  # Samsung Galaxy Z Fold8 Lavanta: 10
    "zambak": "8bf0b6e5-2ab4-5e39-829d-39dc3c15355f",  # Beyaz Zambaklar Ülkesinde: 9
    "iphone": "901e05f7-8fff-5085-a5c5-53cabd2d376c",  # Apple iPhone 18 Pro Max Burgonya: 8
    "pantolon": "09ff589a-4e6d-521b-b3e1-388c71779ac2",  # Koton Yüksek Bel Geniş Paça Pantolon: 7
    "termos": "d4cfbb58-ff5a-543a-9ba7-4ef295ea7519",  # Stanley Classic Vakumlu Termos: 6
    "omen": "d7ddd6eb-4faa-5f40-aab7-482e77631892",  # HP Omen 16 Oyun Bilgisayarı: 5
    "kosu": "08eaf27f-1994-5882-98be-bfa44a73c106",  # Proforce Optimum Koşu Bandı: 4
    "kazak": "bdc3fa46-b143-5225-8dce-b638cf7e6dad",  # Mavi Yarım Fermuarlı Lacivert Kazak: 3
}

# Her satır bir sipariş: (ürün, adet) çiftleri. Birlikte alınan ürünler öneri sayaçlarını doldurur.
ORDERS = (
    [[("pantolon", 1), ("kazak", 1)]] * 3
    + [[("termos", 1), ("kosu", 1)]] * 4
    + [[("omen", 1), ("zambak", 1)]] * 3
    + [[("iphone", 1), ("zambak", 1)]] * 3
    + [[("fold8", 1), ("termos", 1)]] * 2
    + [[("pantolon", 1), ("zambak", 1)]] * 3
    + [[("fold8", 2)]] * 4
    + [[("iphone", 2)]] * 2
    + [[("iphone", 1)]]
    + [[("omen", 2)]]
    + [[("pantolon", 1)]]
)

DEMO_ADDRESS = {
    "title": "Ev",
    "recipientName": "Demo Müşteri",
    "phone": "05000000000",
    "city": "Ankara",
    "district": "Çankaya",
    "addressLine": "Atatürk Bulvarı No: 1",
}


class Api:
    """Backend'e token'lı JSON istekleri atar; token süresi dolmadan yenilenir."""

    def __init__(self, api_url, keycloak_url, username, password):
        self.api_url = api_url.rstrip("/")
        self.token_url = f"{keycloak_url.rstrip('/')}/realms/{REALM}/protocol/openid-connect/token"
        self.username = username
        self.password = password
        self.token = None
        self.token_expires_at = 0.0

    def _login(self):
        form = urllib.parse.urlencode({
            "grant_type": "password",
            "client_id": CLIENT_ID,
            "username": self.username,
            "password": self.password,
        }).encode()
        with urllib.request.urlopen(urllib.request.Request(self.token_url, data=form)) as response:
            body = json.load(response)
        self.token = body["access_token"]
        self.token_expires_at = time.monotonic() + body["expires_in"] - 30

    def call(self, method, path, body=None, headers=None):
        """İstek sınırına takılırsa (429) sunucunun istediği kadar bekler ve aynı isteği tekrarlar."""
        while True:
            try:
                return self._send(method, path, body, headers)
            except urllib.error.HTTPError as e:
                if e.code != 429:
                    raise SystemExit(f"{method} {path} -> {e.code}: {e.read().decode(errors='replace')}") from None
                wait = int(e.headers.get("Retry-After", "60"))
                print(f"    İstek sınırı doldu, {wait} sn bekleniyor")
                time.sleep(wait)

    def _send(self, method, path, body, headers):
        if time.monotonic() >= self.token_expires_at:
            self._login()
        request = urllib.request.Request(
            self.api_url + path,
            method=method,
            data=json.dumps(body).encode() if body is not None else None,
            headers={"Authorization": f"Bearer {self.token}", "Content-Type": "application/json",
                     **(headers or {})},
        )
        with urllib.request.urlopen(request) as response:
            raw = response.read()
        return json.loads(raw)["data"] if raw else None


def address_id(api):
    """Müşterinin ilk adresi; hiç adresi yoksa demo adresi eklenir."""
    addresses = api.call("GET", "/api/v1/addresses")
    if addresses:
        return addresses[0]["id"]
    return api.call("POST", "/api/v1/addresses", DEMO_ADDRESS)["id"]


def variant_picker(api):
    """Her ürün için varyantları sırayla verir; satışlar bedenlere yayılır, tek varyantın stoğu bitmez."""
    variants = {}
    turns = {}
    for key, product_id in PRODUCTS.items():
        product = api.call("GET", f"/api/v1/products/{product_id}")
        variants[key] = [v["id"] for v in product["variants"]]
        turns[key] = 0

    def pick(key):
        options = variants[key]
        variant = options[turns[key] % len(options)]
        turns[key] += 1
        return variant

    return pick


def place_order(api, ship_to, pick, lines):
    """Sepeti boşaltır, ürünleri ekler, sipariş verir ve onaylanan test kartıyla öder."""
    api.call("DELETE", "/api/v1/cart")
    for key, quantity in lines:
        api.call("POST", "/api/v1/cart/items", {"variantId": pick(key), "quantity": quantity})
    order = api.call("POST", "/api/v1/orders", {"addressId": ship_to},
                     headers={"Idempotency-Key": str(uuid.uuid4())})
    payment = api.call("POST", f"/api/v1/orders/{order['id']}/payments", {"cardNumber": APPROVED_CARD},
                       headers={"Idempotency-Key": str(uuid.uuid4())})
    if payment["status"] != "SUCCEEDED":
        raise SystemExit(f"Ödeme başarısız: sipariş {order['id']}, sebep {payment['failureReason']}")
    return order


def main():
    parser = argparse.ArgumentParser(description="Demo alışverişleri yapar.")
    parser.add_argument("--api-url", default="http://localhost:8080")
    parser.add_argument("--keycloak-url", default="http://localhost:8081")
    parser.add_argument("--username", default="musteri@diagon.dev")
    args = parser.parse_args()

    password = os.environ.get("DEMO_PASSWORD")
    if not password:
        sys.exit("DEMO_PASSWORD ortam değişkeni boş.")

    api = Api(args.api_url, args.keycloak_url, args.username, password)
    ship_to = address_id(api)
    pick = variant_picker(api)
    for number, lines in enumerate(ORDERS, start=1):
        order = place_order(api, ship_to, pick, lines)
        items = ", ".join(f"{key} x{quantity}" for key, quantity in lines)
        print(f"{number:2}/{len(ORDERS)}  {order['totalAmount']:>12} TL  {items}")
    print("Bitti. Çok satanlar listesi önbellekten en geç 5 dakika içinde güncellenir.")


if __name__ == "__main__":
    main()
