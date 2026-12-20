package com.traveljournal.itinerary;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItineraryDayRepository extends JpaRepository<ItineraryDay, UUID> {
    List<ItineraryDay> findByTripIdOrderByDateAscSortOrderAsc(UUID tripId);
    Optional<ItineraryDay> findByIdAndTripId(UUID id, UUID tripId);
    Optional<ItineraryDay> findByTripIdAndDate(UUID tripId, java.time.LocalDate date);
}
