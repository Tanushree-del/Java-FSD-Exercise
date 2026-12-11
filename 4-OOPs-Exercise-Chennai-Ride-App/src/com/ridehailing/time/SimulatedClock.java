package com.ridehailing.time;

import java.time.LocalDateTime;
import java.util.Objects;

public class SimulatedClock {
    private LocalDateTime currentTime;

    public SimulatedClock(LocalDateTime startTime) {
        this.currentTime = Objects.requireNonNull(startTime, "Start time cannot be null");
    }

    public LocalDateTime now() {
        return currentTime;
    }

    public void advanceMinutes(long minutes) {
        if (minutes < 0) {
            throw new IllegalArgumentException("Cannot move simulated clock backwards");
        }
        this.currentTime = this.currentTime.plusMinutes(minutes);
    }

    public void setTime(LocalDateTime newTime) {
        this.currentTime = Objects.requireNonNull(newTime, "New time cannot be null");
    }
}
