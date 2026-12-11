package com.ridehailing.model.common;

import com.ridehailing.exception.OutOfServiceAreaException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

public final class ServiceArea {
    private static final double MIN_LAT = 12.80;
    private static final double MAX_LAT = 13.20;
    private static final double MIN_LON = 80.00;
    private static final double MAX_LON = 80.32;

    private static final List<Location> HOTSPOTS = List.of(
            ChennaiPlaces.CHENNAI_CENTRAL,
            ChennaiPlaces.KOYAMBEDU,
            ChennaiPlaces.CHENNAI_AIRPORT
    );

    private static final List<Location> CONGESTED_ZONES = List.of(
            ChennaiPlaces.T_NAGAR,
            ChennaiPlaces.KOYAMBEDU,
            ChennaiPlaces.PERUNGUDI,
            ChennaiPlaces.SHOLINGANALLUR
    );

    private ServiceArea() {
    }

    public static boolean isInside(Location loc) {
        Objects.requireNonNull(loc, "Location cannot be null");
        return loc.getLatitude() >= MIN_LAT && loc.getLatitude() <= MAX_LAT
                && loc.getLongitude() >= MIN_LON && loc.getLongitude() <= MAX_LON;
    }

    public static void validateTrip(Location pickup, Location drop) throws OutOfServiceAreaException {
        if (!isInside(pickup)) {
            throw new OutOfServiceAreaException("Pickup location is outside Chennai Metro: " + pickup.getName());
        }
        if (!isInside(drop)) {
            throw new OutOfServiceAreaException("Drop location is outside Chennai Metro: " + drop.getName());
        }
    }

    public static boolean isHotspot(Location loc) {
        Objects.requireNonNull(loc, "Location cannot be null");
        return HOTSPOTS.stream().anyMatch(h -> h.isWithinKm(loc, 1.5));
    }

    public static boolean isCongestedZone(Location loc) {
        Objects.requireNonNull(loc, "Location cannot be null");
        return CONGESTED_ZONES.stream().anyMatch(c -> c.isWithinKm(loc, 3.0));
    }

    public static boolean isPeakHour(LocalDateTime time) {
        Objects.requireNonNull(time, "Time cannot be null");
        int hour = time.getHour();
        boolean morningPeak = (hour >= 8 && hour < 11);
        boolean eveningPeak = (hour >= 17 && hour < 21);
        return morningPeak || eveningPeak;
    }
}
