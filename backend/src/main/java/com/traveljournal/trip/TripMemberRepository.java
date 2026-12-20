package com.traveljournal.trip;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TripMemberRepository extends JpaRepository<TripMember, UUID> {
    Optional<TripMember> findByTripIdAndUserId(UUID tripId, UUID userId);
    List<TripMember> findByTripIdAndStatusOrderByJoinedAtAsc(UUID tripId, TripMember.Status status);
    List<TripMember> findByUserIdAndStatus(UUID userId, TripMember.Status status);
}
