package com.selimcagan.paymentsimulator;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Ödeme isteğini kart numarasına göre sonuçlandırır.
 * Aynı idempotency anahtarıyla gelen tekrar istek yeni ödeme açmaz, ilk cevabı alır.
 * Kayıtlar bellekte tutulur; servis yeniden başlayınca silinir.
 */
@Service
public class ChargeService {

    private static final Logger log = LoggerFactory.getLogger(ChargeService.class);

    private final SimulatorProperties properties;
    private final ConcurrentMap<String, StoredCharge> charges = new ConcurrentHashMap<>();

    public ChargeService(SimulatorProperties properties) {
        this.properties = properties;
    }

    public ChargeResult charge(String idempotencyKey, ChargeRequest request) {
        StoredCharge fresh = new StoredCharge(request, new CompletableFuture<>());
        StoredCharge existing = charges.putIfAbsent(idempotencyKey, fresh);

        if (existing != null) {
            if (!existing.request().equals(request)) {
                throw new IdempotencyConflictException(idempotencyKey);
            }
            log.info("Tekrar istek: anahtar={}, ilk cevap dönüyor", idempotencyKey);
            return new ChargeResult(existing.response().join(), true);
        }

        try {
            ChargeResponse response = process(request);
            fresh.response().complete(response);
            return new ChargeResult(response, false);
        } catch (RuntimeException e) {
            charges.remove(idempotencyKey, fresh);
            fresh.response().completeExceptionally(e);
            throw e;
        }
    }

    /** Anahtarla gelen isteğin şu anki durumu; yeni çekim yapmaz ve sonucu beklemez. */
    public ChargeLookup find(String idempotencyKey) {
        StoredCharge stored = charges.get(idempotencyKey);
        if (stored == null) {
            return new ChargeLookup(LookupState.NOT_FOUND, null);
        }
        ChargeResponse response = stored.response().getNow(null);
        return response == null
                ? new ChargeLookup(LookupState.PROCESSING, null)
                : new ChargeLookup(LookupState.COMPLETED, response);
    }

    private ChargeResponse process(ChargeRequest request) {
        TestCard card = TestCard.find(request.cardNumber());
        if (card != null && card.slow()) {
            sleep();
        }

        PaymentStatus status = card == null ? PaymentStatus.DECLINED : card.status();
        DeclineReason reason = card == null ? DeclineReason.UNKNOWN_TEST_CARD : card.declineReason();

        ChargeResponse response = new ChargeResponse(
                UUID.randomUUID(),
                request.reference(),
                status,
                reason,
                request.amount(),
                request.currency(),
                request.cardLast4(),
                Instant.now());
        log.info("Ödeme sonuçlandı: referans={}, kart=**** {}, sonuç={}",
                request.reference(), request.cardLast4(), status);
        return response;
    }

    private void sleep() {
        try {
            Thread.sleep(properties.slowDelay());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Yavaş cevap beklemesi kesildi", e);
        }
    }

    private record StoredCharge(ChargeRequest request, CompletableFuture<ChargeResponse> response) {
    }

    public record ChargeResult(ChargeResponse response, boolean replayed) {
    }

    public enum LookupState {
        COMPLETED,
        PROCESSING,
        NOT_FOUND
    }

    /** response sadece COMPLETED durumunda doludur. */
    public record ChargeLookup(LookupState state, ChargeResponse response) {
    }
}
