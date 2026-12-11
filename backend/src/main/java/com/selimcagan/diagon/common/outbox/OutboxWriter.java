package com.selimcagan.diagon.common.outbox;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Modüllerin olay yazdığı tek yer. Olay Kafka'ya doğrudan gönderilmez, outbox tablosuna yazılır.
 *
 * MANDATORY: çağıranın transaction'ı yoksa hata fırlatır. Olay her zaman onu doğuran değişiklikle
 * (sipariş, ödeme, ürün) aynı transaction'da yazılmalıdır; değişiklik geri alınırsa olay da geri alınır,
 * değişiklik kalırsa olay da kalır. "Veritabanı yazıldı ama olay kayboldu" durumu oluşmaz.
 */
@Component
public class OutboxWriter {

    private final OutboxEventRepository repository;
    private final JsonMapper jsonMapper;

    public OutboxWriter(OutboxEventRepository repository, JsonMapper jsonMapper) {
        this.repository = repository;
        this.jsonMapper = jsonMapper;
    }

    /**
     * Olayı outbox'a ekler.
     *
     * @param topic   Kafka konusu (örneğin "order.created")
     * @param key     mesaj anahtarı; aynı anahtarlı olaylar Kafka'da sırasını korur (örneğin sipariş kimliği)
     * @param payload olayın gövdesi; JSON'a çevrilir
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void append(String topic, String key, Object payload) {
        repository.save(new OutboxEvent(topic, key, jsonMapper.writeValueAsString(payload)));
    }
}
