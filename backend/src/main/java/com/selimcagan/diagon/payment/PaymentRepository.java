package com.selimcagan.diagon.payment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    /** Müşterinin bu anahtarla daha önce açtığı ödeme. */
    Optional<Payment> findByCustomerIdAndIdempotencyKey(UUID customerId, String idempotencyKey);

    /** Siparişin başarılı ödemesi; bir sipariş en fazla bir kez başarıyla ödenir. */
    Optional<Payment> findFirstByOrderIdAndCustomerIdAndStatusOrderByCreatedAtDesc(UUID orderId, UUID customerId,
                                                                                   PaymentStatus status);
}
