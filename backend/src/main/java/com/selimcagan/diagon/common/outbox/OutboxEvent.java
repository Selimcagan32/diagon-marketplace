package com.selimcagan.diagon.common.outbox;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.ColumnTransformer;

import java.time.Instant;
import java.util.UUID;

/**
 * Kafka'ya gönderilmeyi bekleyen bir olay. publishedAt boşsa henüz gönderilmemiştir;
 * failedAt doluysa gönderilemediği için kenara ayrılmıştır ve artık denenmez.
 */
@Entity
@Table(name = "events", schema = "outbox")
public class OutboxEvent {

    /** Olayın kimliği; Kafka mesajına da başlık olarak eklenir, tüketici tekrar gelen olayı bununla tanır. */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Gönderim sırası; veritabanının artan sayacından gelir, yeni olay her zaman daha büyük numara alır. */
    @Column(name = "position", insertable = false, updatable = false)
    private Long position;

    @Column(name = "topic", nullable = false, updatable = false, length = 100)
    private String topic;

    @Column(name = "message_key", nullable = false, updatable = false, length = 100)
    private String messageKey;

    /** Olayın JSON gövdesi; Kafka'ya olduğu gibi gider. Veritabanında JSONB olarak saklanır. */
    @ColumnTransformer(write = "?::jsonb")
    @Column(name = "payload", nullable = false, updatable = false, columnDefinition = "jsonb")
    private String payload;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "failed_at")
    private Instant failedAt;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "last_error", length = 500)
    private String lastError;

    /** JPA'nın veritabanından okurken kullandığı boş constructor. */
    protected OutboxEvent() {
    }

    OutboxEvent(String topic, String messageKey, String payload) {
        this.topic = topic;
        this.messageKey = messageKey;
        this.payload = payload;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Long getPosition() {
        return position;
    }

    public String getTopic() {
        return topic;
    }

    public String getMessageKey() {
        return messageKey;
    }

    public String getPayload() {
        return payload;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public Instant getFailedAt() {
        return failedAt;
    }

    public int getAttempts() {
        return attempts;
    }

    public String getLastError() {
        return lastError;
    }
}
