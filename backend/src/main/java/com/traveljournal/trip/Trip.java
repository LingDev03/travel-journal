package com.traveljournal.trip;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "trips")
public class Trip {
    public enum Type { PERSONAL, GROUP }
    public enum Visibility { PRIVATE, SHARED }
    public enum Status { PLANNING, UPCOMING, ONGOING, COMPLETED, ARCHIVED, CANCELLED }
    @Id private UUID id;
    @Column(name = "owner_id", nullable = false) private UUID ownerId;
    @Column(nullable = false, length = 120) private String name;
    @Column(length = 2000) private String description;
    @Column(nullable = false, length = 200) private String destination;
    @Column(name = "start_date", nullable = false) private LocalDate startDate;
    @Column(name = "end_date", nullable = false) private LocalDate endDate;
    @Enumerated(EnumType.STRING) @Column(name = "trip_type", nullable = false, length = 20) private Type tripType;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private Visibility visibility;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private Status status;
    @Column(precision = 14, scale = 2) private BigDecimal budget;
    @Column(nullable = false, length = 3) private String currency;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected Trip() {}
    public Trip(UUID ownerId, String name, String description, String destination, LocalDate startDate, LocalDate endDate,
                Type tripType, Visibility visibility, BigDecimal budget, String currency) {
        this.id = UUID.randomUUID(); this.ownerId = ownerId; this.name = name; this.description = description;
        this.destination = destination; this.startDate = startDate; this.endDate = endDate; this.tripType = tripType;
        this.visibility = visibility; this.status = Status.PLANNING; this.budget = budget; this.currency = currency;
    }
    @PrePersist void created() { createdAt = Instant.now(); updatedAt = createdAt; }
    @PreUpdate void updated() { updatedAt = Instant.now(); }
    public void update(String name, String description, String destination, LocalDate startDate, LocalDate endDate,
                       Visibility visibility, BigDecimal budget, String currency) {
        this.name = name; this.description = description; this.destination = destination; this.startDate = startDate;
        this.endDate = endDate; this.visibility = visibility; this.budget = budget; this.currency = currency;
    }
    public void archive() { this.status = Status.ARCHIVED; }
    public boolean refreshStatus(LocalDate today) {
        if (status == Status.ARCHIVED || status == Status.CANCELLED) return false;
        Status next = today.isAfter(endDate) ? Status.COMPLETED : today.isBefore(startDate) ? Status.UPCOMING : Status.ONGOING;
        if (status == next) return false;
        status = next; return true;
    }
    public UUID getId() { return id; } public UUID getOwnerId() { return ownerId; } public String getName() { return name; }
    public String getDescription() { return description; } public String getDestination() { return destination; }
    public LocalDate getStartDate() { return startDate; } public LocalDate getEndDate() { return endDate; }
    public Type getTripType() { return tripType; } public Visibility getVisibility() { return visibility; }
    public Status getStatus() { return status; } public BigDecimal getBudget() { return budget; }
    public String getCurrency() { return currency; } public Instant getCreatedAt() { return createdAt; }
}
