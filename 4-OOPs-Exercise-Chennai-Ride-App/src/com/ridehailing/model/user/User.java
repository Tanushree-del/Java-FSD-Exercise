package com.ridehailing.model.user;

import com.ridehailing.model.common.Location;
import java.util.Objects;
import java.util.regex.Pattern;

public abstract class User {
    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+91 \\d{5} \\d{5}$");

    private final String id;
    private final String name;
    private final String phone;
    private Location location;
    private int ratingCount;
    private int ratingTotal;

    protected User(String id, String name, String phone, Location initialLocation) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("User ID cannot be blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name cannot be blank");
        }
        if (phone == null || !PHONE_PATTERN.matcher(phone.trim()).matches()) {
            throw new IllegalArgumentException("Phone must match '+91 98401 23456' format: " + phone);
        }
        this.id = id.trim();
        this.name = name.trim();
        this.phone = phone.trim();
        this.location = Objects.requireNonNull(initialLocation, "Initial location cannot be null");
        this.ratingCount = 0;
        this.ratingTotal = 0;
    }

    protected User(String id, String name, String phone, Location initialLocation, int initialRatingCount, int initialRatingTotal) {
        this(id, name, phone, initialLocation);
        if (initialRatingCount < 0 || initialRatingTotal < 0) {
            throw new IllegalArgumentException("Initial ratings cannot be negative");
        }
        this.ratingCount = initialRatingCount;
        this.ratingTotal = initialRatingTotal;
    }

    public abstract String getRole();

    public final String getId() {
        return id;
    }

    public final String getName() {
        return name;
    }

    public final String getPhone() {
        return phone;
    }

    public final Location getLocation() {
        return location;
    }

    protected final void moveTo(Location newLocation) {
        this.location = Objects.requireNonNull(newLocation, "New location cannot be null");
    }

    public final void receiveRating(int stars) {
        if (stars < 1 || stars > 5) {
            throw new IllegalArgumentException("Rating stars must be between 1 and 5");
        }
        this.ratingCount++;
        this.ratingTotal += stars;
    }

    public final int getRatingCount() {
        return ratingCount;
    }

    public final double getAverageRating() {
        return ratingCount == 0 ? 0.0 : (double) ratingTotal / ratingCount;
    }

    @Override
    public final boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof User other)) return false;
        return id.equals(other.id);
    }

    @Override
    public final int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        String ratingStr = ratingCount == 0 ? "No ratings" : String.format("%.2f★ (%d)", getAverageRating(), ratingCount);
        return String.format("%s [%s] %s (%s)", getRole(), id, name, ratingStr);
    }
}

