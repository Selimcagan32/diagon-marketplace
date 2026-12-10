package com.selimcagan.diagon.order;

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
    SubOrder(Order order, UUID sellerId, String sellerName) {
        this.order = order;
        this.sellerId = sellerId;
        this.sellerName = sellerName;
        this.status = OrderStatus.CREATED;
    }

    /** Kalemi ekler ve alt toplamı günceller. */
    public OrderItem addItem(UUID variantId, UUID productId, String productName, String variantName,
                             String imageUrl, BigDecimal unitPrice, int quantity) {
        OrderItem item = new OrderItem(this, variantId, productId, productName, variantName,
                imageUrl, unitPrice, quantity);
        items.add(item);
        subtotal = subtotal.add(item.getLineTotal());
        order.recalculateTotal();
        return item;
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
