package com.traveljournal.itinerary;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;

@Entity @Table(name = "itinerary_days")
public class ItineraryDay {
    @Id private UUID id;
    @Column(name = "trip_id", nullable = false) private UUID tripId;
    @Column(nullable = false) private LocalDate date;
    @Column(length = 120) private String title;
    @Column(length = 1000) private String description;
    @Column(name = "sort_order", nullable = false) private int sortOrder;
    protected ItineraryDay() {}
    public ItineraryDay(UUID tripId, LocalDate date, String title, String description, int sortOrder) {
        this.id = UUID.randomUUID(); this.tripId = tripId; this.date = date; this.title = title; this.description = description; this.sortOrder = sortOrder;
    }
    public UUID getId() { return id; } public UUID getTripId() { return tripId; } public LocalDate getDate() { return date; }
    public String getTitle() { return title; } public String getDescription() { return description; } public int getSortOrder() { return sortOrder; }
}
