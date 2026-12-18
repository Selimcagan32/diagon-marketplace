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

import java.text.Normalizer;
import java.time.Instant;
import java.util.Locale;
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

    /** Mağaza sayfasının adresi (/magaza/<slug>); mağaza adından üretilir. */
    @Column(name = "slug", nullable = false, length = 120)
    private String slug;

    @Column(name = "city", length = 50)
    private String city;

    @Column(name = "logo_url", length = 300)
    private String logoUrl;

    /** Markanın kendi mağazası mı; sadece veriyle (migration) işaretlenir. */
    @Column(name = "official", nullable = false)
    private boolean official;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SellerStatus status;

    @Column(name = "rejection_reason")
    private String rejectionReason;

    /** Admin'in başvuruyu onayladığı ya da reddettiği an. */
    /** Başvuranın adı ve e-postası, başvuru anındaki halleriyle; eski kayıtlarda boştur. */
    @Column(name = "applicant_name", length = 200)
    private String applicantName;

    @Column(name = "applicant_email", length = 255)
    private String applicantEmail;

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

    /** Başvuranın iletişim bilgisi; her başvuruda (yeniden başvuruda da) güncellenir. */
    public void recordApplicant(String name, String email) {
        this.applicantName = name;
        this.applicantEmail = email;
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

    /** Mağaza ayarları; ad değişmez (adres ondan üretilir). Boş metinler kaydedilmez, alan temizlenir. */
    public void updateStore(String description, String city, String logoUrl) {
        this.description = blankToNull(description);
        this.city = blankToNull(city);
        this.logoUrl = blankToNull(logoUrl);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private void applyDetails(String storeName, String description, String phone) {
        this.storeName = storeName;
        String slug = slugOf(storeName);
        // Adında hiç harf ya da rakam yoksa kimlikten bir adres üretilir.
        this.slug = slug.isEmpty() ? "magaza-" + id.toString().substring(0, 8) : slug;
        this.description = description;
        this.phone = phone;
    }

    /**
     * Mağaza adından adres parçası: "Koçtaş" → "koctas", "Samsung Türkiye" → "samsung-turkiye".
     * Türkçe harfler sadeleşir, harf ve rakam dışındaki her şey tek tireye döner (V26 ile aynı kural).
     */
    static String slugOf(String storeName) {
        String turkish = storeName.replace('ı', 'i').replace('İ', 'i');
        // Kalan aksanlı harfler (ç, ğ, ö, ş, ü, â) harf + işaret olarak ayrılır, işaret atılır.
        String plain = Normalizer.normalize(turkish, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String slug = plain.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        return slug.length() > 120 ? slug.substring(0, 120) : slug;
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

    public String getApplicantName() {
        return applicantName;
    }

    public String getApplicantEmail() {
        return applicantEmail;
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

    public String getSlug() {
        return slug;
    }

    public String getCity() {
        return city;
    }

    public String getLogoUrl() {
        return logoUrl;
    }

    public boolean isOfficial() {
        return official;
    }
}