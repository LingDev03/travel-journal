package com.traveljournal.itinerary;

import static org.assertj.core.api.Assertions.assertThat;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ActivityTest {
    @Test
    void movingActivityKeepsIdentityAndCreator() {
        UUID originalDay = UUID.randomUUID();
        UUID targetDay = UUID.randomUUID();
        UUID creator = UUID.randomUUID();
        Activity activity = new Activity(originalDay, null, "Museum", null, null, null, "CULTURE", null, null, creator, 0);
        UUID id = activity.getId();

        activity.moveTo(targetDay);

        assertThat(activity.getId()).isEqualTo(id);
        assertThat(activity.getItineraryDayId()).isEqualTo(targetDay);
        assertThat(activity.getCreatedBy()).isEqualTo(creator);
    }
}
