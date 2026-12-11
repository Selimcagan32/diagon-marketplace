package com.selimcagan.diagon.common.outbox;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Outbox tablosundaki gönderilmemiş olayları Kafka'ya iletir.
 *
 * Olay önce siparişle aynı transaction'da outbox'a yazılır, bu görev onu ayrıca Kafka'ya taşır.
 * Kafka kapalıysa olay kaybolmaz: tabloda bekler ve Kafka açılınca gönderilir.
 *
 * En az bir kez teslim (at-least-once): olay Kafka'ya gidip published_at yazılamadan uygulama
 * çökerse aynı olay bir kez daha gönderilir. Tüketiciler bu yüzden tekrar gelen olayı
 * (eventId başlığıyla ya da kayıt kimliğiyle) tanımalıdır.
 *
 * Sıra: olaylar oluşma sırasıyla tek tek gönderilir; biri gönderilemezse tur orada durur.
 * Böylece aynı siparişin "paid" olayı "created" olayından önce gitmez.
 */
@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    /** Bir turda en fazla bu kadar olay gönderilir; kalanlar sonraki tura kalır. */
    static final int BATCH_SIZE = 100;

    /** Kafka mesajına eklenen başlık: outbox satırının kimliği. */
    public static final String EVENT_ID_HEADER = "eventId";

    /** Kafka bu sürede onay vermezse gönderim başarısız sayılır. */
    private static final long SEND_TIMEOUT_SECONDS = 10;

    private static final int MAX_ERROR_LENGTH = 500;

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public OutboxPublisher(OutboxEventRepository repository, KafkaTemplate<String, String> kafkaTemplate) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * Önceki tur bittikten kısa süre sonra tekrar çalışır (aralık diagon.outbox.publish-interval).
     * ShedLock ile aynı anda tek kopya çalıştırır; iki kopya aynı olayı birlikte göndermez.
     */
    @Scheduled(fixedDelayString = "${diagon.outbox.publish-interval:PT1S}",
            initialDelayString = "${diagon.outbox.publish-interval:PT1S}")
    @SchedulerLock(name = "outboxPublisher", lockAtMostFor = "PT5M")
    public void run() {
        int sent = publishPending();
        if (sent > 0) {
            log.info("Outbox: {} olay Kafka'ya gönderildi", sent);
        }
    }

    /** Gönderilmemiş olayları sırayla gönderir ve gönderilen olay sayısını döner. */
    int publishPending() {
        List<OutboxEvent> events = repository.findUnpublished(PageRequest.of(0, BATCH_SIZE));
        int sent = 0;
        for (OutboxEvent event : events) {
            if (!publish(event)) {
                break;
            }
            sent++;
        }
        return sent;
    }

    /**
     * Tek olayı gönderir ve Kafka'nın onayını bekler. Veritabanı transaction'ı açık değildir;
     * Kafka yavaşlasa da veritabanı bağlantısı tutulmaz.
     */
    private boolean publish(OutboxEvent event) {
        ProducerRecord<String, String> record =
                new ProducerRecord<>(event.getTopic(), event.getMessageKey(), event.getPayload());
        record.headers().add(EVENT_ID_HEADER, event.getId().toString().getBytes(StandardCharsets.UTF_8));
        try {
            kafkaTemplate.send(record).get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            repository.markPublished(event.getId(), Instant.now());
            return true;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        } catch (ExecutionException | TimeoutException | RuntimeException ex) {
            log.warn("Outbox olayı gönderilemedi, sonraki turda denenecek: olay={}, konu={}",
                    event.getId(), event.getTopic(), ex);
            repository.markFailed(event.getId(), shorten(ex));
            return false;
        }
    }

    private static String shorten(Exception ex) {
        Throwable cause = ex instanceof ExecutionException && ex.getCause() != null ? ex.getCause() : ex;
        String message = cause.getClass().getSimpleName() + ": " + cause.getMessage();
        return message.length() > MAX_ERROR_LENGTH ? message.substring(0, MAX_ERROR_LENGTH) : message;
    }
}
