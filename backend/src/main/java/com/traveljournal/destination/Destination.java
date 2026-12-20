package com.traveljournal.destination;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Entity @Table(name = "destinations")
public class Destination {
    @Id private UUID id;
    @Column(nullable = false, length = 200) private String name;
    @Column(nullable = false, length = 1200) private String description;
    @Column(nullable = false, length = 400) private String address;
    @Column(nullable = false, length = 120) private String city;
    @Column(nullable = false, length = 120) private String country;
    @Column(nullable = false, length = 40) private String category;
    @Column(nullable = false) private double latitude;
    @Column(nullable = false) private double longitude;
    @Column(nullable = false, columnDefinition = "TEXT") private String tags;
    @Column(name = "image_url", length = 1000) private String imageUrl;
    @Column(nullable = false, length = 80) private String source;
    protected Destination() {}
    public UUID getId() { return id; } public String getName() { return name; }
    public String getDescription() { return description; } public String getAddress() { return address; }
    public String getCity() { return city; } public String getCountry() { return country; }
    public String getCategory() { return category; } public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public List<String> getTags() { return tags == null || tags.isBlank() ? List.of() : Arrays.stream(tags.split(",")).map(String::trim).filter(s -> !s.isBlank()).toList(); }
    public String getImageUrl() { return imageUrl; } public String getSource() { return source; }
}
