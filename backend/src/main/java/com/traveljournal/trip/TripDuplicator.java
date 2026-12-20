package com.traveljournal.trip;

import com.traveljournal.itinerary.Activity;
import com.traveljournal.itinerary.ActivityRepository;
import com.traveljournal.itinerary.ItineraryDay;
import com.traveljournal.itinerary.ItineraryDayRepository;
import com.traveljournal.itinerary.Location;
import com.traveljournal.itinerary.LocationRepository;
import com.traveljournal.search.SearchIndexService;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TripDuplicator {
    private final TripRepository trips;
    private final TripMemberRepository members;
    private final LocationRepository locations;
    private final ItineraryDayRepository days;
    private final ActivityRepository activities;
    private final TripActivityService activityFeed;
    private final SearchIndexService search;

    public TripDuplicator(TripRepository trips, TripMemberRepository members, LocationRepository locations,
            ItineraryDayRepository days, ActivityRepository activities, TripActivityService activityFeed, SearchIndexService search) {
        this.trips = trips; this.members = members; this.locations = locations; this.days = days;
        this.activities = activities; this.activityFeed = activityFeed; this.search = search;
    }

    @Transactional
    public Trip duplicate(Trip source, UUID actorId) {
        String copyName = source.getName().length() <= 113 ? source.getName() + " (bản sao)" : source.getName().substring(0, 113) + " (bản sao)";
        Trip copy = trips.save(new Trip(actorId, copyName, source.getDescription(), source.getDestination(),
                source.getStartDate(), source.getEndDate(), source.getTripType(), source.getVisibility(), source.getBudget(), source.getCurrency()));
        members.save(new TripMember(copy.getId(), actorId, TripMember.Role.OWNER));

        Map<UUID, UUID> placeIds = new HashMap<>();
        for (Location place : locations.findByTripIdOrderByNameAsc(source.getId())) {
            Location cloned = locations.save(new Location(copy.getId(), place.getName(), place.getAddress(), place.getLatitude(),
                    place.getLongitude(), place.getCategory(), actorId));
            search.indexLocation(cloned);
            placeIds.put(place.getId(), cloned.getId());
        }
        for (ItineraryDay day : days.findByTripIdOrderByDateAscSortOrderAsc(source.getId())) {
            ItineraryDay clonedDay = days.save(new ItineraryDay(copy.getId(), day.getDate(), day.getTitle(), day.getDescription(), day.getSortOrder()));
            for (Activity activity : activities.findByItineraryDayIdOrderBySortOrderAscStartTimeAsc(day.getId())) {
                UUID clonedPlaceId = activity.getLocationId() == null ? null : placeIds.get(activity.getLocationId());
                Activity clonedActivity = activities.save(new Activity(clonedDay.getId(), clonedPlaceId, activity.getTitle(), activity.getDescription(),
                        activity.getStartTime(), activity.getEndTime(), activity.getCategory(), activity.getEstimatedCost(),
                        activity.getNotes(), actorId, activity.getSortOrder()));
                search.indexActivity(clonedActivity, clonedDay);
            }
        }
        activityFeed.record(copy.getId(), actorId, "TRIP_DUPLICATED", "trip", copy.getId(), Map.of("sourceTripId", source.getId().toString()));
        return copy;
    }
}
