package com.selimcagan.diagon.stock;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Stok tablosuna erişim. Kayıt kimliği varyant kimliğidir.
 */
public interface StockRepository extends JpaRepository<Stock, UUID> {

    /**
     * SELECT ... FOR UPDATE: satır kilitlenir, aynı satırı isteyen diğer transaction'lar
     * bu transaction bitene kadar bekler.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Stock s where s.variantId = :variantId")
    Optional<Stock> findForUpdate(@Param("variantId") UUID variantId);

    /**
     * Birden fazla satır her zaman aynı sırayla (varyant kimliğine göre) kilitlenir.
     * İki sipariş aynı varyantları farklı sırayla kilitleseydi birbirini sonsuza kadar bekleyebilirdi (deadlock).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Stock s where s.variantId in :variantIds order by s.variantId")
    List<Stock> findAllForUpdate(@Param("variantIds") Collection<UUID> variantIds);
}
