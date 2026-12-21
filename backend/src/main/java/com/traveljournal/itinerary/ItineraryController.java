package com.traveljournal.itinerary;

import com.traveljournal.trip.Trip;
import com.traveljournal.trip.TripService;
import com.traveljournal.trip.TripActivityService;
import com.traveljournal.search.SearchIndexService;
import com.traveljournal.geography.VietnamScope;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/v1")
public class ItineraryController {
    private final TripService trips; private final ItineraryDayRepository days; private final ActivityRepository activities; private final LocationRepository locations; private final SearchIndexService search; private final TripActivityService activityFeed;
    public ItineraryController(TripService trips, ItineraryDayRepository days, ActivityRepository activities, LocationRepository locations, SearchIndexService search, TripActivityService activityFeed) {
        this.trips = trips; this.days = days; this.activities = activities; this.locations = locations; this.search = search; this.activityFeed = activityFeed;
    }
    public record DayRequest(@NotNull LocalDate date, @Size(max=120) String title, @Size(max=1000) String description, Integer sortOrder) {}
    public record LocationRequest(@NotBlank @Size(max=200) String name, @Size(max=400) String address,
            @NotNull Double latitude, @NotNull Double longitude, @Size(max=40) String category) {}
    public record ActivityRequest(UUID dayId, UUID locationId, @NotBlank @Size(max=160) String title,
            @Size(max=2000) String description, LocalTime startTime, LocalTime endTime,
            @Size(max=40) String category, @DecimalMin("0.00") BigDecimal estimatedCost,
            @Size(max=1000) String notes, Integer sortOrder) {}
    public record LocationView(String id, String name, String address, double latitude, double longitude, String category) {
        static LocationView from(Location l) { return new LocationView(l.getId().toString(), l.getName(), l.getAddress(), l.getLatitude(), l.getLongitude(), l.getCategory()); }
    }
    public record ActivityView(String id, String dayId, String locationId, String title, String description,
            LocalTime startTime, LocalTime endTime, String category, BigDecimal estimatedCost, String notes,
            int sortOrder, LocationView location, boolean timeConflict) {}
    public record DayView(String id, LocalDate date, String title, String description, int sortOrder, List<ActivityView> activities) {}

