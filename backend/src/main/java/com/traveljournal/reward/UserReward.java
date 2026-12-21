package com.traveljournal.reward;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "user_rewards") @IdClass(UserReward.Key.class)
public class UserReward {
    @Id @Column(name = "user_id") private UUID userId;
    @Id @Column(name = "item_id") private String itemId;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    protected UserReward() {}
    public UserReward(UUID userId, String itemId) { this.userId = userId; this.itemId = itemId; this.createdAt = Instant.now(); }
    public UUID getUserId() { return userId; }
    public String getItemId() { return itemId; }
    public static class Key implements Serializable {
        private UUID userId; private String itemId;
        public Key() {}
        public Key(UUID userId, String itemId) { this.userId = userId; this.itemId = itemId; }
        @Override public boolean equals(Object other) { return other instanceof Key key && java.util.Objects.equals(userId, key.userId) && java.util.Objects.equals(itemId, key.itemId); }
        @Override public int hashCode() { return java.util.Objects.hash(userId, itemId); }
    }
}
