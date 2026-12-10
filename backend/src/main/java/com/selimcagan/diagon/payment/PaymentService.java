package com.selimcagan.diagon.payment;

import com.selimcagan.diagon.order.OrderApi;
import com.selimcagan.diagon.order.PayableOrder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

/**
 * Ödeme iş kuralları. Tutar her zaman siparişin toplamından alınır, istekten değil.
 *
 * Akış üç adımdır: ödeme kaydı PENDING açılır, sağlayıcı çağrılır, sonuç kayda yazılır.
 * Sağlayıcı çağrısı transaction dışındadır: dış servis yavaşlasa da veritabanı bağlantısı
 * ve satır kilitleri o süre boyunca tutulmaz.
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
     * Müşterinin siparişini öder. Kart reddi ya da sağlayıcı hatası istisna fırlatmaz;
     * ödeme FAILED olarak kaydedilir ve nedeniyle döner.
     */
    public PaymentResponse pay(UUID customerId, UUID orderId, PaymentRequest request) {
        PayableOrder order = orderApi.getPayableOrder(customerId, orderId);

        // 1. Kayıt PENDING açılır; sağlayıcı cevap vermese de denemenin izi kalır.
        Payment payment = transactionTemplate.execute(status -> paymentRepository.save(
                new Payment(order.orderId(), customerId, order.totalAmount(), CURRENCY, request.cardLast4())));

        // 2. Sağlayıcı transaction dışında çağrılır.
        ChargeResult result = charge(payment, request);

        // 3. Sonuç kayda yazılır.
        return transactionTemplate.execute(status -> {
            Payment saved = paymentRepository.findById(payment.getId()).orElseThrow();
            if (result == null) {
                saved.markFailed(PROVIDER_ERROR);
            } else if (result.approved()) {
                saved.markSucceeded(result.providerPaymentId());
            } else {
                saved.markFailed(result.declineReason());
            }
            log.info("Ödeme sonuçlandı: ödeme={}, sipariş={}, durum={}", saved.getId(), saved.getOrderId(),
                    saved.getStatus());
            return PaymentResponse.from(paymentRepository.saveAndFlush(saved));
        });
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
