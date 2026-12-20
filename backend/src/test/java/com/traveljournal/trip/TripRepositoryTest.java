package com.traveljournal.trip;

import static org.assertj.core.api.Assertions.assertThat;

import com.traveljournal.user.User;
import com.traveljournal.user.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@DataJpaTest
@Testcontainers(disabledWithoutDocker = true)
class TripRepositoryTest {
    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired private TripRepository trips;
    @Autowired private TripMemberRepository members;
    @Autowired private UserRepository users;

    @Test
    void visibleTripQueriesReturnOnlyActiveMemberships() {
        User owner = users.save(new User("owner@example.test", "not-used-in-this-test", "Owner"));
        User member = users.save(new User("member@example.test", "not-used-in-this-test", "Member"));
        Trip trip = trips.save(new Trip(owner.getId(), "Weekend", "", "Da Lat",
                LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 12), Trip.Type.GROUP,
                Trip.Visibility.SHARED, new BigDecimal("2000000"), "VND"));
        members.save(new TripMember(trip.getId(), owner.getId(), TripMember.Role.OWNER));
        members.save(new TripMember(trip.getId(), member.getId(), TripMember.Role.MEMBER));

        assertThat(trips.findVisibleTo(member.getId(), TripMember.Status.ACTIVE))
                .extracting(Trip::getId).containsExactly(trip.getId());
        assertThat(trips.findVisibleTrip(trip.getId(), member.getId(), TripMember.Status.ACTIVE)).isPresent();
        assertThat(trips.findVisibleTrip(trip.getId(), UUID.randomUUID(), TripMember.Status.ACTIVE)).isEmpty();
    }
}
