package com.selimcagan.diagon.seller;

import com.selimcagan.diagon.common.exception.BusinessException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

/**
 * Satıcı kaydı: önce başvuru olarak oluşur, admin onaylayınca satıcı olur.
 * Durum geçişleri sadece bu sınıfın metotlarıyla yapılır.
 */
@Entity
@Table(name = "sellers", schema = "seller")
public class Seller {

    /** Keycloak'taki kullanıcı kimliği. Veritabanı üretmez, token'dan gelir. */
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "store_name", nullable = false, length = 100)
    private String storeName;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "phone", nullable = false, length = 20)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SellerStatus status;

    @Column(name = "rejection_reason")
    private String rejectionReason;

    /** Admin'in başvuruyu onayladığı ya da reddettiği an. */
    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    /** İyimser kilit: aynı kaydı aynı anda iki kişi değiştirirse ikincisi hata alır. */
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** JPA'nın veritabanından okurken kullandığı boş constructor. */
    protected Seller() {
    }

    /** Yeni başvuru. Kayıt her zaman PENDING durumunda başlar. */
    public Seller(UUID userId, String storeName, String description, String phone) {
        this.id = userId;
        applyDetails(storeName, description, phone);
        this.status = SellerStatus.PENDING;
    }

    /** Reddedilen kullanıcı aynı kayıt üzerinden yeniden başvurur. */
    public void reapply(String storeName, String description, String phone) {
        if (status != SellerStatus.REJECTED) {
            throw new BusinessException("SELLER_APPLICATION_EXISTS", "Zaten bir satıcı başvurunuz var");
        }
        applyDetails(storeName, description, phone);
        this.status = SellerStatus.PENDING;
        this.rejectionReason = null;
        this.reviewedAt = null;
    }

    public void approve() {
        requirePending();
        this.status = SellerStatus.APPROVED;
        this.reviewedAt = Instant.now();
    }

    public void reject(String reason) {
        requirePending();
        this.status = SellerStatus.REJECTED;
        this.rejectionReason = reason;
        this.reviewedAt = Instant.now();
    }

    private void requirePending() {
        if (status != SellerStatus.PENDING) {
            throw new BusinessException("SELLER_NOT_PENDING", "Sadece bekleyen başvurular değerlendirilebilir");
        }
    }

    private void applyDetails(String storeName, String description, String phone) {
        this.storeName = storeName;
        this.description = description;
        this.phone = phone;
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

    public String getStoreName() {
        return storeName;
    }

    public String getDescription() {
        return description;
    }

    public String getPhone() {
        return phone;
    }

    public SellerStatus getStatus() {
        return status;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}