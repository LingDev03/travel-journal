package com.traveljournal.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class TripInvitationTest {
    @Test
    void elapsedPendingInvitationMovesToExpiredOnce() {
        TripInvitation invitation = new TripInvitation(UUID.randomUUID(), "guest@example.test", "hashed-token",
                TripMember.Role.MEMBER, UUID.randomUUID());
        ReflectionTestUtils.setField(invitation, "expiresAt", Instant.now().minusSeconds(1));

        assertTrue(invitation.expireIfElapsed());
        assertEquals(TripInvitation.Status.EXPIRED, invitation.getStatus());
        assertFalse(invitation.expireIfElapsed());
    }
}
