package com.traveljournal.itinerary;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.UUID;

@Entity @Table(name = "activities")
public class Activity {
    @Id private UUID id;
    @Column(name = "itinerary_day_id", nullable = false) private UUID itineraryDayId;
    @Column(name = "location_id") private UUID locationId;
    @Column(nullable = false, length = 160) private String title;
    @Column(length = 2000) private String description;
    @Column(name = "start_time") private LocalTime startTime;
    @Column(name = "end_time") private LocalTime endTime;
    @Column(nullable = false, length = 40) private String category;
    @Column(name = "estimated_cost", precision = 14, scale = 2) private BigDecimal estimatedCost;
    @Column(length = 1000) private String notes;
    @Column(name = "created_by", nullable = false) private UUID createdBy;
    @Column(name = "sort_order", nullable = false) private int sortOrder;
    protected Activity() {}
    public Activity(UUID dayId, UUID locationId, String title, String description, LocalTime startTime, LocalTime endTime,
                    String category, BigDecimal estimatedCost, String notes, UUID createdBy, int sortOrder) {
        this.id = UUID.randomUUID(); this.itineraryDayId = dayId; this.locationId = locationId; this.title = title;
        this.description = description; this.startTime = startTime; this.endTime = endTime; this.category = category;
        this.estimatedCost = estimatedCost; this.notes = notes; this.createdBy = createdBy; this.sortOrder = sortOrder;
    }
    public void update(UUID locationId, String title, String description, LocalTime startTime, LocalTime endTime,
                       String category, BigDecimal estimatedCost, String notes, int sortOrder) {
        this.locationId = locationId; this.title = title; this.description = description; this.startTime = startTime;
        this.endTime = endTime; this.category = category; this.estimatedCost = estimatedCost; this.notes = notes; this.sortOrder = sortOrder;
    }
    public void moveTo(UUID dayId) { this.itineraryDayId = dayId; }
    public UUID getId() { return id; } public UUID getItineraryDayId() { return itineraryDayId; } public UUID getLocationId() { return locationId; }
    public UUID getCreatedBy() { return createdBy; }
    public String getTitle() { return title; } public String getDescription() { return description; } public LocalTime getStartTime() { return startTime; }
    public LocalTime getEndTime() { return endTime; } public String getCategory() { return category; } public BigDecimal getEstimatedCost() { return estimatedCost; }
    public String getNotes() { return notes; } public int getSortOrder() { return sortOrder; }
}
