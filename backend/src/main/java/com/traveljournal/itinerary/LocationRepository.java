package com.traveljournal.itinerary;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LocationRepository extends JpaRepository<Location, UUID> {
    List<Location> findByTripIdOrderByNameAsc(UUID tripId);
    List<Location> findByTripIdInOrderByNameAsc(List<UUID> tripIds);
    List<Location> findByTripIdAndNameContainingIgnoreCaseOrderByNameAsc(UUID tripId, String name);
    Optional<Location> findByIdAndTripId(UUID id, UUID tripId);
}
