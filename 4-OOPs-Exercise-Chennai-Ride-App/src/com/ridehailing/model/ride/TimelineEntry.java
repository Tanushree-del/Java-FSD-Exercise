package com.ridehailing.model.ride;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

public final class TimelineEntry {
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private final LocalDateTime timestamp;
    private final RideStatus status;
    private final String note;

    public TimelineEntry(LocalDateTime timestamp, RideStatus status, String note) {
        this.timestamp = Objects.requireNonNull(timestamp);
        this.status = Objects.requireNonNull(status);
        this.note = Objects.requireNonNull(note);
    }

    public LocalDateTime getTimestamp() { return timestamp; }
    public RideStatus getStatus() { return status; }
    public String getNote() { return note; }

    @Override
    public String toString() {
        return String.format("[%s] %-17s - %s", timestamp.format(FORMATTER), status.getLabel(), note);
    }
}
