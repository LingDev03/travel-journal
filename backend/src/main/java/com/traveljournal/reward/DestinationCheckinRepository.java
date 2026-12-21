package com.traveljournal.reward;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DestinationCheckinRepository extends JpaRepository<DestinationCheckin, DestinationCheckin.Key> {
    boolean existsByUserIdAndDestinationId(UUID userId, UUID destinationId);
    long countByUserId(UUID userId);
    List<DestinationCheckin> findByUserIdOrderByCreatedAtDesc(UUID userId);
}
