package com.traveljournal.reward;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "pearl_ledger")
public class PearlLedger {
    @Id private UUID id;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Column(nullable = false) private int amount;
    @Column(nullable = false, length = 20) private String reason;
    @Column(name = "ref_id", nullable = false, length = 80) private String refId;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    protected PearlLedger() {}
    public PearlLedger(UUID userId, int amount, String reason, String refId) {
        this.id = UUID.randomUUID(); this.userId = userId; this.amount = amount; this.reason = reason; this.refId = refId; this.createdAt = Instant.now();
    }
}
