"""
Yük testinin verisi: test kullanıcıları, başlangıç durumu ve koşu sonrası tutarlılık kontrolü.

    python load-tests/data.py users     # test hesaplarını ve adreslerini açar (bir kez)
    python load-tests/data.py reset     # her koşudan önce: siparişleri siler, stoğu doldurur
    python load-tests/data.py check     # her koşudan sonra: para ve stok kuralları

Sadece test ortamında çalışır. "users" komutu, içinde sipariş olan bir veritabanını test ortamı olarak
kabul etmez; "reset" de önce "users" çalışmamışsa durur. Geliştirme verisi yanlışlıkla silinmez.

Sadece Python standart kütüphanesi kullanılır. Şifreler ortam değişkeninden okunur:
LOAD_PASSWORD (test hesaplarının ortak şifresi), KEYCLOAK_ADMIN_PASSWORD (sadece "users" için).
"""

import argparse
import json
import os
import re
import shlex
import subprocess
import sys
import time
import urllib.parse
import urllib.request
import uuid
from concurrent.futures import ThreadPoolExecutor

REALM = "diagon"
NAMESPACE = uuid.UUID("6f0c2f0e-5b0f-4a57-9a86-0d6f3c1f7a10")
BATCH = 50
KUBECTL = "kubectl --context k3d-diagon-load -n diagon exec -i"

PAID = "('PAID', 'PREPARING', 'SHIPPED', 'DELIVERED')"

# Her sorgu kuralı bozan satır sayısını döner; hepsi 0 olmalı.
CHECKS = {
    "Satılan adet stoktan düşen adede eşit": """
        SELECT count(*) FROM load_test.baseline b
        JOIN stock.stocks s USING (variant_id)
        LEFT JOIN (SELECT i.variant_id, sum(i.quantity) AS sold
                   FROM orders.order_items i
                   JOIN orders.sub_orders so ON so.id = i.sub_order_id
                   JOIN orders.orders o ON o.id = so.order_id
                   WHERE o.status IN """ + PAID + """ GROUP BY i.variant_id) x USING (variant_id)
        WHERE b.quantity - s.quantity <> coalesce(x.sold, 0)""",
    "Ayrılan stok bekleyen siparişlere eşit": """
        SELECT count(*) FROM stock.stocks s
        LEFT JOIN (SELECT i.variant_id, sum(i.quantity) AS waiting
                   FROM orders.order_items i
                   JOIN orders.sub_orders so ON so.id = i.sub_order_id
                   JOIN orders.orders o ON o.id = so.order_id
                   WHERE o.status = 'CREATED' GROUP BY i.variant_id) x USING (variant_id)
        WHERE s.reserved <> coalesce(x.waiting, 0)""",
    "Siparişte en fazla bir başarılı ödeme": """
        SELECT count(*) FROM (SELECT order_id FROM payment.payments WHERE status = 'SUCCEEDED'
                              GROUP BY order_id HAVING count(*) > 1) x""",
    "Ödenmiş siparişin tutarı ödemeyle aynı": """
        SELECT count(*) FROM orders.orders o
        LEFT JOIN payment.payments p ON p.order_id = o.id AND p.status = 'SUCCEEDED'
        WHERE o.status IN """ + PAID + """ AND p.amount IS DISTINCT FROM o.total_amount""",
    "Ödenmemiş ya da iptal siparişte başarılı ödeme yok": """
        SELECT count(*) FROM orders.orders o
        JOIN payment.payments p ON p.order_id = o.id AND p.status = 'SUCCEEDED'
        WHERE o.status IN ('CREATED', 'CANCELLED')""",
    "Sipariş toplamı alt siparişlere eşit": """
        SELECT count(*) FROM orders.orders o
        WHERE o.total_amount IS DISTINCT FROM
              (SELECT sum(subtotal) FROM orders.sub_orders WHERE order_id = o.id)""",
    "Alt sipariş toplamı kalemlere eşit": """
        SELECT count(*) FROM orders.sub_orders so
        WHERE so.subtotal IS DISTINCT FROM
              (SELECT sum(unit_price * quantity) FROM orders.order_items WHERE sub_order_id = so.id)""",
    "Komisyon doğru": """
        SELECT count(*) FROM orders.sub_orders
        WHERE commission_amount <> round(subtotal * commission_rate, 2)
           OR seller_payout <> subtotal - commission_amount""",
    "Her siparişin olayları tam ve tek": """
        SELECT count(*) FROM orders.orders o
        LEFT JOIN (SELECT message_key,
                          count(*) FILTER (WHERE topic = 'order.created') AS created,
                          count(*) FILTER (WHERE topic = 'order.paid') AS paid,
                          count(*) FILTER (WHERE topic = 'order.cancelled') AS cancelled
                   FROM outbox.events GROUP BY message_key) e ON e.message_key = o.id::text
        WHERE coalesce(e.created, 0) <> 1
           OR coalesce(e.paid, 0) <> (o.status IN """ + PAID + """)::int
           OR coalesce(e.cancelled, 0) <> (o.status = 'CANCELLED')::int""",
    "Gönderilmemiş olay yok": "SELECT count(*) FROM outbox.events WHERE published_at IS NULL",
    "Askıda ödeme yok": """
        SELECT (SELECT count(*) FROM payment.payments WHERE status = 'PENDING')
             + (SELECT count(*) FROM orders.orders WHERE payment_in_progress)""",
}

