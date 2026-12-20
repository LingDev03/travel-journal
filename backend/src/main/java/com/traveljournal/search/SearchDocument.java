package com.traveljournal.search;

public record SearchDocument(String id, String tripId, String type, String title, String text, String destination,
                             String category, String date, String privateOwnerId, String city, String country,
                             String tags, Double latitude, Double longitude, String destinationId) {}
