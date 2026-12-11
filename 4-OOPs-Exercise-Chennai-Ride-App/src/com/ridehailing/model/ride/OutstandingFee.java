package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;
import java.time.LocalDateTime;
import java.util.Objects;

public final class OutstandingFee {
    private final String rideId;
    private final String beneficiaryCaptainId;
    private final Money amount;
    private final String reason;
    private final LocalDateTime incurredAt;

    public OutstandingFee(String rideId, String beneficiaryCaptainId, Money amount, String reason, LocalDateTime incurredAt) {
        this.rideId = Objects.requireNonNull(rideId, "Ride ID cannot be null");
        this.beneficiaryCaptainId = beneficiaryCaptainId; // Nullable if system-level
        this.amount = Objects.requireNonNull(amount, "Fee amount cannot be null");
        this.reason = Objects.requireNonNull(reason, "Reason cannot be null");
        this.incurredAt = Objects.requireNonNull(incurredAt, "Timestamp cannot be null");
    }

    public String getRideId() {
        return rideId;
    }

    public String getBeneficiaryCaptainId() {
        return beneficiaryCaptainId;
    }

    public Money getAmount() {
        return amount;
    }

    public String getReason() {
        return reason;
    }

    public LocalDateTime getIncurredAt() {
        return incurredAt;
    }

    @Override
    public String toString() {
        return String.format("%s (%s on %s)", amount, reason, rideId);
    }
}

