package com.selimcagan.diagon.payment;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Sonucu belirsiz kalan ödemelerin mutabakatı. Sağlayıcı zaman aşımına uğradıysa ya da backend ödeme
 * ortasında çöktüyse ödeme PENDING kalır; para çekilmiş olabilir. Bu görev sonucu sağlayıcıya sorar,
 * ödemeyi ve siparişi ona göre sonuçlandırır. Sağlayıcı cevap vermezse sonraki turda tekrar sorulur.
 */
@Component
public class PaymentReconciliationJob {

    private static final Logger log = LoggerFactory.getLogger(PaymentReconciliationJob.class);

    /**
     * Bundan yeni ödemelere dokunulmaz: asıl istek hâlâ sürüyor olabilir. Sağlayıcı çağrısı retry'larla
     * en fazla yaklaşık 17 saniye sürer; erken sorulursa yoldaki istek "hiç gelmedi" sanılabilir.
     */
    static final Duration MIN_AGE = Duration.ofSeconds(30);

    /** Bir turda en fazla bu kadar ödeme sorulur; kalanlar sonraki tura kalır. */
    static final int BATCH_SIZE = 20;

    private final PaymentRepository paymentRepository;
    private final PaymentService paymentService;

    public PaymentReconciliationJob(PaymentRepository paymentRepository, PaymentService paymentService) {
        this.paymentRepository = paymentRepository;
        this.paymentService = paymentService;
    }

    /** ShedLock sayesinde aynı anda tek backend kopyası çalıştırır. */
    @Scheduled(fixedDelayString = "${diagon.payment.reconcile-interval:PT10S}",
            initialDelayString = "${diagon.payment.reconcile-interval:PT10S}")
    @SchedulerLock(name = "paymentReconciliationJob", lockAtMostFor = "PT3M")
    public void run() {
        reconcilePending(Instant.now());
    }

    /** Her ödeme ayrı ele alınır: biri sonuçlanamazsa diğerleri etkilenmez. */
    void reconcilePending(Instant now) {
        List<UUID> paymentIds = paymentRepository.findIdsByStatusCreatedBefore(
                PaymentStatus.PENDING, now.minus(MIN_AGE), Limit.of(BATCH_SIZE));
        for (UUID paymentId : paymentIds) {
            try {
                paymentService.reconcile(paymentId);
            } catch (PaymentProviderException ex) {
                log.warn("Ödemenin sonucu öğrenilemedi, sonraki turda sorulacak: ödeme={}, neden={}",
                        paymentId, ex.getMessage());
            } catch (RuntimeException ex) {
                log.error("Ödeme sonuçlandırılamadı, sonraki turda denenecek: ödeme={}", paymentId, ex);
            }
        }
    }
}
