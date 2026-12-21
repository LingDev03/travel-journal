package com.traveljournal.reward;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "destination_checkins") @IdClass(DestinationCheckin.Key.class)
public class DestinationCheckin {
    @Id @Column(name = "user_id") private UUID userId;
    @Id @Column(name = "destination_id") private UUID destinationId;
    @Column(name = "review_id", nullable = false) private UUID reviewId;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    protected DestinationCheckin() {}
    public DestinationCheckin(UUID userId, UUID destinationId, UUID reviewId) {
        this.userId = userId; this.destinationId = destinationId; this.reviewId = reviewId; this.createdAt = Instant.now();
    }
    public UUID getUserId() { return userId; }
    public UUID getDestinationId() { return destinationId; }
    public UUID getReviewId() { return reviewId; }
    public Instant getCreatedAt() { return createdAt; }
    public static class Key implements Serializable {
        private UUID userId; private UUID destinationId;
        public Key() {}
        public Key(UUID userId, UUID destinationId) { this.userId = userId; this.destinationId = destinationId; }
        @Override public boolean equals(Object other) { return other instanceof Key key && java.util.Objects.equals(userId, key.userId) && java.util.Objects.equals(destinationId, key.destinationId); }
        @Override public int hashCode() { return java.util.Objects.hash(userId, destinationId); }
    }
}
