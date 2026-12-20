package com.traveljournal.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.traveljournal.user.UserRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class TripServiceTest {
    private TripMemberRepository members;
    private TripService trips;
    private final UUID tripId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        members = mock(TripMemberRepository.class);
        trips = new TripService(mock(TripRepository.class), members, mock(TripInvitationRepository.class), mock(UserRepository.class), mock(TripActivityService.class));
    }

    @Test
    void onlyOwnerAndAdminCanManageATrip() {
        assertTrue(trips.canManage(new TripMember(tripId, userId, TripMember.Role.OWNER)));
        assertTrue(trips.canManage(new TripMember(tripId, userId, TripMember.Role.ADMIN)));
        assertFalse(trips.canManage(new TripMember(tripId, userId, TripMember.Role.MEMBER)));
    }

    @Test
    void memberCannotPerformManagerActions() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> trips.requireManager(new TripMember(tripId, userId, TripMember.Role.MEMBER)));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
    }

    @Test
    void inaccessibleTripIsReportedAsNotFound() {
        when(members.findByTripIdAndUserId(tripId, userId)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> trips.requireMember(tripId, userId));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    @Test
    void activeMemberIsReturnedForAuthorizedTrip() {
        TripMember member = new TripMember(tripId, userId, TripMember.Role.MEMBER);
        when(members.findByTripIdAndUserId(tripId, userId)).thenReturn(Optional.of(member));

        assertSame(member, trips.requireMember(tripId, userId));
    }
}
