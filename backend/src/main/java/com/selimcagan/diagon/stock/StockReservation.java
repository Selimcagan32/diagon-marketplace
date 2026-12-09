package com.selimcagan.diagon.stock;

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

import java.time.Instant;
import java.util.UUID;

/**
 * Bir siparişin bir varyanttan ayırdığı adet. Sipariş anında oluşur ve
 * süresi (expiresAt) dolana kadar ödeme bekler.
 */
@Entity
@Table(name = "stock_reservations", schema = "stock")
public class StockReservation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** order modülünün sipariş kimliği; tabloya yabancı anahtar yoktur. */
    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(name = "variant_id", nullable = false, updatable = false)
    private UUID variantId;

    @Column(name = "quantity", nullable = false, updatable = false)
    private int quantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ReservationStatus status;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** JPA'nın veritabanından okurken kullandığı boş constructor. */
    protected StockReservation() {
    }

    /** Yeni rezervasyon her zaman ACTIVE başlar. */
    StockReservation(UUID orderId, UUID variantId, int quantity, Instant expiresAt) {
        this.orderId = orderId;
        this.variantId = variantId;
        this.quantity = quantity;
        this.expiresAt = expiresAt;
        this.status = ReservationStatus.ACTIVE;
    }

    /** Ödeme geldi. Sadece ACTIVE rezervasyon kesinleşir. */
    void commit() {
        requireActive();
        this.status = ReservationStatus.COMMITTED;
    }

    /** Sipariş iptal edildi ya da süre doldu. Sadece ACTIVE rezervasyon serbest kalır. */
    void release() {
        requireActive();
        this.status = ReservationStatus.RELEASED;
    }

    private void requireActive() {
        if (status != ReservationStatus.ACTIVE) {
            throw new IllegalStateException("Rezervasyon " + status + " durumunda, değiştirilemez");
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

    public UUID getVariantId() {
        return variantId;
    }

    public int getQuantity() {
        return quantity;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
