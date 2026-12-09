package com.selimcagan.diagon.stock;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.UUID;

/**
 * Rezervasyon tablosuna erişim.
 */
public interface StockReservationRepository extends JpaRepository<StockReservation, UUID> {

    boolean existsByOrderId(UUID orderId);

    /**
     * Siparişin rezervasyonları kilitlenerek okunur. Aynı sipariş için aynı anda gelen
     * kesinleştirme ve serbest bırakma istekleri sıraya girer; ikisi birden işlenemez.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<StockReservation> findAllByOrderIdOrderByVariantId(UUID orderId);
}
