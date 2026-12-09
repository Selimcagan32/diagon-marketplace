package com.selimcagan.diagon.stock;

import com.selimcagan.diagon.common.exception.BusinessException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Bir varyantın stoğu. quantity depodaki toplam adettir; reserved ödemesi beklenen
 * siparişlere ayrılmış kısımdır. Satılabilir adet ikisinin farkıdır.
 */
@Entity
@Table(name = "stocks", schema = "stock")
public class Stock {

    /** Varyant kimliği; her varyantın en fazla bir stok kaydı olur. */
    @Id
    @Column(name = "variant_id", nullable = false, updatable = false)
    private UUID variantId;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "reserved", nullable = false)
    private int reserved;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** JPA'nın veritabanından okurken kullandığı boş constructor. */
    protected Stock() {
    }

    public Stock(UUID variantId, int quantity) {
        this.variantId = variantId;
        this.reserved = 0;
        changeQuantity(quantity);
    }

    /**
     * Satıcı depodaki toplam adedi günceller. Ayrılmış adedin altına inilemez;
     * yoksa ödemesi beklenen siparişler karşılıksız kalırdı.
     */
    public void changeQuantity(int newQuantity) {
        if (newQuantity < 0) {
            throw new IllegalArgumentException("Stok adedi negatif olamaz");
        }
        if (newQuantity < reserved) {
            throw new BusinessException("STOCK_BELOW_RESERVED",
                    "Stok, siparişlere ayrılmış " + reserved + " adedin altına düşürülemez");
        }
        this.quantity = newQuantity;
    }

    public int available() {
        return quantity - reserved;
    }

    public boolean canReserve(int amount) {
        return amount > 0 && amount <= available();
    }

    /** Sipariş anında adet ayrılır; depodaki toplam henüz değişmez. */
    void reserve(int amount) {
        if (!canReserve(amount)) {
            throw new BusinessException("INSUFFICIENT_STOCK", "Yeterli stok yok");
        }
        this.reserved += amount;
    }

    /** Ödeme geldi: ayrılan adet depodan çıkar. */
    void commitReserved(int amount) {
        requireReserved(amount);
        this.reserved -= amount;
        this.quantity -= amount;
    }

    /** Sipariş iptal edildi ya da süre doldu: ayrılan adet tekrar satılabilir olur. */
    void releaseReserved(int amount) {
        requireReserved(amount);
        this.reserved -= amount;
    }

    private void requireReserved(int amount) {
        if (amount <= 0 || amount > reserved) {
            throw new IllegalStateException("Ayrılmış adetten fazlası işlenemez");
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

    public UUID getVariantId() {
        return variantId;
    }

    public int getQuantity() {
        return quantity;
    }

    public int getReserved() {
        return reserved;
    }
}