# Ürün kaydı değişmediği için ürün olayları da silinir; hepsi zaten gönderilmiştir.
RESET_SQL = """
DO $$ BEGIN
    IF to_regclass('load_test.baseline') IS NULL THEN
        RAISE EXCEPTION 'Burası test ortamı değil: önce "users" komutu çalışmalı';
    END IF;
END $$;
BEGIN;
TRUNCATE orders.order_items, orders.sub_orders, orders.orders, payment.payments,
         stock.stock_reservations, outbox.events;
UPDATE stock.stocks SET quantity = %(stock)d, reserved = 0, updated_at = now();
TRUNCATE load_test.baseline;
INSERT INTO load_test.baseline SELECT variant_id, quantity FROM stock.stocks;
COMMIT;
"""

MARK_SQL = """
DO $$ BEGIN
    IF to_regclass('load_test.baseline') IS NULL THEN
        IF EXISTS (SELECT 1 FROM orders.orders) THEN
            RAISE EXCEPTION 'Veritabanında sipariş var, test ortamı olarak kullanılamaz';
        END IF;
        CREATE SCHEMA load_test;
        CREATE TABLE load_test.baseline (variant_id UUID PRIMARY KEY, quantity INT NOT NULL);
    END IF;
END $$;
"""


def email(number):
    return f"yuk-{number:04d}@diagon.test"


def user_id(number):
    return uuid.uuid5(NAMESPACE, email(number))


def run(command, stdin=None):
    result = subprocess.run(shlex.split(command), input=stdin, capture_output=True, text=True, encoding="utf-8")
    if result.returncode != 0:
        sys.exit(f"Komut başarısız: {command}\n{result.stderr.strip()}")
    return result.stdout.strip()


def sql(args, text):
    return run(f"{args.psql} -v ON_ERROR_STOP=1 -qAt", text)


def secret(name):
    value = os.environ.get(name)
    if not value:
        sys.exit(f"{name} ortam değişkeni boş")
    return value


def call(url, token=None, form=None, body=None):
    headers = {"Authorization": f"Bearer {token}"} if token else {}
    data = None
    if form is not None:
        data = urllib.parse.urlencode(form).encode()
    elif body is not None:
        data = json.dumps(body).encode()
        headers["Content-Type"] = "application/json"
    with urllib.request.urlopen(urllib.request.Request(url, data=data, headers=headers), timeout=180) as response:
        return json.load(response)


def create_users(args):
    password = secret("LOAD_PASSWORD")
    admin_password = secret("KEYCLOAK_ADMIN_PASSWORD")
    sql(args, MARK_SQL)
    base = args.keycloak_url.rstrip("/")

    def import_batch(start):
        numbers = range(start, min(start + BATCH, args.count + 1))
        # Yönetici token'ı kısa ömürlüdür; her parti kendi token'ını alır.
        token = call(f"{base}/realms/master/protocol/openid-connect/token", form={
            "grant_type": "password", "client_id": "admin-cli",
            "username": args.keycloak_admin, "password": admin_password})["access_token"]
        users = [{
            "id": str(user_id(n)), "username": email(n), "email": email(n), "emailVerified": True,
            "enabled": True, "firstName": "Yük", "lastName": f"Test {n}",
            "realmRoles": [f"default-roles-{REALM}"],
            "credentials": [{"type": "password", "value": password, "temporary": False}],
        } for n in numbers]
        result = call(f"{base}/admin/realms/{REALM}/partialImport", token=token,
                      body={"ifResourceExists": "SKIP", "users": users})
        return result["added"]

    # Şifre özetleme işlemciyi yorar; partiler dörder dörder gider.
    with ThreadPoolExecutor(4) as pool:
        added = sum(pool.map(import_batch, range(1, args.count + 1, BATCH)))

    rows = ",\n".join(
        f"('{uuid.uuid5(NAMESPACE, 'adres-' + email(n))}', '{user_id(n)}', 'Ev', 'Yük Test', '05000000000', "
        f"'Ankara', 'Çankaya', 'Atatürk Bulvarı No: {n}', now(), now())" for n in range(1, args.count + 1))
    sql(args, "INSERT INTO identity.addresses (id, user_id, title, recipient_name, phone, city, district, "
              f"address_line, created_at, updated_at) VALUES\n{rows}\nON CONFLICT (id) DO NOTHING;")
    print(f"{args.count} test hesabı hazır ({added} yeni)")


