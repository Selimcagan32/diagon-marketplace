package com.selimcagan.diagon.order;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SubOrderRepository extends JpaRepository<SubOrder, UUID> {

    /** Satıcının kendi alt siparişi; başka satıcınınki bulunmaz (404). */
    Optional<SubOrder> findByIdAndSellerId(UUID id, UUID sellerId);
}
