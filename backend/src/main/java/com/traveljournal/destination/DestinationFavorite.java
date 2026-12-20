package com.traveljournal.destination;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.UUID;

@Entity @Table(name = "destination_favorites") @IdClass(DestinationFavorite.Key.class)
public class DestinationFavorite {
    @Id @Column(name = "user_id") private UUID userId;
    @Id @Column(name = "destination_id") private UUID destinationId;
    protected DestinationFavorite() {}
    public DestinationFavorite(UUID userId, UUID destinationId) { this.userId = userId; this.destinationId = destinationId; }
    public UUID getUserId() { return userId; }
    public UUID getDestinationId() { return destinationId; }
    public static class Key implements Serializable {
        private UUID userId; private UUID destinationId;
        public Key() {}
        public Key(UUID userId, UUID destinationId) { this.userId = userId; this.destinationId = destinationId; }
        @Override public boolean equals(Object other) { return other instanceof Key key && java.util.Objects.equals(userId, key.userId) && java.util.Objects.equals(destinationId, key.destinationId); }
        @Override public int hashCode() { return java.util.Objects.hash(userId, destinationId); }
    }
}
