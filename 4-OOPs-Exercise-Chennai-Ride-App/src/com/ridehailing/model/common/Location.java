package com.ridehailing.model.common;

import java.util.Objects;

public final class Location {
    private static final double EARTH_RADIUS_KM = 6371.0;

    private final String name;
    private final double latitude;
    private final double longitude;

    public Location(String name, double latitude, double longitude) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Location name cannot be blank");
        }
        this.name = name.trim();
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public String getName() {
        return name;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public double distanceTo(Location other) {
        Objects.requireNonNull(other, "Destination location cannot be null");
        double lat1Rad = Math.toRadians(this.latitude);
        double lat2Rad = Math.toRadians(other.latitude);
        double deltaLat = Math.toRadians(other.latitude - this.latitude);
        double deltaLon = Math.toRadians(other.longitude - this.longitude);

        double a = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2)
                + Math.cos(lat1Rad) * Math.cos(lat2Rad)
                * Math.sin(deltaLon / 2) * Math.sin(deltaLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_KM * c;
    }

    public boolean isWithinKm(Location other, double maxKm) {
        return distanceTo(other) <= maxKm;
    }

    public boolean isWithinMeters(Location other, double maxMeters) {
        return (distanceTo(other) * 1000.0) <= maxMeters;
    }

    public Location pointTowards(Location dest, double fraction, String newName) {
        Objects.requireNonNull(dest, "Destination cannot be null");
        if (fraction < 0.0 || fraction > 1.0) {
            throw new IllegalArgumentException("Fraction must be between 0.0 and 1.0");
        }
        double newLat = this.latitude + fraction * (dest.latitude - this.latitude);
        double newLon = this.longitude + fraction * (dest.longitude - this.longitude);
        return new Location(newName, newLat, newLon);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Location other)) return false;
        return Double.compare(this.latitude, other.latitude) == 0
                && Double.compare(this.longitude, other.longitude) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(latitude, longitude);
    }

    @Override
    public String toString() {
        return String.format("%s (%.4f, %.4f)", name, latitude, longitude);
    }
}
