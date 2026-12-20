package com.traveljournal.journal;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MediaRepository extends JpaRepository<Media,UUID> {
    List<Media> findByTripIdOrderByCreatedAtDesc(UUID tripId);
    Optional<Media> findByIdAndTripId(UUID id,UUID tripId);
}
