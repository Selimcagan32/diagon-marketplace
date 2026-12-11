package com.selimcagan.diagon.stock;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Rezervasyon tablosuna erişim.
 */
public interface StockReservationRepository extends JpaRepository<StockReservation, UUID> {

    boolean existsByOrderId(UUID orderId);

    /** Siparişin rezervasyonları, kilitsiz okuma. */
    List<StockReservation> findByOrderId(UUID orderId);

    /**
     * Siparişin rezervasyonları kilitlenerek okunur. Aynı sipariş için aynı anda gelen
     * kesinleştirme ve serbest bırakma istekleri sıraya girer; ikisi birden işlenemez.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<StockReservation> findAllByOrderIdOrderByVariantId(UUID orderId);

    /**
     * Süresi dolmuş ACTIVE rezervasyonu olan siparişler; süresi en önce dolan önce gelir.
     * Sorgu V6'daki kısmi indeksi (sadece ACTIVE kayıtlar, expires_at) kullanır.
     */
    @Query("""
            select r.orderId from StockReservation r
            where r.status = :status and r.expiresAt <= :now
            group by r.orderId
            order by min(r.expiresAt), r.orderId""")
    List<UUID> findOrderIdsWithExpiredReservations(@Param("status") ReservationStatus status,
                                                   @Param("now") Instant now, Pageable pageable);
}
