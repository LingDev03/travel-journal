package com.traveljournal.trip;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TripRepository extends JpaRepository<Trip, UUID> {
    @Query("select t from Trip t join TripMember m on m.tripId=t.id where m.userId=:userId and m.status=:status order by t.startDate desc")
    List<Trip> findVisibleTo(@Param("userId") UUID userId, @Param("status") TripMember.Status status);
    @Query("select t from Trip t join TripMember m on m.tripId=t.id where t.id=:tripId and m.userId=:userId and m.status=:status")
    Optional<Trip> findVisibleTrip(@Param("tripId") UUID tripId, @Param("userId") UUID userId, @Param("status") TripMember.Status status);
}
