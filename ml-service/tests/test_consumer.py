import json

import pytest

from app import consumer
from app.consumer import handle, parse_event


def paid_event(*product_ids: str) -> bytes:
    return json.dumps({
        "orderId": "o-1",
        "customerId": "c-1",
        "totalAmount": 100.00,
        "items": [{"productId": p, "variantId": "v-" + p, "sellerId": "s-1", "quantity": 1, "unitPrice": 50.00}
                  for p in product_ids],
        "occurredAt": "2026-12-13T10:00:00Z",
    }).encode()


class RecordingCounter:
    def __init__(self, failures: int = 0):
        self.calls: list[tuple[str, list[str]]] = []
        self._failures = failures

    async def record(self, order_id: str, product_ids: list[str]) -> bool:
        if self._failures > 0:
            self._failures -= 1
            raise ConnectionError("redis kapalı")
        self.calls.append((order_id, product_ids))
        return True


def test_reads_order_id_and_product_ids_from_event():
    assert parse_event(paid_event("a", "b")) == ("o-1", ["a", "b"])


@pytest.mark.parametrize("raw", [b"{bozuk", b'{"orderId": "o-1"}', b'{"items": []}',
                                 b'{"orderId": "o-1", "items": [{"variantId": "v"}]}', b"\xff"])
def test_invalid_body_raises_value_error(raw):
    with pytest.raises(ValueError):
        parse_event(raw)


async def test_handle_records_products():
    counter = RecordingCounter()

    await handle(paid_event("a", "b"), counter)

    assert counter.calls == [("o-1", ["a", "b"])]


async def test_handle_skips_broken_message():
    counter = RecordingCounter()

    await handle(b"{bozuk", counter)

    assert counter.calls == []


async def test_handle_retries_until_redis_succeeds(monkeypatch):
    waits: list[float] = []

    async def fake_sleep(seconds):
        waits.append(seconds)

    monkeypatch.setattr(consumer.asyncio, "sleep", fake_sleep)
    counter = RecordingCounter(failures=3)

    await handle(paid_event("a", "b"), counter)

    assert counter.calls == [("o-1", ["a", "b"])]
    assert waits == [1, 2, 4]
