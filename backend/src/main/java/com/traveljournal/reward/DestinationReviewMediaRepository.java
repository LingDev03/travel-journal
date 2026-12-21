package com.traveljournal.reward;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DestinationReviewMediaRepository extends JpaRepository<DestinationReviewMedia, UUID> {
    List<DestinationReviewMedia> findByReviewIdOrderByCreatedAtAsc(UUID reviewId);
    List<DestinationReviewMedia> findByReviewIdInOrderByCreatedAtAsc(Collection<UUID> reviewIds);
}
