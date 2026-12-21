package com.traveljournal.destination;

import com.traveljournal.search.SearchIndexService;
import com.traveljournal.geography.VietnamScope;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController @RequestMapping("/api/v1/discovery/destinations")
public class DestinationSearchController {
    private final SearchIndexService search;
    private final DestinationRepository destinations;
    private final DestinationFavoriteRepository favorites;
    public DestinationSearchController(SearchIndexService search, DestinationRepository destinations, DestinationFavoriteRepository favorites) {
        this.search = search; this.destinations = destinations; this.favorites = favorites;
    }

    public record ResultPage(List<DestinationController.DestinationView> results, long total, int page, int size,
                             List<SearchIndexService.FacetValue> categories, List<SearchIndexService.FacetValue> cities,
                             List<SearchIndexService.FacetValue> countries, List<SearchIndexService.FacetValue> tags,
                             List<SearchIndexService.FacetValue> wards, List<SearchIndexService.FacetValue> dishes) {}

    @GetMapping("/search") @Transactional(readOnly = true)
    public ResultPage find(@RequestParam(required = false) String q,
                           @RequestParam(required = false) String city,
                           @RequestParam(required = false) String country,
                           @RequestParam(required = false) String category,
                           @RequestParam(required = false) String tag,
                           @RequestParam(required = false) String ward,
                           @RequestParam(required = false) String dish,
                           @RequestParam(required = false) Double latitude,
                           @RequestParam(required = false) Double longitude,
                           @RequestParam(required = false) Double radiusKm,
                           @RequestParam(required = false) Double north,
                           @RequestParam(required = false) Double south,
                           @RequestParam(required = false) Double east,
                           @RequestParam(required = false) Double west,
                           @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int page,
                           @RequestParam(defaultValue = "12") @Min(1) @Max(50) int size,
                           @RequestParam(defaultValue = "relevance") String sort,
                           Authentication auth) {
        validateGeo(latitude, longitude, radiusKm, north, south, east, west);
        if (latitude != null && !VietnamScope.contains(latitude, longitude)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Destination search is limited to Vietnam");
        if (!List.of("relevance", "name").contains(sort.toLowerCase())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sort must be relevance or name");
        var indexPage = search.searchDestinations(clean(q), clean(city), VietnamScope.COUNTRY, clean(category) == null ? null : clean(category).toUpperCase(), clean(tag), clean(ward), clean(dish),
                latitude, longitude, radiusKm, north, south, east, west, page, size, sort);
        var rows = destinations.findByIdInOrderByCountryAscCityAscNameAsc(indexPage.ids().stream().map(UUID::fromString).toList()).stream().collect(Collectors.toMap(d -> d.getId().toString(), d -> d));
        Set<UUID> favoriteIds = favoriteIds(auth);
        List<DestinationController.DestinationView> result = indexPage.ids().stream().map(rows::get).filter(java.util.Objects::nonNull)
                .map(d -> new DestinationController.DestinationView(d.getId().toString(), d.getName(), d.getDescription(), d.getEditorialReview(), d.getRecommendedMenu(), d.getAddress(), d.getCity(), d.getWard(), d.getCountry(), d.getCategory(), d.getLatitude(), d.getLongitude(), d.getTags(), d.getImageUrl(), d.getSource(), favoriteIds.contains(d.getId()))).toList();
        return new ResultPage(result, indexPage.total(), page, size, indexPage.categories(), indexPage.cities(), indexPage.countries(), indexPage.tags(), indexPage.wards(), indexPage.dishes());
    }

    @GetMapping("/suggest") @Transactional(readOnly = true)
    public List<DestinationController.DestinationView> suggest(@RequestParam String q, Authentication auth) {
        if (q == null || q.trim().length() < 2) return List.of();
        List<String> ids = search.suggestDestinations(q.trim(), VietnamScope.COUNTRY);
        Map<String, Destination> rows = destinations.findByIdInOrderByCountryAscCityAscNameAsc(ids.stream().map(UUID::fromString).toList()).stream().collect(Collectors.toMap(d -> d.getId().toString(), d -> d));
        Set<UUID> favoriteIds = favoriteIds(auth);
        return ids.stream().map(rows::get).filter(java.util.Objects::nonNull)
                .map(d -> new DestinationController.DestinationView(d.getId().toString(), d.getName(), d.getDescription(), d.getEditorialReview(), d.getRecommendedMenu(), d.getAddress(), d.getCity(), d.getWard(), d.getCountry(), d.getCategory(), d.getLatitude(), d.getLongitude(), d.getTags(), d.getImageUrl(), d.getSource(), favoriteIds.contains(d.getId()))).toList();
    }

    private Set<UUID> favoriteIds(Authentication auth) {
        if (auth == null || !(auth.getPrincipal() instanceof UUID userId)) return Set.of();
        return favorites.findByUserId(userId).stream().map(DestinationFavorite::getDestinationId).collect(Collectors.toSet());
    }

    static void validateGeo(Double latitude, Double longitude, Double radius, Double north, Double south, Double east, Double west) {
        boolean hasLatLon = latitude != null || longitude != null;
        if (hasLatLon && (latitude == null || longitude == null || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Latitude and longitude must both be valid coordinates");
        if (radius != null && (latitude == null || radius <= 0 || radius > 20000)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Radius requires coordinates and must be between 0 and 20000 km");
        boolean hasBounds = north != null || south != null || east != null || west != null;
        if (hasBounds && (north == null || south == null || east == null || west == null || north < -90 || north > 90 || south < -90 || south > 90 || east < -180 || east > 180 || west < -180 || west > 180 || north < south)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Bounding box coordinates are invalid");
    }
    private String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }
}
