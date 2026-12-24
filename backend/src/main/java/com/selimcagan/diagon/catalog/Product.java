package com.selimcagan.diagon.catalog;

import com.selimcagan.diagon.common.exception.BusinessException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Satıcının ürünü. Varyantlar bu sınıf üzerinden eklenir ve birlikte kaydedilir.
 */
@Entity
@Table(name = "products", schema = "catalog")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Ürünün sahibi; satıcının (Keycloak kullanıcısının) kimliği. Sonradan değişmez. */
    @Column(name = "seller_id", nullable = false, updatable = false)
    private UUID sellerId;

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    /**
     * Ana kategori dışında listelendiği kategoriler (ör. unisex ürün iki cinsiyetin altında).
     * Az sayıda olduğu için ürünle birlikte yüklenir; satıcı formu bunları değiştirmez.
     * Listelerde 50 ürününki tek sorguda okunur.
     */
    @ElementCollection(fetch = FetchType.EAGER)
    @BatchSize(size = 50)
    @CollectionTable(name = "product_extra_categories", schema = "catalog",
            joinColumns = @JoinColumn(name = "product_id"))
    @Column(name = "category_id")
    private Set<UUID> extraCategoryIds = new HashSet<>();

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "description", length = 2000)
    private String description;

    /** Kategoriye göre değişen özellikler; veritabanında JSONB sütununda durur. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "attributes", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> attributes = new HashMap<>();

    @Column(name = "active", nullable = false)
    private boolean active = true;

    /** Admin satıştan kaldırdıysa true; bu üründe satışa açma yetkisi sadece admindedir. */
    @Column(name = "blocked_by_admin", nullable = false)
    private boolean blockedByAdmin;

    /** Ürün görselinin yolu (ör. /images/products/nova-x5.webp); görseli olmayan üründe null. */
    @Column(name = "image_url", length = 300)
    private String imageUrl;

    /** Ürün kaydedilince varyantları da kaydedilir; listeden çıkan varyant silinir. */
    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC")
    private List<ProductVariant> variants = new ArrayList<>();

    /**
     * Satıcı ve admin ürünü aynı anda değiştirirse ikincisi hata alır (iyimser kilit); örneğin
     * satıcının kaydı, admin'in az önce koyduğu engeli kaldıramaz.
     */
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** JPA'nın veritabanından okurken kullandığı boş constructor. */
    protected Product() {
    }

    public Product(UUID sellerId, UUID categoryId, String name, String description,
                   Map<String, Object> attributes, String imageUrl) {
        this.sellerId = sellerId;
        update(categoryId, name, description, attributes, imageUrl, true);
    }

    /** Satıcının düzenlemesi. Admin'in kaldırdığı ürün düzenlenebilir ama satışa açılamaz (409). */
    public void update(UUID categoryId, String name, String description,
                       Map<String, Object> attributes, String imageUrl, boolean active) {
        if (active && blockedByAdmin) {
            throw new BusinessException("PRODUCT_BLOCKED",
                    "Bu ürünü yönetici satıştan kaldırdı, yeniden satışa açamazsınız");
        }
        this.categoryId = categoryId;
        this.name = name;
        this.description = description;
        this.attributes = attributes == null ? new HashMap<>() : new HashMap<>(attributes);
        this.imageUrl = imageUrl == null || imageUrl.isBlank() ? null : imageUrl.strip();
        this.active = active;
    }

    /** Admin ürünü satıştan kaldırır; satıcı geri açamaz. */
    public void block() {
        this.blockedByAdmin = true;
        this.active = false;
    }

    /** Admin ürünü yeniden satışa açar, engel kalkar. */
    public void unblock() {
        this.blockedByAdmin = false;
        this.active = true;
    }

    public ProductVariant addVariant(String sku, String name, BigDecimal price, Map<String, Object> attributes) {
        ProductVariant variant = new ProductVariant(this, sku, name, price, attributes);
        variants.add(variant);
        markChanged();
        return variant;
    }

    /** Varyant ürün üzerinden değiştirilir; böylece ürünün sürümü de artar. */
    public void updateVariant(ProductVariant variant, String sku, String name, BigDecimal price,
                              Map<String, Object> attributes) {
        variant.update(sku, name, price, attributes);
        markChanged();
    }

    /**
     * Hibernate sadece varyantı değişen ürünün satırını güncellemez; sürüm artmaz ve aynı anda yapılan başka
     * bir değişiklik fark edilmezdi. Ürünün kendi alanı da değişince sürüm kontrolü varyantları da kapsar.
     */
    private void markChanged() {
        this.updatedAt = Instant.now();
    }

    public Optional<ProductVariant> findVariant(UUID variantId) {
        return variants.stream()
                .filter(variant -> variant.getId().equals(variantId))
                .findFirst();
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

    public UUID getSellerId() {
        return sellerId;
    }

    public UUID getCategoryId() {
        return categoryId;
    }

    public Set<UUID> getExtraCategoryIds() {
        return Collections.unmodifiableSet(extraCategoryIds);
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public Map<String, Object> getAttributes() {
        return Collections.unmodifiableMap(attributes);
    }

    public boolean isActive() {
        return active;
    }

    public boolean isBlockedByAdmin() {
        return blockedByAdmin;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    /** Dışarıya salt okunur liste; varyant eklemek için addVariant kullanılır. */
    public List<ProductVariant> getVariants() {
        return Collections.unmodifiableList(variants);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
