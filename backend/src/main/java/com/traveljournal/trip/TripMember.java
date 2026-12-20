package com.traveljournal.trip;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "trip_members")
public class TripMember {
    public enum Role { OWNER, ADMIN, MEMBER }
    public enum Status { ACTIVE, LEFT, REMOVED }
    @Id private UUID id;
    @Column(name = "trip_id", nullable = false) private UUID tripId;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private Role role;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private Status status;
    @Column(name = "joined_at", nullable = false) private Instant joinedAt;
    protected TripMember() {}
    public TripMember(UUID tripId, UUID userId, Role role) { this.id = UUID.randomUUID(); this.tripId = tripId; this.userId = userId; this.role = role; this.status = Status.ACTIVE; this.joinedAt = Instant.now(); }
    public UUID getId() { return id; } public UUID getTripId() { return tripId; } public UUID getUserId() { return userId; }
    public Role getRole() { return role; } public Status getStatus() { return status; }
    public void setRole(Role role) { this.role = role; } public void remove() { this.status = Status.REMOVED; } public void leave() { this.status = Status.LEFT; }
    public void reactivate(Role role) { this.role = role; this.status = Status.ACTIVE; this.joinedAt = Instant.now(); }
}
