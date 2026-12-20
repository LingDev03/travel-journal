package com.traveljournal.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class TripStatusTest {
    @Test
    void datesDeriveUpcomingOngoingAndCompletedStatuses() {
        LocalDate today = LocalDate.of(2027, 3, 10);
        Trip trip = new Trip(java.util.UUID.randomUUID(), "Test", null, "Hue", today.plusDays(2), today.plusDays(4),
                Trip.Type.PERSONAL, Trip.Visibility.PRIVATE, null, "VND");

        trip.refreshStatus(today);
        assertEquals(Trip.Status.UPCOMING, trip.getStatus());
        trip.refreshStatus(today.plusDays(2));
        assertEquals(Trip.Status.ONGOING, trip.getStatus());
        trip.refreshStatus(today.plusDays(5));
        assertEquals(Trip.Status.COMPLETED, trip.getStatus());
    }

    @Test
    void archivedTripDoesNotChangeStatusWhenDatePasses() {
        Trip trip = new Trip(java.util.UUID.randomUUID(), "Test", null, "Hue", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 2),
                Trip.Type.PERSONAL, Trip.Visibility.PRIVATE, null, "VND");
        trip.archive();

        assertFalse(trip.refreshStatus(LocalDate.of(2027, 1, 3)));
        assertEquals(Trip.Status.ARCHIVED, trip.getStatus());
    }
}
