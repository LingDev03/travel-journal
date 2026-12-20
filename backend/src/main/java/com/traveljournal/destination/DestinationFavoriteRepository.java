package com.traveljournal.destination;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DestinationFavoriteRepository extends JpaRepository<DestinationFavorite, DestinationFavorite.Key> {
    List<DestinationFavorite> findByUserId(UUID userId);
    boolean existsByUserIdAndDestinationId(UUID userId, UUID destinationId);
    void deleteByUserIdAndDestinationId(UUID userId, UUID destinationId);
}
