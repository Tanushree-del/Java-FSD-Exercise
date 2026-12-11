package com.ridehailing.service;

import com.ridehailing.exception.InvalidBookingException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.CabPremium;
import com.ridehailing.model.vehicle.Vehicle;
import com.ridehailing.model.vehicle.VehicleType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class FareService {
    public static final String COUPON_FIRSTRIDE = "FIRSTRIDE";
    private static final BigDecimal MAX_SURGE = new BigDecimal("2.0");

    public Vehicle prototypeFor(VehicleType type) {
        return switch (type) {
            case BIKE -> new Bike("TN-01-AA-0001", "Prototype");
            case AUTO -> new Auto("TN-01-AA-0002", "Prototype");
            case CAB_ECONOMY -> new CabEconomy("TN-01-AA-0003", "Prototype");
            case CAB_PREMIUM -> new CabPremium("TN-01-AA-0004", "Prototype");
        };
    }

    public void validateCoupon(Customer customer, String couponCode) throws InvalidBookingException {
        if (couponCode == null || couponCode.isBlank()) {
            return;
        }
        String normalized = couponCode.trim().toUpperCase();
        if (!COUPON_FIRSTRIDE.equals(normalized)) {
            throw new InvalidBookingException("Unknown coupon code: " + couponCode);
        }
        if (customer.hasUsedCoupon(normalized)) {
            throw new InvalidBookingException("Coupon " + normalized + " has already been used by " + customer.getName());
        }
    }

    public BigDecimal calculateSurge(Location pickup, LocalDateTime time, int openRequestsNearPickup, int freeCaptainsNearPickup) {
        Objects.requireNonNull(pickup);
        Objects.requireNonNull(time);

        BigDecimal surge = new BigDecimal("1.0");
        if (ServiceArea.isPeakHour(time)) {
            surge = surge.add(new BigDecimal("0.1"));
            if (ServiceArea.isHotspot(pickup)) {
                surge = surge.add(new BigDecimal("0.3"));
            }
        }

        int demand = openRequestsNearPickup + 1;
        int supply = freeCaptainsNearPickup;

        if (supply == 0) {
            surge = surge.add(new BigDecimal("0.5"));
        } else if (demand > supply) {
            BigDecimal diff = BigDecimal.valueOf(demand - supply);
            BigDecimal sup = BigDecimal.valueOf(supply);
            BigDecimal ratio = diff.divide(sup, 4, RoundingMode.HALF_UP);
            surge = surge.add(new BigDecimal("0.25").multiply(ratio));
        }

        surge = surge.setScale(1, RoundingMode.HALF_UP);
        return surge.compareTo(MAX_SURGE) > 0 ? MAX_SURGE : surge;
    }

    public FareEstimate estimateFare(VehicleType type, Location pickup, Location drop,
                                     LocalDateTime at, int openRequests, int freeCaptains) {
        Vehicle prototype = prototypeFor(type);
        double km = pickup.distanceTo(drop);
        boolean peak = ServiceArea.isPeakHour(at);
        boolean congested = ServiceArea.isCongestedZone(pickup) || ServiceArea.isCongestedZone(drop);
        long minutes = prototype.travelMinutes(km, peak, congested);
        BigDecimal surge = calculateSurge(pickup, at, openRequests, freeCaptains);

        Money base = prototype.calculateBaseFare(km, minutes);
        Money surgeCharge = base.times(surge.subtract(BigDecimal.ONE).doubleValue());
        Money nightCharge = isNightTime(at) ? base.plus(surgeCharge).percent(20) : Money.ZERO;
        Money subtotal = base.plus(surgeCharge).plus(nightCharge);
        Money totalWithGst = subtotal.plus(subtotal.percent(FareReceipt.GST_PERCENT));

        return new FareEstimate(type, km, minutes, surge, totalWithGst);
    }

    public List<FareEstimate> estimateAllTypes(Location pickup, Location drop, LocalDateTime at,
                                               int openRequests, java.util.function.Function<VehicleType, Integer> supplyLookup) {
        List<FareEstimate> estimates = new ArrayList<>();
        for (VehicleType type : VehicleType.values()) {
            estimates.add(estimateFare(type, pickup, drop, at, openRequests, supplyLookup.apply(type)));
        }
        return estimates;
    }

    public boolean isNightTime(LocalDateTime time) {
        int hour = time.getHour();
        return hour >= 23 || hour < 5;
    }

    public FareReceipt generateReceipt(Ride ride) {
        Vehicle vehicle = ride.getCaptain() != null
                ? ride.getCaptain().getVehicle()
                : prototypeFor(ride.getRequest().getVehicleType());

        double km = ride.actualDistanceKm();
        long durationMin = ride.actualDurationMinutes();
        long waitMin = ride.waitingMinutesAtPickup();
        LocalDateTime startTime = ride.getStartedAt() != null ? ride.getStartedAt() : ride.getRequest().getRequestedAt();

        return buildReceipt(
                ride.getId(),
                vehicle,
                km,
                durationMin,
                waitMin,
                ride.getLockedSurge(),
                isNightTime(startTime),
                ride.getRequest().getCouponCode(),
                ride.getCustomer().consumeOutstandingFees()
        );
    }

    public FareReceipt buildReceipt(String rideId, Vehicle vehicle, double km, long durationMin,
                                    long waitingMinutes, BigDecimal surge, boolean nightRide,
                                    String couponCode, List<OutstandingFee> previousFees) {
        Money fareBeforeSurge = vehicle.calculateBaseFare(km, durationMin);

        long chargeableWait = Math.max(0L, waitingMinutes - 3L);
        Money waitingCharge = Money.of(chargeableWait);

        BigDecimal surgeDelta = surge.subtract(BigDecimal.ONE);
        Money surgeCharge = surgeDelta.compareTo(BigDecimal.ZERO) > 0
                ? fareBeforeSurge.times(surgeDelta.doubleValue())
                : Money.ZERO;

        Money nightCharge = nightRide
                ? fareBeforeSurge.plus(surgeCharge).percent(20)
                : Money.ZERO;

        Money tripFare = fareBeforeSurge.plus(waitingCharge).plus(surgeCharge).plus(nightCharge);

        Money couponDiscount = Money.ZERO;
        if (COUPON_FIRSTRIDE.equals(couponCode) && !tripFare.isLessThan(Money.of(100))) {
            Money maxAllowedDiscount = tripFare.minus(vehicle.minimumFare());
            couponDiscount = Money.min(Money.of(50), maxAllowedDiscount);
        }

        return new FareReceipt(
                rideId, km, durationMin, surge,
                fareBeforeSurge, waitingCharge, surgeCharge, nightCharge,
                couponCode, couponDiscount, previousFees
        );
    }
}
