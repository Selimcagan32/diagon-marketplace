from redis.asyncio import Redis

KEY_PREFIX = "copurchase:"


def co_purchase_key(product_id: str) -> str:
    """Bir ürünle birlikte alınan ürünlerin sayıldığı sorted set: üye ürün kimliği, skor birlikte alınma sayısı."""
    return KEY_PREFIX + product_id


class CoPurchaseCounter:
    """Ödenmiş bir siparişteki her ürün çifti için "birlikte alındı" sayacını artırır."""

    def __init__(self, redis: Redis):
        self._redis = redis

    async def record(self, product_ids: list[str]) -> None:
        # Aynı ürünün birden fazla varyantı ya da adedi tek sayılır; sipariş başına çift başına +1.
        products = sorted(set(product_ids))
        if len(products) < 2:
            return
        # Çiftler tek MULTI/EXEC içinde yazılır: ya hepsi artar ya hiçbiri.
        async with self._redis.pipeline(transaction=True) as pipe:
            for product in products:
                for other in products:
                    if other != product:
                        pipe.zincrby(co_purchase_key(product), 1, other)
            await pipe.execute()
