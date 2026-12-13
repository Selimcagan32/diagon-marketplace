import json

import pytest

from app import consumer
from app.consumer import handle, product_ids_of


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
        self.calls: list[list[str]] = []
        self._failures = failures

    async def record(self, product_ids: list[str]) -> None:
        if self._failures > 0:
            self._failures -= 1
            raise ConnectionError("redis kapalı")
        self.calls.append(product_ids)


def test_reads_product_ids_from_event():
    assert product_ids_of(paid_event("a", "b")) == ["a", "b"]


@pytest.mark.parametrize("raw", [b"{bozuk", b'{"orderId": "o-1"}', b'{"items": [{"variantId": "v"}]}', b"\xff"])
def test_invalid_body_raises_value_error(raw):
    with pytest.raises(ValueError):
        product_ids_of(raw)


async def test_handle_records_products():
    counter = RecordingCounter()

    await handle(paid_event("a", "b"), counter)

    assert counter.calls == [["a", "b"]]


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

    assert counter.calls == [["a", "b"]]
    assert waits == [1, 2, 4]
