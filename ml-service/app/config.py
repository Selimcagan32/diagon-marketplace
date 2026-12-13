from pydantic_settings import BaseSettings


class Settings(BaseSettings):
    """Ayarlar ortam değişkenlerinden okunur (KAFKA_BOOTSTRAP_SERVERS, REDIS_HOST, REDIS_PORT)."""

    kafka_bootstrap_servers: str = "localhost:9092"
    order_paid_topic: str = "order.paid"
    consumer_group: str = "ml-service"
    redis_host: str = "localhost"
    redis_port: int = 6379
