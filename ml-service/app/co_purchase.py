from redis.asyncio import Redis
from redis.exceptions import WatchError

KEY_PREFIX = "copurchase:"
PROCESSED_ORDER_PREFIX = "processed-order:"

# İşlenen sipariş kimliği 30 gün saklanır. Kafka olayları 7 gün tuttuğu için (retention.ms)
# tekrar gelebilecek her olay bu süre içindedir.
PROCESSED_ORDER_TTL_SECONDS = 30 * 24 * 60 * 60


def co_purchase_key(product_id: str) -> str:
    """Bir ürünle birlikte alınan ürünlerin sayıldığı sorted set: üye ürün kimliği, skor birlikte alınma sayısı."""
    return KEY_PREFIX + product_id


def processed_order_key(order_id: str) -> str:
    return PROCESSED_ORDER_PREFIX + order_id


async def top_co_purchased(redis: Redis, product_id: str, limit: int) -> list[tuple[str, int]]:
    """Ürünle en çok birlikte alınan ürünler, çoktan aza. Hiç sayılmamışsa boş liste."""
    members = await redis.zrevrange(co_purchase_key(product_id), 0, limit - 1, withscores=True)
    return [(member, int(score)) for member, score in members]


class CoPurchaseCounter:
    """Ödenmiş bir siparişteki her ürün çifti için "birlikte alındı" sayacını artırır; her sipariş bir kez sayılır."""

    def __init__(self, redis: Redis):
        self._redis = redis

    async def record(self, order_id: str, product_ids: list[str]) -> bool:
        """Siparişi sayar. Sipariş daha önce sayılmışsa hiçbir şey yazmaz ve False döner."""
        # Aynı ürünün birden fazla varyantı ya da adedi tek sayılır; sipariş başına çift başına +1.
        products = sorted(set(product_ids))
        marker = processed_order_key(order_id)
        async with self._redis.pipeline(transaction=True) as pipe:
            while True:
                try:
                    # WATCH: işaret kontrolle yazma arasında başka biri tarafından konursa EXEC iptal olur.
                    await pipe.watch(marker)
                    if await pipe.exists(marker):
                        return False
                    # İşaret ve sayaçlar tek MULTI/EXEC içinde yazılır: ya hepsi ya hiçbiri.
                    pipe.multi()
                    pipe.set(marker, 1, ex=PROCESSED_ORDER_TTL_SECONDS)
                    for product in products:
                        for other in products:
                            if other != product:
                                pipe.zincrby(co_purchase_key(product), 1, other)
                    await pipe.execute()
                    return True
                except WatchError:
                    # Aynı sipariş aynı anda başka bir tüketicide işlendi; baştan bakılır, işaret artık vardır.
                    continue
