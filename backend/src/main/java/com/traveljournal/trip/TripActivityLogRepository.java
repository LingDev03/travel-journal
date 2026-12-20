package com.traveljournal.trip;

import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TripActivityLogRepository extends JpaRepository<TripActivityLog, UUID> {
    java.util.List<TripActivityLog> findByTripIdOrderByCreatedAtDescIdDesc(UUID tripId, Pageable pageable);
}
