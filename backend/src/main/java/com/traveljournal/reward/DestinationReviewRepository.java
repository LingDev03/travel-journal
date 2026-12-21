package com.traveljournal.reward;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DestinationReviewRepository extends JpaRepository<DestinationReview, UUID> {
    Optional<DestinationReview> findByUserIdAndDestinationId(UUID userId, UUID destinationId);
    Page<DestinationReview> findByDestinationIdOrderByCreatedAtDesc(UUID destinationId, Pageable pageable);
}
