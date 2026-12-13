import asyncio
import logging
from contextlib import asynccontextmanager
from typing import Annotated
from uuid import UUID

from fastapi import Depends, FastAPI, Query, Request
from fastapi.responses import JSONResponse
from pydantic import BaseModel
from redis.asyncio import Redis
from redis.exceptions import RedisError

from app.co_purchase import CoPurchaseCounter, top_co_purchased
from app.config import Settings
from app.consumer import consume

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s - %(message)s")
log = logging.getLogger(__name__)


@asynccontextmanager
async def lifespan(app: FastAPI):
    settings = Settings()
    redis = Redis(host=settings.redis_host, port=settings.redis_port, decode_responses=True,
                  socket_timeout=2, socket_connect_timeout=2)
    app.state.redis = redis
    # Tüketici arka planda çalışır; Kafka kapalıyken de servis açılır ve bağlanmayı dener.
    consumer_task = asyncio.create_task(consume(settings, CoPurchaseCounter(redis)))
    yield
    consumer_task.cancel()
    try:
        await consumer_task
    except asyncio.CancelledError:
        pass
    await redis.aclose()


app = FastAPI(title="Diagon ml-service", lifespan=lifespan)


def get_redis(request: Request) -> Redis:
    return request.app.state.redis


class Recommendation(BaseModel):
    productId: str
    score: int


class RecommendationsResponse(BaseModel):
    productId: str
    recommendations: list[Recommendation]


@app.exception_handler(RedisError)
async def redis_unavailable(request: Request, exc: RedisError) -> JSONResponse:
    # Redis'e ulaşılamıyorsa 503: çağıran taraf (backend) bunu geçici hata sayar.
    log.warning("Redis'e ulaşılamadı: %s", exc)
    return JSONResponse(status_code=503, content={"detail": "Öneri deposuna ulaşılamadı"})


@app.get("/health")
async def health() -> dict[str, str]:
    return {"status": "UP"}


@app.get("/recommendations/{product_id}")
async def recommendations(product_id: UUID, redis: Annotated[Redis, Depends(get_redis)],
                          limit: Annotated[int, Query(ge=1, le=20)] = 4) -> RecommendationsResponse:
    """Bu ürünü alanların en çok birlikte aldığı ürünler. Ürün kimliği UUID değilse 422."""
    top = await top_co_purchased(redis, str(product_id), limit)
    return RecommendationsResponse(
        productId=str(product_id),
        recommendations=[Recommendation(productId=other, score=score) for other, score in top])
