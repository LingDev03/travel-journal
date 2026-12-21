package com.traveljournal.search;

import java.util.List;

public record SearchDocument(String id, String tripId, String type, String title, String text, String destination,
                             String category, String date, String privateOwnerId, String city, String country,
                             List<String> tags, Double latitude, Double longitude, String destinationId,
                             String address, String description, String imageUrl, String ward, List<String> dishes, GeoPoint location) {
    public record GeoPoint(Double lat, Double lon) {}
}
