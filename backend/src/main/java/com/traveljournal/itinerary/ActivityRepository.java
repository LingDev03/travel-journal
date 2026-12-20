package com.traveljournal.itinerary;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActivityRepository extends JpaRepository<Activity, UUID> {
    List<Activity> findByItineraryDayIdInOrderBySortOrderAscStartTimeAsc(Collection<UUID> dayIds);
    List<Activity> findByItineraryDayIdOrderBySortOrderAscStartTimeAsc(UUID dayId);
}
