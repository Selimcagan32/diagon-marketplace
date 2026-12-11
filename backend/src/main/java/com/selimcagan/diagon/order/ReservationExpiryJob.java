package com.selimcagan.diagon.order;

import com.selimcagan.diagon.stock.StockApi;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Ödenmeyen siparişlerin zaman aşımı. Sipariş anında stok 15 dakikalığına ayrılır; bu sürede
 * ödenmeyen sipariş iptal edilir ve ayrılan stok tekrar satışa döner. Böylece ödenmeyen bir
 * sipariş stoğu sonsuza kadar tutamaz.
 *
 * Görev her dakika çalışır. Backend birden fazla kopya çalışırsa ShedLock sayesinde aynı anda
 * tek kopya çalıştırır; iki kopya aynı siparişi birlikte iptal etmeye çalışmaz.
 */
@Component
public class ReservationExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(ReservationExpiryJob.class);

    /** Bir turda en fazla bu kadar sipariş işlenir; kalanlar sonraki tura kalır. */
    static final int BATCH_SIZE = 100;

    private final StockApi stockApi;
    private final OrderService orderService;

    public ReservationExpiryJob(StockApi stockApi, OrderService orderService) {
        this.stockApi = stockApi;
        this.orderService = orderService;
    }

    /**
     * Önceki tur bittikten bir dakika sonra tekrar çalışır (aralık diagon.order.expiry-check-interval).
     * lockAtMostFor: kopya görev ortasında çökerse kilit en geç 5 dakikada kendiliğinden açılır.
     * lockAtLeastFor: tur çok kısa sürse de kilit 10 saniye tutulur; saatleri biraz farklı
     * kopyalar aynı turu arka arkaya çalıştırmaz.
     */
    @Scheduled(fixedDelayString = "${diagon.order.expiry-check-interval:PT1M}",
            initialDelayString = "${diagon.order.expiry-check-interval:PT1M}")
    @SchedulerLock(name = "reservationExpiryJob", lockAtMostFor = "PT5M", lockAtLeastFor = "PT10S")
    public void run() {
        int expired = expireDue(Instant.now());
        if (expired > 0) {
            log.info("Ödeme süresi dolan {} sipariş iptal edildi", expired);
        }
    }

    /**
     * Süresi dolmuş siparişleri tek tek iptal eder ve iptal edilen sipariş sayısını döner.
     * Her sipariş kendi transaction'ında işlenir: biri hata verirse (örneğin aynı anda ödeme geldiyse)
     * sadece o sipariş atlanır, diğerleri iptal edilir; atlanan sipariş sonraki turda tekrar denenir.
     */
    int expireDue(Instant now) {
        List<UUID> orderIds = stockApi.findOrdersWithExpiredReservations(now, BATCH_SIZE);
        int expired = 0;
        for (UUID orderId : orderIds) {
            try {
                if (orderService.expireUnpaid(orderId)) {
                    expired++;
                }
            } catch (RuntimeException ex) {
                log.warn("Süresi dolan sipariş iptal edilemedi, sonraki turda denenecek: {}", orderId, ex);
            }
        }
        return expired;
    }
}
