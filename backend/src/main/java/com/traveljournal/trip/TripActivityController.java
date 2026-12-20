package com.traveljournal.trip;

import java.util.List;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/trips/{tripId}/activity-feed")
public class TripActivityController {
    private final TripService trips;
    private final TripActivityService feed;

    public TripActivityController(TripService trips, TripActivityService feed) { this.trips = trips; this.feed = feed; }

    @GetMapping
    public List<TripActivityService.FeedItem> list(@PathVariable UUID tripId,
            @RequestParam(defaultValue = "30") int limit, Authentication authentication) {
        trips.requireTrip(tripId, (UUID) authentication.getPrincipal());
        return feed.list(tripId, limit);
    }
}
