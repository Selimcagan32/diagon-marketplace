package com.selimcagan.diagon.stock;

import com.selimcagan.diagon.common.exception.BusinessException;
import com.selimcagan.diagon.common.exception.NotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Stok iş kuralları. StockApi'nin tek uygulamasıdır; diğer modüller bu sınıfı
 * doğrudan değil StockApi üzerinden çağırır.
 *
 * Stoğu değiştiren her işlem önce ilgili satırları kilitler (SELECT ... FOR UPDATE).
 * Aynı varyant için aynı anda gelen istekler sıraya girer; biri bitmeden diğeri satırı okuyamaz,
 * bu yüzden iki istek aynı son ürünü birlikte ayıramaz.
 */
@Service
public class StockService implements StockApi {

    /** Ödenmeyen sipariş stoğu en fazla bu kadar tutar. */
    static final Duration RESERVATION_TTL = Duration.ofMinutes(15);

    private final StockRepository stockRepository;
    private final StockReservationRepository reservationRepository;

    public StockService(StockRepository stockRepository, StockReservationRepository reservationRepository) {
        this.stockRepository = stockRepository;
        this.reservationRepository = reservationRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public StockLevel getLevel(UUID variantId) {
        return stockRepository.findById(variantId)
                .map(StockLevel::from)
                .orElseGet(() -> StockLevel.empty(variantId));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, StockLevel> getLevels(Collection<UUID> variantIds) {
        Map<UUID, StockLevel> levels = new HashMap<>();
        variantIds.forEach(id -> levels.put(id, StockLevel.empty(id)));
        stockRepository.findAllById(variantIds).forEach(stock -> levels.put(stock.getVariantId(), StockLevel.from(stock)));
        return levels;
    }

    @Override
    @Transactional
    public StockLevel setQuantity(UUID variantId, int quantity) {
        Stock stock = stockRepository.findForUpdate(variantId)
                .map(existing -> {
                    existing.changeQuantity(quantity);
                    return existing;
                })
                .orElseGet(() -> new Stock(variantId, quantity));
        try {
            return StockLevel.from(stockRepository.saveAndFlush(stock));
        } catch (DataIntegrityViolationException ex) {
            // Aynı varyant için ilk stok kaydını aynı anda iki istek açmaya çalıştı.
            throw new BusinessException("STOCK_CONCURRENT_UPDATE", "Stok aynı anda güncellendi, tekrar deneyin");
        }
    }

    @Override
    @Transactional
    public void reserve(UUID orderId, Map<UUID, Integer> items) {
        if (items.isEmpty() || items.values().stream().anyMatch(q -> q == null || q <= 0)) {
            throw new IllegalArgumentException("Rezervasyon en az bir varyant ve pozitif adet içermeli");
        }
        if (reservationRepository.existsByOrderId(orderId)) {
            throw new BusinessException("STOCK_ALREADY_RESERVED", "Bu sipariş için stok zaten ayrılmış");
        }

        Map<UUID, Stock> stocks = lockStocks(items.keySet());

        // Önce hepsi kontrol edilir, sonra değiştirilir: biri yetmezse hiçbir satıra dokunulmaz.
        items.forEach((variantId, amount) -> {
            Stock stock = stocks.get(variantId);
            if (stock == null || !stock.canReserve(amount)) {
                throw new BusinessException("INSUFFICIENT_STOCK", "Yeterli stok yok: " + variantId);
            }
        });

        Instant expiresAt = Instant.now().plus(RESERVATION_TTL);
        items.forEach((variantId, amount) -> {
            stocks.get(variantId).reserve(amount);
            reservationRepository.save(new StockReservation(orderId, variantId, amount, expiresAt));
        });
    }

    @Override
    @Transactional
    public void commit(UUID orderId) {
        List<StockReservation> reservations = lockReservations(orderId);
        if (hasStatus(reservations, ReservationStatus.RELEASED)) {
            throw new BusinessException("RESERVATION_RELEASED", "Rezervasyonun süresi dolmuş ya da iptal edilmiş");
        }
        List<StockReservation> active = withStatus(reservations, ReservationStatus.ACTIVE);
        Map<UUID, Stock> stocks = lockStocks(active.stream().map(StockReservation::getVariantId).toList());
        for (StockReservation reservation : active) {
            stocks.get(reservation.getVariantId()).commitReserved(reservation.getQuantity());
            reservation.commit();
        }
    }

    @Override
    @Transactional
    public void release(UUID orderId) {
        List<StockReservation> reservations = lockReservations(orderId);
        if (hasStatus(reservations, ReservationStatus.COMMITTED)) {
            throw new BusinessException("RESERVATION_COMMITTED", "Ödenmiş siparişin stoğu serbest bırakılamaz");
        }
        List<StockReservation> active = withStatus(reservations, ReservationStatus.ACTIVE);
        Map<UUID, Stock> stocks = lockStocks(active.stream().map(StockReservation::getVariantId).toList());
        for (StockReservation reservation : active) {
            stocks.get(reservation.getVariantId()).releaseReserved(reservation.getQuantity());
            reservation.release();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isReservedUntil(UUID orderId, Instant until) {
        List<StockReservation> reservations = reservationRepository.findByOrderId(orderId);
        return !reservations.isEmpty() && reservations.stream()
                .allMatch(r -> r.getStatus() == ReservationStatus.ACTIVE && r.getExpiresAt().isAfter(until));
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> findOrdersWithExpiredReservations(Instant now, int limit) {
        return reservationRepository.findOrderIdsWithExpiredReservations(
                ReservationStatus.ACTIVE, now, PageRequest.of(0, limit));
    }

    /** Kilit sırası her yerde aynı: önce rezervasyonlar, sonra stok satırları (varyant kimliğine göre). */
    private List<StockReservation> lockReservations(UUID orderId) {
        List<StockReservation> reservations = reservationRepository.findAllByOrderIdOrderByVariantId(orderId);
        if (reservations.isEmpty()) {
            throw new NotFoundException("Siparişin stok rezervasyonu bulunamadı");
        }
        return reservations;
    }

    private Map<UUID, Stock> lockStocks(Collection<UUID> variantIds) {
        if (variantIds.isEmpty()) {
            return Map.of();
        }
        return stockRepository.findAllForUpdate(variantIds).stream()
                .collect(Collectors.toMap(Stock::getVariantId, Function.identity()));
    }

    private static boolean hasStatus(List<StockReservation> reservations, ReservationStatus status) {
        return reservations.stream().anyMatch(r -> r.getStatus() == status);
    }

    private static List<StockReservation> withStatus(List<StockReservation> reservations, ReservationStatus status) {
        return reservations.stream().filter(r -> r.getStatus() == status).toList();
    }
}
