package com.traveljournal.geography;

/** Geographic envelope used to keep interactive map actions within mainland Vietnam. */
public final class VietnamScope {
    public static final String COUNTRY = "Việt Nam";
    public static final double SOUTH = 8.18;
    public static final double NORTH = 23.39;
    public static final double WEST = 102.14;
    public static final double EAST = 109.47;

    private VietnamScope() {}

    public static boolean contains(double latitude, double longitude) {
        return latitude >= SOUTH && latitude <= NORTH && longitude >= WEST && longitude <= EAST;
    }
}
