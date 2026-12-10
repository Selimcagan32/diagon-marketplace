package com.selimcagan.diagon.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Bir siparişin tek ödeme denemesi. PENDING açılır, sağlayıcının cevabına göre
 * bir kez SUCCEEDED ya da FAILED olur.
 */
@Entity
@Table(name = "payments", schema = "payment")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(name = "customer_id", nullable = false, updatable = false)
    private UUID customerId;

    /** İstemcinin gönderdiği anahtar; müşteri başına benzersiz, aynı anahtar ikinci ödeme açmaz. */
    @Column(name = "idempotency_key", nullable = false, updatable = false, length = 100)
    private String idempotencyKey;

    @Column(name = "amount", nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, updatable = false, length = 3)
    private String currency;

    @Column(name = "card_last4", nullable = false, updatable = false, length = 4)
    private String cardLast4;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PaymentStatus status;

    /** Sağlayıcının ödemeye verdiği kimlik; sadece onaylanan ödemede dolu. */
    @Column(name = "provider_payment_id", length = 100)
    private String providerPaymentId;

    /** Ret nedeni (örneğin CARD_DECLINED, PROVIDER_ERROR); sadece başarısız ödemede dolu. */
    @Column(name = "failure_reason", length = 50)
    private String failureReason;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** JPA'nın veritabanından okurken kullandığı boş constructor. */
    protected Payment() {
    }

    public Payment(UUID orderId, UUID customerId, String idempotencyKey, BigDecimal amount, String currency,
                   String cardLast4) {
        this.orderId = orderId;
        this.customerId = customerId;
        this.idempotencyKey = idempotencyKey;
        this.amount = amount;
        this.currency = currency;
        this.cardLast4 = cardLast4;
        this.status = PaymentStatus.PENDING;
    }

    public void markSucceeded(String providerPaymentId) {
        requirePending();
        this.status = PaymentStatus.SUCCEEDED;
        this.providerPaymentId = providerPaymentId;
    }

    public void markFailed(String failureReason) {
        requirePending();
        this.status = PaymentStatus.FAILED;
        this.failureReason = failureReason;
    }

    private void requirePending() {
        if (status != PaymentStatus.PENDING) {
            throw new IllegalStateException("Ödeme zaten sonuçlanmış: " + id + " " + status);
        }
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public String getCardLast4() {
        return cardLast4;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public String getProviderPaymentId() {
        return providerPaymentId;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
