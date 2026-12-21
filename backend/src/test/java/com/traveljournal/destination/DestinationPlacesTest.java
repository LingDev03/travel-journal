package com.traveljournal.destination;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;

class DestinationPlacesTest {
    @Test
    void takesTheLastWardInTheAddress() {
        assertThat(DestinationPlaces.wardFromAddress("76 bàu cát 2, Phường Bảy Hiền, Thành phố Hồ Chí Minh")).isEqualTo("Phường Bảy Hiền");
        assertThat(DestinationPlaces.wardFromAddress("PICO PLAZA, 20 Cộng Hòa, Phường 12, Quận Tân Bình 1F2, Phường 4, Hồ Chí Minh")).isEqualTo("Phường 4");
        assertThat(DestinationPlaces.wardFromAddress("Phú Hậu, Huế")).isNull();
        assertThat(DestinationPlaces.wardFromAddress("12 Lê Lợi, phường 15, Hồ Chí Minh")).isEqualTo("Phường 15");
    }
}
