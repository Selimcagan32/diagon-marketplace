package com.selimcagan.diagon.order;

import com.selimcagan.diagon.common.exception.BusinessException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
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
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Ana sipariş: müşterinin tek seferde verdiği ve tek ödemeyle ödediği sipariş.
 * Her satıcı için bir alt sipariş içerir; alt siparişler ve kalemleri bu sınıf üzerinden eklenir
 * ve birlikte kaydedilir.
 */
@Entity
@Table(name = "orders", schema = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Siparişin sahibi; Keycloak'taki kullanıcı kimliği. */
    @Column(name = "customer_id", nullable = false, updatable = false)
    private UUID customerId;

    /** İstemcinin gönderdiği anahtar; müşteri başına benzersiz, aynı anahtar ikinci sipariş açmaz. */
    @Column(name = "idempotency_key", updatable = false, length = 100)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private OrderStatus status;

    /** Alt siparişlerin alt toplamlarının toplamı. */
    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Embedded
    private ShippingAddress shippingAddress;

    /** Alt siparişler siparişle birlikte kaydedilir. Bir sayfadaki siparişlerin alt siparişleri tek sorguda yüklenir. */
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sellerName ASC")
    @BatchSize(size = 50)
    private List<SubOrder> subOrders = new ArrayList<>();

    /** Sağlayıcının cevabı bekleniyor; bu sırada sipariş iptal edilemez ve ikinci ödeme başlamaz. */
    @Column(name = "payment_in_progress", nullable = false)
    private boolean paymentInProgress;

    /** Ödeme ve iptal aynı anda gelirse ikincisi hata alır (iyimser kilit). */
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** JPA'nın veritabanından okurken kullandığı boş constructor. */
    protected Order() {
    }

    /** Yeni sipariş her zaman CREATED başlar. */
    public Order(UUID customerId, String idempotencyKey, ShippingAddress shippingAddress) {
        this.customerId = customerId;
        this.idempotencyKey = idempotencyKey;
        this.shippingAddress = shippingAddress;
        this.status = OrderStatus.CREATED;
    }

    /** Bir satıcı için boş alt sipariş açar; kalemler SubOrder.addItem ile eklenir. */
    public SubOrder addSubOrder(UUID sellerId, String sellerName, BigDecimal commissionRate) {
        boolean exists = subOrders.stream().anyMatch(s -> s.getSellerId().equals(sellerId));
        if (exists) {
            throw new IllegalArgumentException("Bu satıcı için alt sipariş zaten var: " + sellerId);
        }
        SubOrder subOrder = new SubOrder(this, sellerId, sellerName, commissionRate);
        subOrders.add(subOrder);
        return subOrder;
    }

    public Optional<SubOrder> findSubOrder(UUID subOrderId) {
        return subOrders.stream()
                .filter(subOrder -> subOrder.getId().equals(subOrderId))
                .findFirst();
    }

    /** Ödeme başladı. Sadece CREATED siparişte ve süren başka ödeme yokken geçerlidir. */
    public void startPayment() {
        if (status != OrderStatus.CREATED) {
            throw new BusinessException("ORDER_NOT_PAYABLE", "Bu sipariş ödenemez, durumu: " + status);
        }
        requireNoPaymentInProgress();
        paymentInProgress = true;
    }

    /** Süren ödeme sonuçlandı; sipariş tekrar ödenebilir ya da iptal edilebilir. */
    public void endPayment() {
        paymentInProgress = false;
    }

    /** Ödeme geldi: sipariş ve bütün alt siparişler PAID olur. Sadece CREATED siparişte geçerlidir. */
    public void markPaid() {
        status = status.transitionTo(OrderStatus.PAID);
        endPayment();
        subOrders.forEach(s -> s.transitionTo(OrderStatus.PAID));
    }

    /**
     * İptal ya da süre doldu: sipariş ve bütün alt siparişler CANCELLED olur. Sadece CREATED siparişte geçerlidir.
     * Ödeme sürerken iptal edilemez: para çekilmiş olabilir.
     */
    public void cancel() {
        requireNoPaymentInProgress();
        status = status.transitionTo(OrderStatus.CANCELLED);
        subOrders.forEach(s -> s.transitionTo(OrderStatus.CANCELLED));
    }

    private void requireNoPaymentInProgress() {
        if (paymentInProgress) {
            throw new BusinessException("PAYMENT_IN_PROGRESS",
                    "Bu siparişin ödemesi sürüyor, sonucu bekleyip tekrar deneyin");
        }
    }

    /**
     * Ödemeden sonra ana sipariş en geride kalan alt siparişin durumunu alır.
     * Örnek: biri SHIPPED, diğeri PREPARING ise sipariş PREPARING; hepsi DELIVERED olunca sipariş DELIVERED.
     * Bir alt sipariş tek adım ilerlediği için en geridekinin durumu da en fazla bir adım ilerler.
     */
    void syncStatusFromSubOrders() {
        OrderStatus slowest = subOrders.stream()
                .map(SubOrder::getStatus)
                .min(Comparator.naturalOrder())
                .orElse(status);
        if (slowest != status) {
            status = status.transitionTo(slowest);
        }
    }

    /** Toplam her zaman alt toplamlardan hesaplanır; elle ayarlanmaz. */
    void recalculateTotal() {
        totalAmount = subOrders.stream()
                .map(SubOrder::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public int itemCount() {
        return subOrders.stream()
                .flatMap(s -> s.getItems().stream())
                .mapToInt(OrderItem::getQuantity)
                .sum();
    }

    /** Sipariş listesinde gösterilecek ilk birkaç ürün görseli; aynı görsel bir kez yer alır. */
    public List<String> previewImageUrls(int limit) {
        return subOrders.stream()
                .flatMap(s -> s.getItems().stream())
                .map(OrderItem::getImageUrl)
                .filter(Objects::nonNull)
                .distinct()
                .limit(limit)
                .toList();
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

    public UUID getCustomerId() {
        return customerId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public boolean isPaymentInProgress() {
        return paymentInProgress;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public ShippingAddress getShippingAddress() {
        return shippingAddress;
    }

    public List<SubOrder> getSubOrders() {
        return Collections.unmodifiableList(subOrders);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
