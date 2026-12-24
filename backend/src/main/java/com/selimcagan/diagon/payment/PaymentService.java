package com.selimcagan.diagon.payment;

import com.selimcagan.diagon.common.exception.BusinessException;
import com.selimcagan.diagon.common.exception.NotFoundException;
import com.selimcagan.diagon.order.OrderApi;
import com.selimcagan.diagon.order.PayableOrder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

/**
 * Ödeme iş kuralları. Tutar her zaman siparişin toplamından alınır, istekten değil.
 *
 * Akış üç adımdır: ödeme kaydı PENDING açılır, sağlayıcı çağrılır, sonuç kayda ve siparişe yazılır.
 * Sağlayıcı çağrısı transaction dışındadır: dış servis yavaşlasa da veritabanı bağlantısı
 * ve satır kilitleri o süre boyunca tutulmaz.
 *
 * Çift ödeme koruması iki katmandır:
 * - Aynı deneme tekrar gelirse (çift tıklama, ağ hatasında tekrar): istemci her deneme için benzersiz bir
 *   idempotency anahtarı gönderir; aynı anahtar yeni ödeme açmaz, ilk ödeme döner.
 * - Aynı sipariş farklı anahtarlarla ödenirse (iki sekme): ödeme başlarken sipariş kilitlenir ve
 *   "ödeme sürüyor" işaretlenir; ikinci istek 409 alır, sağlayıcı çağrılmaz. İşaret varken sipariş
 *   iptal de edilemez. Veritabanındaki kısmi benzersiz indeks aynı kuralı ayrıca korur.
 *
 * Sonucun siparişe yansıması (ödeme kaydıyla aynı transaction'da):
 * - Onay: sipariş PAID olur, ayrılan stok depodan düşer.
 * - Kart reddi: kesin sonuç; sipariş iptal edilir, stok satışa döner.
 * - Sağlayıcıya ulaşılamadı: para kesin olarak çekilmedi; ödeme FAILED olur, sipariş CREATED kalır ve
 *   müşteri yeni anahtarla tekrar deneyebilir.
 * - Zaman aşımı gibi belirsiz sonuç: para çekilmiş olabilir; ödeme PENDING, sipariş "ödeme sürüyor" kalır.
 *   PaymentReconciliationJob sonucu sağlayıcıya sorar. O zamana kadar ikinci çekim yapılamaz.
 */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    static final String CURRENCY = "TRY";
    static final String PROVIDER_ERROR = "PROVIDER_ERROR";

    private final PaymentRepository paymentRepository;
    private final PaymentProvider paymentProvider;
    private final OrderApi orderApi;
    private final TransactionTemplate transactionTemplate;

    public PaymentService(PaymentRepository paymentRepository, PaymentProvider paymentProvider, OrderApi orderApi,
                          TransactionTemplate transactionTemplate) {
        this.paymentRepository = paymentRepository;
        this.paymentProvider = paymentProvider;
        this.orderApi = orderApi;
        this.transactionTemplate = transactionTemplate;
    }

    /**
     * Müşterinin siparişinin başarılı ödemesi; sipariş detayında kartın son 4 hanesi gösterilir.
     * Ödenmemiş ya da başkasının siparişi 404 döner.
     */
    public PaymentResponse getSucceeded(UUID customerId, UUID orderId) {
        return paymentRepository
                .findFirstByOrderIdAndCustomerIdAndStatusOrderByCreatedAtDesc(orderId, customerId, PaymentStatus.SUCCEEDED)
                .map(PaymentResponse::from)
                .orElseThrow(() -> new NotFoundException("Siparişin ödemesi bulunamadı"));
    }

    /** Müşterinin tek bir ödeme denemesinin şu anki durumu; başkasının ödemesi 404 döner. */
    public PaymentResponse get(UUID customerId, UUID orderId, UUID paymentId) {
        return paymentRepository.findByIdAndOrderIdAndCustomerId(paymentId, orderId, customerId)
                .map(PaymentResponse::from)
                .orElseThrow(() -> new NotFoundException("Ödeme bulunamadı"));
    }

    /**
     * Müşterinin siparişini öder. Kart reddi ya da sağlayıcı hatası istisna fırlatmaz: ödeme FAILED ve
     * nedeniyle, sonuç belirsizse PENDING döner. İstemci PENDING ödemenin sonucunu
     * {@link #get} ile sorar.
     * Anahtar daha önce kullanılmışsa sağlayıcı çağrılmaz, ilk ödeme olduğu gibi döner.
     */
    public PaymentResponse pay(UUID customerId, UUID orderId, String idempotencyKey, PaymentRequest request) {
        // Önce anahtara bakılır: sipariş bu arada ödenmiş olsa da tekrar istek aynı cevabı almalı.
        var existing = paymentRepository.findByCustomerIdAndIdempotencyKey(customerId, idempotencyKey);
        if (existing.isPresent()) {
            return replay(existing.get(), orderId, request);
        }

        // 1. Sipariş işaretlenir ve kayıt PENDING açılır; sağlayıcı cevap vermese de denemenin izi kalır.
        Payment payment;
        try {
            payment = transactionTemplate.execute(status -> {
                PayableOrder order = orderApi.startPayment(customerId, orderId);
                return paymentRepository.saveAndFlush(new Payment(order.orderId(), customerId, idempotencyKey,
                        order.totalAmount(), CURRENCY, request.cardLast4()));
            });
        } catch (BusinessException | DataIntegrityViolationException ex) {
            // Aynı anahtarla eşzamanlı başka bir istek ödemeyi bizden önce başlattıysa onun ödemesi döner.
            Payment winner = paymentRepository.findByCustomerIdAndIdempotencyKey(customerId, idempotencyKey)
                    .orElseThrow(() -> ex);
            return replay(winner, orderId, request);
        }

        // 2. Sağlayıcı transaction dışında çağrılır.
        ChargeResult result;
        try {
            result = paymentProvider.charge(new ChargeCommand(payment.getId(), payment.getOrderId().toString(),
                    payment.getAmount(), payment.getCurrency(), request.cardNumber()));
        } catch (PaymentNotSentException ex) {
            log.warn("Ödeme sağlayıcıya gönderilemedi: ödeme={}", payment.getId(), ex);
            return settle(payment.getId(), null);
        } catch (PaymentProviderException ex) {
            // Para çekilmiş olabilir: ödeme PENDING kalır, sonucu PaymentReconciliationJob öğrenir.
            log.warn("Ödemenin sonucu belirsiz, sağlayıcıya sorulacak: ödeme={}", payment.getId(), ex);
            return PaymentResponse.from(payment);
        }

        // 3. Sonuç kayda ve siparişe yazılır.
        return settle(payment.getId(), result);
    }

    /**
     * Sonucu belirsiz kalmış ödemeyi sağlayıcıya sorar ve sonuçlandırır. Sağlayıcı ödemeyi hiç almadıysa
     * para çekilmemiştir; ödeme FAILED olur ve müşteri tekrar deneyebilir.
     *
     * @throws PaymentProviderException sağlayıcıdan kesin cevap alınamazsa; ödeme PENDING kalır
     */
    public PaymentResponse reconcile(UUID paymentId) {
        return settle(paymentId, paymentProvider.findCharge(paymentId).orElse(null));
    }

    /**
     * Ödeme, sipariş ve stok aynı transaction'da değişir: ya hepsi ya hiçbiri. Ödeme satırı kilitlenir;
     * ödeme bu arada başka bir istekle sonuçlandıysa değişiklik yapılmaz, o sonuç döner.
     *
     * @param result sağlayıcının cevabı; ödeme sağlayıcıya hiç ulaşmadıysa null
     */
    private PaymentResponse settle(UUID paymentId, ChargeResult result) {
        return transactionTemplate.execute(status -> {
            Payment payment = paymentRepository.findForUpdate(paymentId).orElseThrow();
            if (payment.getStatus() != PaymentStatus.PENDING) {
                return PaymentResponse.from(payment);
            }
            if (result == null) {
                payment.markFailed(PROVIDER_ERROR);
                orderApi.endPayment(payment.getOrderId());
            } else if (result.approved()) {
                payment.markSucceeded(result.providerPaymentId());
                orderApi.markPaid(payment.getOrderId());
            } else {
                payment.markFailed(result.declineReason());
                orderApi.cancelUnpaid(payment.getOrderId());
            }
            log.info("Ödeme sonuçlandı: ödeme={}, sipariş={}, durum={}", payment.getId(), payment.getOrderId(),
                    payment.getStatus());
            return PaymentResponse.from(paymentRepository.saveAndFlush(payment));
        });
    }

    /**
     * Anahtar daha önce kullanılmış: ilk ödeme döner. İlk istek hâlâ sürüyorsa PENDING döner.
     * Aynı anahtar başka bir sipariş ya da kartla gelirse istemci hatasıdır (409).
     */
    private PaymentResponse replay(Payment existing, UUID orderId, PaymentRequest request) {
        if (!existing.getOrderId().equals(orderId) || !existing.getCardLast4().equals(request.cardLast4())) {
            throw new BusinessException("IDEMPOTENCY_KEY_REUSED",
                    "Bu idempotency anahtarı başka bir ödeme için kullanılmış");
        }
        log.info("Tekrar ödeme isteği: ödeme={}, ilk sonuç dönüyor", existing.getId());
        return PaymentResponse.from(existing);
    }
}
