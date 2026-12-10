package com.selimcagan.diagon.order;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