def reset(args):
    sql(args, RESET_SQL % {"stock": args.stock})
    # Sepetler, istek sayaçları, ürün önbelleği ve öneri sayaçları.
    run(f"{args.redis} FLUSHDB")
    print(f"Başlangıç durumu hazır: sipariş yok, her varyantta {args.stock} stok")


def check(args):
    # Son olayların Kafka'ya gitmesi ve belirsiz ödemelerin sonuçlanması için beklenir.
    deadline = time.monotonic() + args.wait
    waiting = f"SELECT ({CHECKS['Gönderilmemiş olay yok']}) + ({CHECKS['Askıda ödeme yok']})"
    while int(sql(args, waiting)) > 0 and time.monotonic() < deadline:
        time.sleep(2)

    failed = 0
    # Tek sorguda: bütün kurallar aynı ana ait veriye bakar.
    counts = sql(args, "SELECT " + ", ".join(f"({query})" for query in CHECKS.values())).split("|")
    for name, violations in zip(CHECKS, map(int, counts), strict=True):
        failed += violations > 0
        print(f"[{'TAMAM' if violations == 0 else 'HATA '}] {name}" + (f": {violations} ihlal" if violations else ""))

    if args.paid_file:
        with open(args.paid_file, encoding="utf-8") as file:
            paid = set(re.findall(r"PAID ([0-9a-f-]{36})", file.read()))
        if not paid:
            sys.exit(f"{args.paid_file} dosyasında ödenmiş sipariş yok; yanlış dosya olabilir")
        stored = set(sql(args, f"SELECT id FROM orders.orders WHERE status IN {PAID}").split())
        missing = paid - stored
        failed += bool(missing)
        print(f"[{'HATA ' if missing else 'TAMAM'}] k6'nın ödenmiş gördüğü {len(paid)} sipariş veritabanında da ödenmiş"
              + (f": {len(missing)} eksik" if missing else ""))

    totals = sql(args, "SELECT status, count(*) FROM orders.orders GROUP BY status ORDER BY status")
    print("Siparişler: " + (", ".join(totals.replace("|", " ").splitlines()) or "yok"))
    if failed:
        sys.exit(f"Koşu başarısız: {failed} kural bozuldu")


def main():
    parser = argparse.ArgumentParser(description="Yük testi verisi")
    parser.add_argument("--psql", default=f"{KUBECTL} postgres-0 -- psql -U postgres -d diagon",
                        help="test veritabanına bağlanan psql komutu")
    parser.add_argument("--redis", default=f"{KUBECTL} deploy/redis -- redis-cli", help="redis-cli komutu")
    commands = parser.add_subparsers(dest="command", required=True)
    users = commands.add_parser("users")
    users.add_argument("--count", type=int, default=1000)
    users.add_argument("--keycloak-url", required=True)
    users.add_argument("--keycloak-admin", default="admin")
    users.set_defaults(run=create_users)
    start = commands.add_parser("reset")
    start.add_argument("--stock", type=int, default=100_000, help="varyant başına stok")
    start.set_defaults(run=reset)
    verify = commands.add_parser("check")
    verify.add_argument("--paid-file", help="k6'nın --console-output dosyası")
    verify.add_argument("--wait", type=int, default=90, help="olayların bitmesi için en fazla bekleme (sn)")
    verify.set_defaults(run=check)
    args = parser.parse_args()
    args.run(args)


if __name__ == "__main__":
    for stream in (sys.stdout, sys.stderr):
        stream.reconfigure(encoding="utf-8")
    main()
