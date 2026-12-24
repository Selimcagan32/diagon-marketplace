package com.selimcagan.diagon.payment;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    /** Müşterinin bu anahtarla daha önce açtığı ödeme. */
    Optional<Payment> findByCustomerIdAndIdempotencyKey(UUID customerId, String idempotencyKey);

    /** Müşterinin bu siparişteki ödeme denemesi; başkasının ödemesi bulunmaz. */
    Optional<Payment> findByIdAndOrderIdAndCustomerId(UUID id, UUID orderId, UUID customerId);

    /** Ödemeyi satır kilidiyle okur: aynı ödemeyi iki istek birlikte sonuçlandıramaz. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id = :id")
    Optional<Payment> findForUpdate(@Param("id") UUID id);

    /** Verilen andan önce açılmış ve hâlâ bu durumda olan ödemeler, en eskiden yeniye. */
    @Query("select p.id from Payment p where p.status = :status and p.createdAt < :before order by p.createdAt")
    List<UUID> findIdsByStatusCreatedBefore(@Param("status") PaymentStatus status, @Param("before") Instant before,
                                            Limit limit);

    /** Siparişin başarılı ödemesi; bir sipariş en fazla bir kez başarıyla ödenir. */
    Optional<Payment> findFirstByOrderIdAndCustomerIdAndStatusOrderByCreatedAtDesc(UUID orderId, UUID customerId,
                                                                                   PaymentStatus status);
}
