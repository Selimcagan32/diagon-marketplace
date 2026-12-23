package com.selimcagan.diagon.common.outbox;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Outbox tablosuna erişim.
 */
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    /** Gönderilmeyi bekleyen olaylar (kenara ayrılanlar hariç), yazılma sırasıyla (position); kısmi indeksi kullanır. */
    @Query("select e from OutboxEvent e where e.publishedAt is null and e.failedAt is null order by e.position")
    List<OutboxEvent> findUnpublished(Pageable pageable);

    /** Olay Kafka'ya ulaştı. Kendi kısa transaction'ında çalışır. */
    @Transactional
    @Modifying
    @Query("update OutboxEvent e set e.publishedAt = :publishedAt, e.attempts = e.attempts + 1, e.lastError = null "
            + "where e.id = :id")
    void markPublished(@Param("id") UUID id, @Param("publishedAt") Instant publishedAt);

    /** Gönderim başarısız oldu; deneme sayısı artar, hata saklanır, olay sonraki turda tekrar denenir. */
    @Transactional
    @Modifying
    @Query("update OutboxEvent e set e.attempts = e.attempts + 1, e.lastError = :error where e.id = :id")
    void markFailed(@Param("id") UUID id, @Param("error") String error);

    /** Olay hiç gönderilemeyecek gibi; kenara ayrılır, arkasındaki olaylar beklemez. */
    @Transactional
    @Modifying
    @Query("update OutboxEvent e set e.failedAt = :failedAt, e.attempts = e.attempts + 1, e.lastError = :error "
            + "where e.id = :id")
    void park(@Param("id") UUID id, @Param("failedAt") Instant failedAt, @Param("error") String error);
}
