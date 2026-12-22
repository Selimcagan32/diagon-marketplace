package com.selimcagan.diagon.order;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {

    /** Müşterinin siparişleri; sıralama Pageable ile verilir. */
    Page<Order> findByCustomerId(UUID customerId, Pageable pageable);

    /**
     * Müşterinin tek siparişi, alt siparişleriyle birlikte. Başkasının siparişi bulunmaz (404);
     * böylece sipariş kimliğini tahmin eden biri varlığını da öğrenemez.
     */
    @EntityGraph(attributePaths = "subOrders")
    Optional<Order> findByIdAndCustomerId(UUID id, UUID customerId);

    /** Müşterinin bu anahtarla daha önce verdiği sipariş. */
    Optional<Order> findByCustomerIdAndIdempotencyKey(UUID customerId, String idempotencyKey);

    /** Müşterinin verilen durumdaki sipariş sayısı. */
    long countByCustomerIdAndStatus(UUID customerId, OrderStatus status);

    /**
     * Müşterinin sipariş oluşturmasını sıraya sokar: aynı müşterinin ikinci isteği, ilkinin transaction'ı
     * bitene kadar bekler. Kilitlenecek bir satır henüz olmadığı için PostgreSQL'in isimli kilidi
     * (advisory lock) kullanılır; transaction bitince kendiliğinden açılır.
     */
    @Query(value = "select 1 from pg_advisory_xact_lock(hashtextextended(cast(:customerId as text), 0))",
            nativeQuery = true)
    int lockCustomer(@Param("customerId") UUID customerId);

    /**
     * Müşterinin siparişini satır kilidiyle okur (SELECT ... FOR UPDATE): aynı sipariş için
     * aynı anda gelen ödeme istekleri sıraya girer.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id and o.customerId = :customerId")
    Optional<Order> findOwnedForUpdate(@Param("id") UUID id, @Param("customerId") UUID customerId);

    /**
     * Satıcının alt siparişinin bağlı olduğu ana siparişi satır kilidiyle okur: aynı siparişteki
     * satıcıların durum değişiklikleri sıraya girer. Başka satıcının alt siparişi bulunmaz (404).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select o from Order o where o.id =
                (select s.order.id from SubOrder s where s.id = :subOrderId and s.sellerId = :sellerId)
            """)
    Optional<Order> findBySubOrderForUpdate(@Param("subOrderId") UUID subOrderId, @Param("sellerId") UUID sellerId);

    /** Verilen durumlardaki siparişlerin sayısı ve toplam tutarı (ciro). */
    @Query("select count(o) as count, coalesce(sum(o.totalAmount), 0) as total from Order o where o.status in :statuses")
    OrderTotals sumByStatusIn(@Param("statuses") Collection<OrderStatus> statuses);

    /** En yeni siparişler, durumu ne olursa olsun; kalem sayısı için alt siparişler de gelir. */
    @EntityGraph(attributePaths = "subOrders")
    List<Order> findTop5ByOrderByCreatedAtDesc();

    /** Yönetim panelindeki sipariş listesi, bir durumdakiler; sıralama Pageable ile verilir. */
    Page<Order> findByStatus(OrderStatus status, Pageable pageable);

    interface OrderTotals {
        long getCount();

        BigDecimal getTotal();
    }
}
