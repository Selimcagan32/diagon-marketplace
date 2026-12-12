package com.selimcagan.logconsumer;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;

/**
 * Backend loglarını Kafka'dan parti parti okur (batch listener): tek tek değil, bir poll'da gelen
 * satırların hepsi (en fazla 500) tek çağrıda gelir ve OpenSearch'e tek istekle yazılır.
 *
 * Offset, metot hatasız dönünce kaydedilir. OpenSearch'e yazılamazsa metot hata fırlatır, offset
 * ilerlemez ve parti tekrar denenir (KafkaConsumerConfig): en az bir kez teslim. Aynı satırın ikinci
 * kez yazılması zararsızdır, çünkü belge kimliği satırın Kafka'daki yeridir (LogIndexer).
 */
@Component
public class LogListener {

    private static final Logger log = LoggerFactory.getLogger(LogListener.class);

    private final LogIndexer indexer;

    public LogListener(LogIndexer indexer) {
        this.indexer = indexer;
    }

    @KafkaListener(topics = "${log-consumer.topic}", batch = "true")
    public void onLogs(List<ConsumerRecord<String, String>> records) throws IOException {
        int written = indexer.index(records);
        log.debug("{} log satırından {} tanesi OpenSearch'e yazıldı", records.size(), written);
    }
}
