package com.selimcagan.diagon.common.outbox;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.errors.RetriableException;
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
 *
 * Bozuk olay: Kafka ayakta olduğu halde reddedilen olay (örneğin çok büyük mesaj) MAX_ATTEMPTS denemeden
 * sonra kenara ayrılır (failed_at), yoksa arkasındaki bütün olaylar sonsuza kadar beklerdi. Kafka'ya
 * ulaşılamıyorsa hiçbir olay ayrılmaz; kesinti ne kadar sürerse sürsün olaylar bekler. Sebep giderilince
 * failed_at boşaltılırsa olay yeniden gönderilir.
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

    /** Kafka'nın reddettiği olay en fazla bu kadar denenir. */
    static final int MAX_ATTEMPTS = 5;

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
            Result result = publish(event);
            if (result == Result.RETRY_LATER) {
                break;
            }
            if (result == Result.SENT) {
                sent++;
            }
        }
        return sent;
    }

    private enum Result { SENT, PARKED, RETRY_LATER }

    /**
     * Tek olayı gönderir ve Kafka'nın onayını bekler. Veritabanı transaction'ı açık değildir;
     * Kafka yavaşlasa da veritabanı bağlantısı tutulmaz.
     */
    private Result publish(OutboxEvent event) {
        ProducerRecord<String, String> record =
                new ProducerRecord<>(event.getTopic(), event.getMessageKey(), event.getPayload());
        record.headers().add(EVENT_ID_HEADER, event.getId().toString().getBytes(StandardCharsets.UTF_8));
        try {
            kafkaTemplate.send(record).get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            repository.markPublished(event.getId(), Instant.now());
            return Result.SENT;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return Result.RETRY_LATER;
        } catch (ExecutionException | TimeoutException | RuntimeException ex) {
            if (!isTemporary(ex) && event.getAttempts() + 1 >= MAX_ATTEMPTS) {
                log.error("Outbox olayı {} denemede gönderilemedi, kenara ayrıldı: olay={}, konu={}",
                        event.getAttempts() + 1, event.getId(), event.getTopic(), ex);
                repository.park(event.getId(), Instant.now(), shorten(ex));
                return Result.PARKED;
            }
            log.warn("Outbox olayı gönderilemedi, sonraki turda denenecek: olay={}, konu={}",
                    event.getId(), event.getTopic(), ex);
            repository.markFailed(event.getId(), shorten(ex));
            return Result.RETRY_LATER;
        }
    }

    /**
     * Sorun olayda değil Kafka'da mı (kapalı, yavaş, lider seçiliyor)? Kafka istemcisi böyle hataları
     * RetriableException olarak işaretler; hata sarılmış geldiği için bütün sebep zincirine bakılır.
     */
    private static boolean isTemporary(Throwable ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof RetriableException || cause instanceof TimeoutException) {
                return true;
            }
        }
        return false;
    }

    /** Hatanın asıl sebebi; dıştaki hata çoğu zaman sadece "Send failed" der. */
    private static String shorten(Exception ex) {
        Throwable cause = ex;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        String message = cause.getClass().getSimpleName() + ": " + cause.getMessage();
        return message.length() > MAX_ERROR_LENGTH ? message.substring(0, MAX_ERROR_LENGTH) : message;
    }
}
