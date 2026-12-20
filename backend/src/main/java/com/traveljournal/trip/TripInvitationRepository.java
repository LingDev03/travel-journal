package com.traveljournal.trip;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TripInvitationRepository extends JpaRepository<TripInvitation, UUID> {
    Optional<TripInvitation> findByTokenHash(String tokenHash);
    boolean existsByTripIdAndEmailAndStatus(UUID tripId, String email, TripInvitation.Status status);
    Optional<TripInvitation> findByTripIdAndEmailAndStatus(UUID tripId, String email, TripInvitation.Status status);
}
