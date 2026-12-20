package com.traveljournal.trip;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "trip_invitations")
public class TripInvitation {
    public enum Status { PENDING, ACCEPTED, DECLINED, EXPIRED, REVOKED }
    @Id private UUID id;
    @Column(name = "trip_id", nullable = false) private UUID tripId;
    @Column(nullable = false, length = 320) private String email;
    @Column(name = "token_hash", nullable = false, length = 64) private String tokenHash;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private TripMember.Role role;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private Status status;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "invited_by", nullable = false) private UUID invitedBy;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    protected TripInvitation() {}
    public TripInvitation(UUID tripId, String email, String tokenHash, TripMember.Role role, UUID invitedBy) {
        this.id = UUID.randomUUID(); this.tripId = tripId; this.email = email; this.tokenHash = tokenHash; this.role = role;
        this.invitedBy = invitedBy; this.status = Status.PENDING; this.createdAt = Instant.now(); this.expiresAt = createdAt.plusSeconds(7 * 24 * 60 * 60);
    }
    public boolean isUsable() { return status == Status.PENDING && expiresAt.isAfter(Instant.now()); }
    public void accept() { status = Status.ACCEPTED; } public void decline() { status = Status.DECLINED; }
    public boolean expireIfElapsed() { if (status == Status.PENDING && !expiresAt.isAfter(Instant.now())) { status = Status.EXPIRED; return true; } return false; }
    public UUID getId() { return id; } public UUID getTripId() { return tripId; } public String getEmail() { return email; }
    public String getTokenHash() { return tokenHash; } public TripMember.Role getRole() { return role; }
    public Status getStatus() { return status; } public Instant getExpiresAt() { return expiresAt; }
}
