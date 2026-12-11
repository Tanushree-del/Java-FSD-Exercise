package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.vehicle.VehicleType;
import java.math.BigDecimal;
import java.util.Objects;

public final class FareEstimate {
    private final VehicleType vehicleType;
    private final double distanceKm;
    private final long estimatedMinutes;
    private final BigDecimal surgeMultiplier;
    private final Money estimatedTotal;

    public FareEstimate(VehicleType vehicleType, double distanceKm, long estimatedMinutes,
                        BigDecimal surgeMultiplier, Money estimatedTotal) {
        this.vehicleType = Objects.requireNonNull(vehicleType);
        this.distanceKm = distanceKm;
        this.estimatedMinutes = estimatedMinutes;
        this.surgeMultiplier = Objects.requireNonNull(surgeMultiplier);
        this.estimatedTotal = Objects.requireNonNull(estimatedTotal);
    }

    public VehicleType getVehicleType() { return vehicleType; }
    public double getDistanceKm() { return distanceKm; }
    public long getEstimatedMinutes() { return estimatedMinutes; }
    public BigDecimal getSurgeMultiplier() { return surgeMultiplier; }
    public Money getEstimatedTotal() { return estimatedTotal; }

    @Override
    public String toString() {
        return String.format("%-12s | %.1f km | ~%2d min | Surge %sx | Est. Total: %s",
                vehicleType.getDisplayName(), distanceKm, estimatedMinutes, surgeMultiplier, estimatedTotal);
    }
}
