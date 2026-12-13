import asyncio
import json
import logging

from aiokafka import AIOKafkaConsumer

from app.co_purchase import CoPurchaseCounter
from app.config import Settings

log = logging.getLogger(__name__)

MIN_BACKOFF_SECONDS = 1
MAX_BACKOFF_SECONDS = 30


def parse_event(raw: bytes) -> tuple[str, list[str]]:
    """order.paid gövdesinden sipariş kimliği ve kalemlerin ürün kimlikleri. Bozuk JSON ya da eksik alan ValueError verir."""
    try:
        event = json.loads(raw)
        return event["orderId"], [item["productId"] for item in event["items"]]
    except (json.JSONDecodeError, UnicodeDecodeError, KeyError, TypeError) as e:
        raise ValueError(f"order.paid gövdesi okunamadı: {e}") from e


async def handle(raw: bytes, counter: CoPurchaseCounter) -> None:
    """Bir olayı işler. Redis hatasında 1 sn'den 30 sn'ye artan beklemeyle başarana kadar tekrar dener."""
    try:
        order_id, product_ids = parse_event(raw)
    except ValueError:
        # Bozuk mesaj tekrar denense de düzelmez; atlanır.
        log.warning("Bozuk order.paid mesajı atlandı", exc_info=True)
        return
    backoff = MIN_BACKOFF_SECONDS
    while True:
        try:
            if not await counter.record(order_id, product_ids):
                log.info("Sipariş %s daha önce sayılmış, tekrar gelen olay atlandı", order_id)
            return
        except Exception:
            log.warning("Redis'e yazılamadı, %s sn sonra tekrar denenecek", backoff, exc_info=True)
            await asyncio.sleep(backoff)
            backoff = min(backoff * 2, MAX_BACKOFF_SECONDS)


async def consume(settings: Settings, counter: CoPurchaseCounter) -> None:
    """order.paid konusunu okur. Offset, mesaj işlendikten sonra elle kaydedilir (en az bir kez)."""
    backoff = MIN_BACKOFF_SECONDS
    while True:
        consumer = AIOKafkaConsumer(
            settings.order_paid_topic,
            bootstrap_servers=settings.kafka_bootstrap_servers,
            group_id=settings.consumer_group,
            # Grup ilk kez açılınca konu baştan okunur; geçmiş siparişler de sayılır.
            auto_offset_reset="earliest",
            enable_auto_commit=False,
        )
        try:
            await consumer.start()
            log.info("Kafka'ya bağlanıldı, %s dinleniyor", settings.order_paid_topic)
            backoff = MIN_BACKOFF_SECONDS
            async for message in consumer:
                await handle(message.value, counter)
                await consumer.commit()
        except asyncio.CancelledError:
            raise
        except Exception:
            log.warning("Kafka tüketicisi durdu, %s sn sonra yeniden bağlanılacak", backoff, exc_info=True)
            await asyncio.sleep(backoff)
            backoff = min(backoff * 2, MAX_BACKOFF_SECONDS)
        finally:
            await consumer.stop()
