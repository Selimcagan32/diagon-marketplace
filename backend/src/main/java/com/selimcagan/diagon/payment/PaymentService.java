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
 * - Sağlayıcı hatası: para çekilip çekilmediği belli değil; sipariş CREATED kalır, stok ayrılmış durur,
 *   "ödeme sürüyor" işareti kalkar.
 *   Müşteri yeni anahtarla tekrar deneyebilir.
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

    /**
     * Müşterinin siparişini öder. Kart reddi ya da sağlayıcı hatası istisna fırlatmaz;
     * ödeme FAILED olarak kaydedilir ve nedeniyle döner.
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
        ChargeResult result = charge(payment, request);

        // 3. Sonuç kayda ve siparişe aynı transaction'da yazılır: ya hepsi ya hiçbiri.
        return transactionTemplate.execute(status -> {
            Payment saved = paymentRepository.findById(payment.getId()).orElseThrow();
            if (result == null) {
                saved.markFailed(PROVIDER_ERROR);
                orderApi.endPayment(saved.getOrderId());
            } else if (result.approved()) {
                saved.markSucceeded(result.providerPaymentId());
                orderApi.markPaid(saved.getOrderId());
            } else {
                saved.markFailed(result.declineReason());
                orderApi.cancelUnpaid(saved.getOrderId());
            }
            log.info("Ödeme sonuçlandı: ödeme={}, sipariş={}, durum={}", saved.getId(), saved.getOrderId(),
                    saved.getStatus());
            return PaymentResponse.from(paymentRepository.saveAndFlush(saved));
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

    /** Sağlayıcıdan kesin cevap alınamazsa null döner. */
    private ChargeResult charge(Payment payment, PaymentRequest request) {
        try {
            return paymentProvider.charge(new ChargeCommand(payment.getId(), payment.getOrderId().toString(),
                    payment.getAmount(), payment.getCurrency(), request.cardNumber()));
        } catch (PaymentProviderException ex) {
            log.warn("Ödeme sağlayıcısına ulaşılamadı: ödeme={}", payment.getId(), ex);
            return null;
        }
    }
}