    @GetMapping("/trips/{tripId}/itinerary") @Transactional(readOnly = true)
    public List<DayView> itinerary(@PathVariable UUID tripId, Authentication auth) {
        trips.requireTrip(tripId, userId(auth));
        var tripDays = days.findByTripIdOrderByDateAscSortOrderAsc(tripId);
        var activitiesByDay = activities.findByItineraryDayIdInOrderBySortOrderAscStartTimeAsc(tripDays.stream().map(ItineraryDay::getId).toList()).stream().collect(java.util.stream.Collectors.groupingBy(Activity::getItineraryDayId));
        return tripDays.stream().map(day -> {
            var dayActivities = activitiesByDay.getOrDefault(day.getId(), List.of());
            return new DayView(day.getId().toString(), day.getDate(), day.getTitle(), day.getDescription(), day.getSortOrder(), dayActivities.stream().map(activity -> activityView(activity, dayActivities)).toList());
        }).toList();
    }
    @PostMapping("/trips/{tripId}/itinerary/days") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public DayView addDay(@PathVariable UUID tripId, @Valid @RequestBody DayRequest request, Authentication auth) {
        Trip trip = trips.requireTrip(tripId, userId(auth));
        if (request.sortOrder() != null && request.sortOrder() < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sort order cannot be negative");
        if (request.date().isBefore(trip.getStartDate()) || request.date().isAfter(trip.getEndDate())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Itinerary day must fall within the trip dates");
        if (days.findByTripIdAndDate(tripId, request.date()).isPresent()) throw new ResponseStatusException(HttpStatus.CONFLICT, "This itinerary day already exists");
        int order = request.sortOrder() == null ? days.findByTripIdOrderByDateAscSortOrderAsc(tripId).size() : request.sortOrder();
        ItineraryDay day = days.save(new ItineraryDay(tripId, request.date(), clean(request.title()), clean(request.description()), order));
        activityFeed.record(tripId, userId(auth), "ITINERARY_DAY_ADDED", "itinerary_day", day.getId(), java.util.Map.of("date", day.getDate().toString(), "title", day.getTitle() == null ? "" : day.getTitle()));
        return new DayView(day.getId().toString(), day.getDate(), day.getTitle(), day.getDescription(), day.getSortOrder(), List.of());
    }
    @DeleteMapping("/itinerary/days/{dayId}") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional
    public void deleteDay(@PathVariable UUID dayId, Authentication auth) {
        ItineraryDay day = days.findById(dayId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Itinerary day not found"));
        trips.requireTrip(day.getTripId(), userId(auth)); activities.findByItineraryDayIdOrderBySortOrderAscStartTimeAsc(dayId).forEach(activity -> search.deleteActivity(activity.getId())); days.delete(day); activityFeed.record(day.getTripId(), userId(auth), "ITINERARY_DAY_DELETED", "itinerary_day", dayId, java.util.Map.of("date", day.getDate().toString()));
    }
    @GetMapping("/trips/{tripId}/locations") @Transactional(readOnly = true)
    public List<LocationView> listLocations(@PathVariable UUID tripId, @RequestParam(required=false) String q, Authentication auth) {
        trips.requireTrip(tripId, userId(auth));
        var result = q == null || q.isBlank() ? locations.findByTripIdOrderByNameAsc(tripId) : locations.findByTripIdAndNameContainingIgnoreCaseOrderByNameAsc(tripId, q.trim());
        return result.stream().map(LocationView::from).toList();
    }
    @PostMapping("/trips/{tripId}/locations") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public LocationView addLocation(@PathVariable UUID tripId, @Valid @RequestBody LocationRequest request, Authentication auth) {
        trips.requireTrip(tripId, userId(auth));
        if (!VietnamScope.contains(request.latitude(), request.longitude())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Địa điểm phải nằm trong phạm vi hỗ trợ tại Việt Nam");
        Location place = locations.save(new Location(tripId, request.name().trim(), clean(request.address()), request.latitude(), request.longitude(), request.category() == null ? "OTHER" : request.category().toUpperCase(), userId(auth)));
        activityFeed.record(tripId, userId(auth), "LOCATION_ADDED", "location", place.getId(), java.util.Map.of("name", place.getName()));
        search.indexLocation(place); return LocationView.from(place);
    }
    @PostMapping("/itinerary/days/{dayId}/activities") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public ActivityView addActivity(@PathVariable UUID dayId, @Valid @RequestBody ActivityRequest request, Authentication auth) {
        ItineraryDay day = days.findById(dayId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Itinerary day not found"));
        trips.requireTrip(day.getTripId(), userId(auth)); validateTimes(request.startTime(), request.endTime());
        Location location = validateLocation(day.getTripId(), request.locationId());
        int order = request.sortOrder() == null ? activities.findByItineraryDayIdOrderBySortOrderAscStartTimeAsc(dayId).size() : request.sortOrder();
        Activity activity = activities.save(new Activity(dayId, location == null ? null : location.getId(), request.title().trim(), clean(request.description()), request.startTime(), request.endTime(), category(request.category()), request.estimatedCost(), clean(request.notes()), userId(auth), order));
        activityFeed.record(day.getTripId(), userId(auth), "ACTIVITY_ADDED", "activity", activity.getId(), java.util.Map.of("title", activity.getTitle(), "date", day.getDate().toString()));
        search.indexActivity(activity, day); return activityView(activity, activities.findByItineraryDayIdOrderBySortOrderAscStartTimeAsc(dayId));
    }
    @PutMapping("/activities/{activityId}") @Transactional
    public ActivityView updateActivity(@PathVariable UUID activityId, @Valid @RequestBody ActivityRequest request, Authentication auth) {
        Activity activity = activities.findById(activityId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Activity not found"));
        ItineraryDay currentDay = days.findById(activity.getItineraryDayId()).orElseThrow(); trips.requireTrip(currentDay.getTripId(), userId(auth));
        ItineraryDay targetDay = request.dayId() == null ? currentDay : days.findByIdAndTripId(request.dayId(), currentDay.getTripId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Target day must belong to the same trip"));
        if (request.sortOrder() != null && request.sortOrder() < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sort order cannot be negative");
        validateTimes(request.startTime(), request.endTime()); Location location = validateLocation(currentDay.getTripId(), request.locationId());
        int order = request.sortOrder() == null ? activity.getSortOrder() : request.sortOrder();
        activity.update(location == null ? null : location.getId(), request.title().trim(), clean(request.description()), request.startTime(), request.endTime(), category(request.category()), request.estimatedCost(), clean(request.notes()), order);
        if (!targetDay.getId().equals(currentDay.getId())) activity.moveTo(targetDay.getId());
        activity = activities.save(activity);
        search.indexActivity(activity, targetDay);
        activityFeed.record(currentDay.getTripId(), userId(auth), "ACTIVITY_UPDATED", "activity", activity.getId(), java.util.Map.of("title", activity.getTitle(), "date", targetDay.getDate().toString()));
        return activityView(activity, activities.findByItineraryDayIdOrderBySortOrderAscStartTimeAsc(targetDay.getId()));
    }
    @DeleteMapping("/activities/{activityId}") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional
    public void deleteActivity(@PathVariable UUID activityId, Authentication auth) {
        Activity activity = activities.findById(activityId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Activity not found"));
        ItineraryDay day = days.findById(activity.getItineraryDayId()).orElseThrow(); trips.requireTrip(day.getTripId(), userId(auth)); activityFeed.record(day.getTripId(), userId(auth), "ACTIVITY_DELETED", "activity", activityId, java.util.Map.of("title", activity.getTitle())); activities.delete(activity); search.deleteActivity(activityId);
    }
    private ActivityView activityView(Activity activity, List<Activity> siblings) {
        LocationView location = activity.getLocationId() == null ? null : locations.findById(activity.getLocationId()).map(LocationView::from).orElse(null);
        boolean conflict = activity.getStartTime() != null && siblings.stream().anyMatch(other -> !other.getId().equals(activity.getId()) && other.getStartTime() != null && other.getEndTime() != null && activity.getEndTime() != null && activity.getStartTime().isBefore(other.getEndTime()) && activity.getEndTime().isAfter(other.getStartTime()));
        return new ActivityView(activity.getId().toString(), activity.getItineraryDayId().toString(), activity.getLocationId() == null ? null : activity.getLocationId().toString(), activity.getTitle(), activity.getDescription(), activity.getStartTime(), activity.getEndTime(), activity.getCategory(), activity.getEstimatedCost(), activity.getNotes(), activity.getSortOrder(), location, conflict);
    }
    private Location validateLocation(UUID tripId, UUID locationId) {
        if (locationId == null) return null;
        return locations.findByIdAndTripId(locationId, tripId).orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Location must belong to the same trip"));
    }
    private void validateTimes(LocalTime start, LocalTime end) {
        if ((start == null) != (end == null)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Start and end time must both be provided");
        if (start != null && !end.isAfter(start)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End time must be after start time");
    }
    private String category(String value) { return value == null || value.isBlank() ? "OTHER" : value.trim().toUpperCase(); }
    private String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private UUID userId(Authentication auth) { return (UUID) auth.getPrincipal(); }
}
