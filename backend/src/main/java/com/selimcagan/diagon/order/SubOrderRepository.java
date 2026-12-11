package com.selimcagan.diagon.order;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface SubOrderRepository extends JpaRepository<SubOrder, UUID> {

    /** Satıcının kendi alt siparişi; başka satıcınınki bulunmaz (404). */
    Optional<SubOrder> findByIdAndSellerId(UUID id, UUID sellerId);

    /**
     * Satıcının verilen durumlardaki alt siparişleri; sıralama Pageable ile verilir.
     * Teslimat adresi ana siparişte olduğu için sipariş de aynı sorguda gelir.
     */
    @EntityGraph(attributePaths = "order")
    Page<SubOrder> findBySellerIdAndStatusIn(UUID sellerId, Collection<OrderStatus> statuses, Pageable pageable);
}
