import pytest
from fakeredis import FakeAsyncRedis, FakeServer
from redis.asyncio.client import Pipeline

from app.co_purchase import (PROCESSED_ORDER_TTL_SECONDS, CoPurchaseCounter, co_purchase_key,
                             processed_order_key)


@pytest.fixture
def server():
    return FakeServer()


@pytest.fixture
async def redis(server):
    client = FakeAsyncRedis(server=server, decode_responses=True)
    yield client
    await client.aclose()


async def test_counts_every_pair_in_both_directions(redis):
    counter = CoPurchaseCounter(redis)

    await counter.record("o-1", ["a", "b", "c"])

    assert await redis.zrange(co_purchase_key("a"), 0, -1, withscores=True) == [("b", 1.0), ("c", 1.0)]
    assert await redis.zrange(co_purchase_key("b"), 0, -1, withscores=True) == [("a", 1.0), ("c", 1.0)]
    assert await redis.zrange(co_purchase_key("c"), 0, -1, withscores=True) == [("a", 1.0), ("b", 1.0)]


async def test_counts_accumulate_across_orders(redis):
    counter = CoPurchaseCounter(redis)

    await counter.record("o-1", ["a", "b"])
    await counter.record("o-2", ["a", "b"])
    await counter.record("o-3", ["a", "c"])

    assert await redis.zscore(co_purchase_key("a"), "b") == 2
    assert await redis.zscore(co_purchase_key("a"), "c") == 1


async def test_same_product_twice_in_one_order_counts_once(redis):
    counter = CoPurchaseCounter(redis)

    # Aynı ürünün iki varyantı: ürün kimliği iki kez gelir.
    await counter.record("o-1", ["a", "a", "b"])

    assert await redis.zscore(co_purchase_key("a"), "b") == 1
    assert await redis.zscore(co_purchase_key("a"), "a") is None


async def test_single_product_order_writes_no_pairs(redis):
    counter = CoPurchaseCounter(redis)

    await counter.record("o-1", ["a"])
    await counter.record("o-2", ["a", "a"])

    assert await redis.keys(co_purchase_key("*")) == []


async def test_same_order_is_counted_once(redis):
    counter = CoPurchaseCounter(redis)

    assert await counter.record("o-1", ["a", "b"]) is True
    assert await counter.record("o-1", ["a", "b"]) is False

    assert await redis.zscore(co_purchase_key("a"), "b") == 1
    assert await redis.zscore(co_purchase_key("b"), "a") == 1


async def test_processed_order_marker_expires(redis):
    counter = CoPurchaseCounter(redis)

    await counter.record("o-1", ["a", "b"])

    ttl = await redis.ttl(processed_order_key("o-1"))
    assert PROCESSED_ORDER_TTL_SECONDS - 5 < ttl <= PROCESSED_ORDER_TTL_SECONDS


async def test_order_counted_by_another_consumer_in_between_is_not_counted_again(server, monkeypatch):
    # Yarış durumu: birinci tüketici "sayılmamış" gördükten sonra, yazmadan önce ikinci tüketici
    # aynı siparişi sayar. WATCH birincinin yazmasını iptal eder, tekrar bakınca işareti görür.
    first = FakeAsyncRedis(server=server, decode_responses=True)
    second = FakeAsyncRedis(server=server, decode_responses=True)
    original_exists = Pipeline.exists
    second_result = []
    interleaved = False

    async def exists_then_other_consumer_counts(self, *names):
        nonlocal interleaved
        result = await original_exists(self, *names)
        if not interleaved:
            interleaved = True
            second_result.append(await CoPurchaseCounter(second).record("o-1", ["a", "b"]))
        return result

    monkeypatch.setattr(Pipeline, "exists", exists_then_other_consumer_counts)

    first_result = await CoPurchaseCounter(first).record("o-1", ["a", "b"])

    assert second_result == [True]
    assert first_result is False
    assert await first.zscore(co_purchase_key("a"), "b") == 1
    await first.aclose()
    await second.aclose()
