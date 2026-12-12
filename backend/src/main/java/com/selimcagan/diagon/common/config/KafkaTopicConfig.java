package com.selimcagan.diagon.common.config;

import com.selimcagan.diagon.common.logging.KafkaLogAppender;
import com.selimcagan.diagon.common.outbox.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

/**
 * Kafka konuları uygulama açılırken oluşturulur; konu zaten varsa dokunulmaz.
 *
 * Her konu 3 bölümlüdür (partition): aynı anahtarlı mesajlar (örneğin aynı siparişin olayları)
 * hep aynı bölüme düşer ve sırası korunur; farklı anahtarlar bölümlere dağılır ve paralel okunabilir.
 * Tek broker olduğu için kopya sayısı 1'dir.
 */
@Configuration
public class KafkaTopicConfig {

    private static final int PARTITIONS = 3;
    private static final int REPLICAS = 1;

    @Bean
    public KafkaAdmin.NewTopics diagonTopics() {
        return new KafkaAdmin.NewTopics(
                topic(Topics.ORDER_CREATED),
                topic(Topics.ORDER_PAID),
                topic(Topics.ORDER_CANCELLED),
                topic(Topics.PRODUCT_CHANGED),
                // Backend logları (KafkaLogAppender). Appender ilk logda konuyu Kafka'ya açtırmış olabilir;
                // o durumda bölüm sayısı burada 3'e çıkarılır.
                topic(KafkaLogAppender.DEFAULT_TOPIC));
    }

    private static NewTopic topic(String name) {
        return TopicBuilder.name(name).partitions(PARTITIONS).replicas(REPLICAS).build();
    }
}
