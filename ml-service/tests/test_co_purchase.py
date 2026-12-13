import pytest
from fakeredis import FakeAsyncRedis

from app.co_purchase import CoPurchaseCounter, co_purchase_key


@pytest.fixture
async def redis():
    client = FakeAsyncRedis(decode_responses=True)
    yield client
    await client.aclose()


async def test_counts_every_pair_in_both_directions(redis):
    counter = CoPurchaseCounter(redis)

    await counter.record(["a", "b", "c"])

    assert await redis.zrange(co_purchase_key("a"), 0, -1, withscores=True) == [("b", 1.0), ("c", 1.0)]
    assert await redis.zrange(co_purchase_key("b"), 0, -1, withscores=True) == [("a", 1.0), ("c", 1.0)]
    assert await redis.zrange(co_purchase_key("c"), 0, -1, withscores=True) == [("a", 1.0), ("b", 1.0)]


async def test_counts_accumulate_across_orders(redis):
    counter = CoPurchaseCounter(redis)

    await counter.record(["a", "b"])
    await counter.record(["a", "b"])
    await counter.record(["a", "c"])

    assert await redis.zscore(co_purchase_key("a"), "b") == 2
    assert await redis.zscore(co_purchase_key("a"), "c") == 1


async def test_same_product_twice_in_one_order_counts_once(redis):
    counter = CoPurchaseCounter(redis)

    # Aynı ürünün iki varyantı: ürün kimliği iki kez gelir.
    await counter.record(["a", "a", "b"])

    assert await redis.zscore(co_purchase_key("a"), "b") == 1
    assert await redis.zscore(co_purchase_key("a"), "a") is None


async def test_single_product_order_writes_nothing(redis):
    counter = CoPurchaseCounter(redis)

    await counter.record(["a"])
    await counter.record(["a", "a"])

    assert await redis.keys("*") == []
