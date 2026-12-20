package com.traveljournal.itinerary;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "locations")
public class Location {
    @Id private UUID id;
    @Column(name = "trip_id", nullable = false) private UUID tripId;
    @Column(nullable = false, length = 200) private String name;
    @Column(length = 400) private String address;
    @Column(nullable = false) private double latitude;
    @Column(nullable = false) private double longitude;
    @Column(nullable = false, length = 40) private String category;
    @Column(name = "created_by", nullable = false) private UUID createdBy;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    protected Location() {}
    public Location(UUID tripId, String name, String address, double latitude, double longitude, String category, UUID createdBy) {
        this.id = UUID.randomUUID(); this.tripId = tripId; this.name = name; this.address = address; this.latitude = latitude;
        this.longitude = longitude; this.category = category; this.createdBy = createdBy; this.createdAt = Instant.now();
    }
    public UUID getId() { return id; } public UUID getTripId() { return tripId; } public String getName() { return name; }
    public String getAddress() { return address; } public double getLatitude() { return latitude; } public double getLongitude() { return longitude; }
    public String getCategory() { return category; }
}
