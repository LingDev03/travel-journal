package com.traveljournal.reward;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "destination_reviews")
public class DestinationReview {
    @Id private UUID id;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Column(name = "destination_id", nullable = false) private UUID destinationId;
    @Column(nullable = false, length = 2000) private String content;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    protected DestinationReview() {}
    public DestinationReview(UUID userId, UUID destinationId, String content) {
        this.id = UUID.randomUUID(); this.userId = userId; this.destinationId = destinationId; this.content = content; this.createdAt = Instant.now();
    }
    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getDestinationId() { return destinationId; }
    public String getContent() { return content; }
    public Instant getCreatedAt() { return createdAt; }
}
