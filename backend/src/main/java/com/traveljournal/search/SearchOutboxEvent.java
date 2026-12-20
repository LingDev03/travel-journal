package com.traveljournal.search;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "search_outbox")
public class SearchOutboxEvent {
    public static final int MAX_ATTEMPTS = 10;
    @Id private UUID id;
    @Column(name = "entity_type", nullable = false, length = 40) private String entityType;
    @Column(name = "entity_id", nullable = false) private UUID entityId;
    @Column(nullable = false, length = 20) private String operation;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "processed_at") private Instant processedAt;
    @Column(name = "next_attempt_at", nullable = false) private Instant nextAttemptAt;
    @Column(nullable = false) private int attempts;
    @Column(name = "last_error", length = 1000) private String lastError;
    protected SearchOutboxEvent() {}
    public SearchOutboxEvent(String entityType, UUID entityId, String operation) {
        this.id = UUID.randomUUID(); this.entityType = entityType; this.entityId = entityId; this.operation = operation;
        this.createdAt = Instant.now(); this.nextAttemptAt = createdAt; this.attempts = 0;
    }
    public void processed() { this.processedAt = Instant.now(); this.lastError = null; }
    public void failed(Throwable failure) {
        this.attempts++;
        String message = failure.getMessage() == null ? failure.getClass().getSimpleName() : failure.getMessage();
        this.lastError = message.substring(0, Math.min(1000, message.length()));
        long delay = Math.min(3600, 1L << Math.min(attempts, 12));
        this.nextAttemptAt = Instant.now().plusSeconds(delay);
    }
    public void retry() { this.attempts = 0; this.lastError = null; this.nextAttemptAt = Instant.now(); }
    public UUID getId() { return id; } public String getEntityType() { return entityType; }
    public UUID getEntityId() { return entityId; } public String getOperation() { return operation; }
    public Instant getCreatedAt() { return createdAt; } public Instant getProcessedAt() { return processedAt; }
    public Instant getNextAttemptAt() { return nextAttemptAt; } public int getAttempts() { return attempts; }
    public String getLastError() { return lastError; }
}
