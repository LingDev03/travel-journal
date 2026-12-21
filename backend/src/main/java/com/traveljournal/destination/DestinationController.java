package com.traveljournal.destination;

import com.traveljournal.itinerary.Location;
import com.traveljournal.itinerary.LocationRepository;
import com.traveljournal.search.SearchIndexService;
import com.traveljournal.trip.TripActivityService;
import com.traveljournal.trip.TripService;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/v1")
public class DestinationController {
    private final DestinationRepository destinations;
    private final DestinationFavoriteRepository favorites;
    private final TripService trips;
    private final LocationRepository locations;
    private final SearchIndexService search;
    private final TripActivityService activityFeed;

    public DestinationController(DestinationRepository destinations, DestinationFavoriteRepository favorites,
                                 TripService trips, LocationRepository locations, SearchIndexService search,
                                 TripActivityService activityFeed) {
        this.destinations = destinations; this.favorites = favorites; this.trips = trips;
        this.locations = locations; this.search = search; this.activityFeed = activityFeed;
    }

    public record DestinationView(String id, String name, String description, String editorialReview, String recommendedMenu, String address, String city, String ward,
                                  String country, String category, Double latitude, Double longitude,
                                  List<String> tags, String imageUrl, String source, boolean favorite) {}
    public record AddedLocation(String id, String tripId, String destinationId, String name) {}

    @GetMapping("/destinations") @Transactional(readOnly = true)
    public List<DestinationView> discover(@RequestParam(required = false) String q,
                                          @RequestParam(required = false) String city,
                                          @RequestParam(required = false) String country,
                                          @RequestParam(required = false) String category,
                                          Authentication auth) {
        UUID userId = uid(auth);
        return destinations.discover(clean(q), clean(city), clean(country), clean(category)).stream()
                .map(destination -> view(destination, favorites.existsByUserIdAndDestinationId(userId, destination.getId())))
                .toList();
    }

    @GetMapping("/destinations/favorites") @Transactional(readOnly = true)
    public List<DestinationView> listFavorites(Authentication auth) {
        UUID userId = uid(auth);
        List<UUID> ids = favorites.findByUserId(userId).stream().map(DestinationFavorite::getDestinationId).toList();
        return destinations.findByIdInOrderByCountryAscCityAscNameAsc(ids).stream().map(d -> view(d, true)).toList();
    }

    @GetMapping("/destinations/{destinationId}") @Transactional(readOnly = true)
    public DestinationView detail(@PathVariable UUID destinationId, Authentication auth) {
        Destination destination = requireDestination(destinationId);
        return view(destination, favorites.existsByUserIdAndDestinationId(uid(auth), destinationId));
    }

    @PostMapping("/destinations/{destinationId}/favorite") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional
    public void favorite(@PathVariable UUID destinationId, Authentication auth) {
        requireDestination(destinationId);
        UUID userId = uid(auth);
        if (!favorites.existsByUserIdAndDestinationId(userId, destinationId)) favorites.save(new DestinationFavorite(userId, destinationId));
    }

    @DeleteMapping("/destinations/{destinationId}/favorite") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional
    public void unfavorite(@PathVariable UUID destinationId, Authentication auth) {
        requireDestination(destinationId);
        favorites.deleteByUserIdAndDestinationId(uid(auth), destinationId);
    }

    @PostMapping("/trips/{tripId}/destinations/{destinationId}") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public AddedLocation addToTrip(@PathVariable UUID tripId, @PathVariable UUID destinationId, Authentication auth) {
        trips.requireTrip(tripId, uid(auth));
        Destination destination = requireDestination(destinationId);
        if (destination.getLatitude() == null || destination.getLongitude() == null) throw new ResponseStatusException(HttpStatus.CONFLICT, "This destination has no verified coordinates yet");
        Location location = locations.save(new Location(tripId, destination.getName(), destination.getAddress(),
                destination.getLatitude(), destination.getLongitude(), destination.getCategory(), uid(auth)));
        search.indexLocation(location);
        activityFeed.record(tripId, uid(auth), "LOCATION_ADDED", "location", location.getId(), java.util.Map.of("name", location.getName(), "destinationId", destinationId.toString()));
        return new AddedLocation(location.getId().toString(), tripId.toString(), destinationId.toString(), location.getName());
    }

    private Destination requireDestination(UUID id) {
        return destinations.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Destination not found"));
    }
    private DestinationView view(Destination d, boolean favorite) {
        return new DestinationView(d.getId().toString(), d.getName(), d.getDescription(), d.getEditorialReview(), d.getRecommendedMenu(), d.getAddress(), d.getCity(), d.getWard(),
                d.getCountry(), d.getCategory(), d.getLatitude(), d.getLongitude(), d.getTags(), d.getImageUrl(), d.getSource(), favorite);
    }
    private UUID uid(Authentication auth) { return (UUID) auth.getPrincipal(); }
    private String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }
}
