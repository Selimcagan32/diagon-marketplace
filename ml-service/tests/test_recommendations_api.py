from uuid import uuid4

import pytest
from fakeredis import FakeAsyncRedis
from fastapi.testclient import TestClient
from redis.exceptions import ConnectionError as RedisConnectionError

from app.co_purchase import CoPurchaseCounter
from app.main import app, get_redis


@pytest.fixture
async def redis():
    client = FakeAsyncRedis(decode_responses=True)
    app.dependency_overrides[get_redis] = lambda: client
    yield client
    app.dependency_overrides.clear()
    await client.aclose()


@pytest.fixture
def api():
    # "with" kullanılmadığı için lifespan çalışmaz: testte Kafka tüketicisi başlamaz.
    return TestClient(app)


async def test_returns_most_co_purchased_first(redis, api):
    product, often, rarely = str(uuid4()), str(uuid4()), str(uuid4())
    counter = CoPurchaseCounter(redis)
    await counter.record("o-1", [product, often])
    await counter.record("o-2", [product, often, rarely])

    response = api.get(f"/recommendations/{product}")

    assert response.status_code == 200
    assert response.json() == {
        "productId": product,
        "recommendations": [{"productId": often, "score": 2}, {"productId": rarely, "score": 1}],
    }


async def test_limit_caps_the_list(redis, api):
    product = str(uuid4())
    await CoPurchaseCounter(redis).record("o-1", [product, str(uuid4()), str(uuid4()), str(uuid4())])

    response = api.get(f"/recommendations/{product}", params={"limit": 2})

    assert len(response.json()["recommendations"]) == 2


async def test_unknown_product_has_no_recommendations(redis, api):
    product = str(uuid4())

    response = api.get(f"/recommendations/{product}")

    assert response.status_code == 200
    assert response.json() == {"productId": product, "recommendations": []}


@pytest.mark.parametrize("path", ["/recommendations/urun-1", f"/recommendations/{uuid4()}?limit=0",
                                  f"/recommendations/{uuid4()}?limit=21"])
async def test_invalid_request_is_rejected(redis, api, path):
    assert api.get(path).status_code == 422


def test_redis_down_returns_503(api):
    class BrokenRedis:
        async def zrevrange(self, *args, **kwargs):
            raise RedisConnectionError("redis kapalı")

    app.dependency_overrides[get_redis] = lambda: BrokenRedis()
    try:
        response = api.get(f"/recommendations/{uuid4()}")
    finally:
        app.dependency_overrides.clear()

    assert response.status_code == 503
