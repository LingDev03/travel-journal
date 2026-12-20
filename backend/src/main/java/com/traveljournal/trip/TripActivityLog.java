package com.traveljournal.trip;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "trip_activity_logs")
public class TripActivityLog {
    @Id private UUID id;
    @Column(name = "trip_id", nullable = false) private UUID tripId;
    @Column(name = "actor_id", nullable = false) private UUID actorId;
    @Column(nullable = false, length = 60) private String action;
    @Column(name = "entity_type", nullable = false, length = 40) private String entityType;
    @Column(name = "entity_id") private UUID entityId;
    @JdbcTypeCode(SqlTypes.JSON) @Column(nullable = false, columnDefinition = "jsonb") private Map<String, Object> metadata;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected TripActivityLog() {}
    public TripActivityLog(UUID tripId, UUID actorId, String action, String entityType, UUID entityId, Map<String, Object> metadata) {
        this.id = UUID.randomUUID(); this.tripId = tripId; this.actorId = actorId; this.action = action;
        this.entityType = entityType; this.entityId = entityId; this.metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getTripId() { return tripId; }
    public UUID getActorId() { return actorId; }
    public String getAction() { return action; }
    public String getEntityType() { return entityType; }
    public UUID getEntityId() { return entityId; }
    public Map<String, Object> getMetadata() { return metadata; }
    public Instant getCreatedAt() { return createdAt; }
}
