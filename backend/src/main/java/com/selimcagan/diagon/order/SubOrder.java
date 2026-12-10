package com.selimcagan.diagon.order;

import com.selimcagan.diagon.common.exception.BusinessException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.BatchSize;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Ana siparişin tek bir satıcıya düşen kısmı. Satıcı sadece kendi alt siparişini görür ve yönetir.
 */
@Entity
@Table(name = "sub_orders", schema = "orders")
public class SubOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, updatable = false)
    private Order order;

    /** Satıcının (Keycloak kullanıcısının) kimliği. */
    @Column(name = "seller_id", nullable = false, updatable = false)
    private UUID sellerId;

    /** Mağaza adı sipariş anındaki haliyle. */
    @Column(name = "seller_name", nullable = false, updatable = false, length = 100)
    private String sellerName;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private OrderStatus status;

    @Column(name = "subtotal", nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    /** Sipariş anındaki komisyon oranı; sonradan değişmez. */
    @Column(name = "commission_rate", nullable = false, updatable = false, precision = 5, scale = 4)
    private BigDecimal commissionRate;

    /** Platformun payı: alt toplam × oran, kuruşa yuvarlanmış. */
    @Column(name = "commission_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal commissionAmount = BigDecimal.ZERO;

    /** Satıcıya ödenecek tutar: alt toplam − komisyon. */
    @Column(name = "seller_payout", nullable = false, precision = 12, scale = 2)
    private BigDecimal sellerPayout = BigDecimal.ZERO;

    /** Kalemler alt siparişle birlikte kaydedilir. Birden çok alt siparişin kalemleri tek sorguda yüklenir. */
    @OneToMany(mappedBy = "subOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("productName ASC")
    @BatchSize(size = 50)
    private List<OrderItem> items = new ArrayList<>();

    /** Satıcı ve sistem durumu aynı anda değiştirirse ikincisi hata alır (iyimser kilit). */
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** JPA'nın veritabanından okurken kullandığı boş constructor. */
    protected SubOrder() {
    }

    /** Alt siparişler sadece Order.addSubOrder ile oluşur. */
    SubOrder(Order order, UUID sellerId, String sellerName, BigDecimal commissionRate) {
        this.order = order;
        this.sellerId = sellerId;
        this.sellerName = sellerName;
        this.commissionRate = commissionRate;
        this.status = OrderStatus.CREATED;
    }

    /** Kalemi ekler; alt toplam, komisyon ve satıcı payı yeniden hesaplanır. */
    public OrderItem addItem(UUID variantId, UUID productId, String productName, String variantName,
                             String imageUrl, BigDecimal unitPrice, int quantity) {
        OrderItem item = new OrderItem(this, variantId, productId, productName, variantName,
                imageUrl, unitPrice, quantity);
        items.add(item);
        subtotal = subtotal.add(item.getLineTotal());
        // Para hesabında double kullanılmaz (0.1 + 0.2 != 0.3); BigDecimal ve açık yuvarlama kuralı kullanılır.
        commissionAmount = subtotal.multiply(commissionRate).setScale(2, RoundingMode.HALF_UP);
        sellerPayout = subtotal.subtract(commissionAmount);
        order.recalculateTotal();
        return item;
    }

    /** Ana sipariş ödenince ya da iptal edilince Order tarafından çağrılır. */
    void transitionTo(OrderStatus next) {
        status = status.transitionTo(next);
    }

    /**
     * Satıcının alt siparişi ilerletmesi: hazırlanıyor, kargoda, teslim edildi.
     * Satıcı ödeme ya da iptal durumunu elle veremez; geçersiz geçiş 409 döner.
     * Ana siparişin durumu alt siparişlere göre güncellenir.
     */
    public void advanceBySeller(OrderStatus next) {
        if (next != OrderStatus.PREPARING && next != OrderStatus.SHIPPED && next != OrderStatus.DELIVERED) {
            throw new BusinessException("INVALID_STATUS_TRANSITION",
                    "Satıcı alt siparişi sadece PREPARING, SHIPPED ya da DELIVERED yapabilir");
        }
        transitionTo(next);
        order.syncStatusFromSubOrders();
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

    public Order getOrder() {
        return order;
    }

    public UUID getSellerId() {
        return sellerId;
    }

    public String getSellerName() {
        return sellerName;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getCommissionRate() {
        return commissionRate;
    }

    public BigDecimal getCommissionAmount() {
        return commissionAmount;
    }

    public BigDecimal getSellerPayout() {
        return sellerPayout;
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
