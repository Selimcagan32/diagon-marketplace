import asyncio
import logging
from contextlib import asynccontextmanager

from fastapi import FastAPI
from redis.asyncio import Redis

from app.co_purchase import CoPurchaseCounter
from app.config import Settings
from app.consumer import consume

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s - %(message)s")


@asynccontextmanager
async def lifespan(app: FastAPI):
    settings = Settings()
    redis = Redis(host=settings.redis_host, port=settings.redis_port, decode_responses=True,
                  socket_timeout=2, socket_connect_timeout=2)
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


@app.get("/health")
async def health() -> dict[str, str]:
    return {"status": "UP"}
