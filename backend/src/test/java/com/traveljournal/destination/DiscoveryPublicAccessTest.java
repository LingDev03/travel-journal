package com.traveljournal.destination;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.traveljournal.config.ApiRequestIdFilter;
import com.traveljournal.config.SecurityConfig;
import com.traveljournal.itinerary.LocationRepository;
import com.traveljournal.search.SearchIndexService;
import com.traveljournal.security.JwtAuthenticationFilter;
import com.traveljournal.security.JwtService;
import com.traveljournal.trip.TripActivityService;
import com.traveljournal.trip.TripService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {DestinationSearchController.class, DestinationController.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, ApiRequestIdFilter.class})
class DiscoveryPublicAccessTest {
    @Autowired MockMvc mvc;
    @MockBean SearchIndexService search;
    @MockBean DestinationRepository destinations;
    @MockBean DestinationFavoriteRepository favorites;
    @MockBean TripService trips;
    @MockBean LocationRepository locations;
    @MockBean TripActivityService activityFeed;

    @BeforeEach
    void stubEmptyCatalog() {
        when(search.searchDestinations(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), anyInt(), anyInt(), any()))
                .thenReturn(new SearchIndexService.DestinationIndexPage(List.of(), 0, 0, 12, List.of(), List.of(), List.of(), List.of(), List.of(), List.of()));
        when(search.suggestDestinations(any(), any())).thenReturn(List.of());
        when(destinations.findByIdInOrderByCountryAscCityAscNameAsc(any())).thenReturn(List.of());
    }

    @Test
    void guestsCanSearchAndSuggestDestinations() throws Exception {
        mvc.perform(get("/api/v1/discovery/destinations/search"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results").isArray());
        mvc.perform(get("/api/v1/discovery/destinations/suggest").param("q", "pho"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void favoritesStillRequireAuthentication() throws Exception {
        mvc.perform(get("/api/v1/destinations/favorites"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}
