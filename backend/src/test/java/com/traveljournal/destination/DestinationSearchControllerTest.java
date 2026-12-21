package com.traveljournal.destination;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class DestinationSearchControllerTest {
    @Test
    void acceptsValidRadiusAndBoundingBoxTogether() {
        assertThatCode(() -> DestinationSearchController.validateGeo(16.0, 108.0, 100.0, 18.0, 14.0, 111.0, 105.0))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsRadiusWithoutCoordinates() {
        assertThatThrownBy(() -> DestinationSearchController.validateGeo(null, null, 50.0, null, null, null, null))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Radius requires coordinates");
    }

    @Test
    void rejectsInvertedBoundingBox() {
        assertThatThrownBy(() -> DestinationSearchController.validateGeo(null, null, null, 10.0, 20.0, 110.0, 100.0))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Bounding box coordinates are invalid");
    }
}
