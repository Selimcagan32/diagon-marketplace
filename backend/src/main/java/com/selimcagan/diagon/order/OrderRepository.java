package com.selimcagan.diagon.order;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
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
