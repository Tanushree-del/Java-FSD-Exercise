package com.ridehailing.service;

import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.NoCaptainAvailableException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.time.SimulatedClock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public class MatchingService {
    public static final double MAX_MATCH_RADIUS_KM = 7.5;
    public static final int MAX_REJECTIONS = 3;

    private final CaptainService captainService;
    private final SimulatedClock clock;
    private final List<String> lastOfferLog = new ArrayList<>();

    public MatchingService(CaptainService captainService, SimulatedClock clock) {
        this.captainService = Objects.requireNonNull(captainService);
        this.clock = Objects.requireNonNull(clock);
    }

    public List<String> getLastOfferLog() {
        return List.copyOf(lastOfferLog);
    }

    public int countFreeCaptainsNear(Location pickup, VehicleType type, LocalDateTime now) {
        int count = 0;
        for (Captain c : captainService.getAll()) {
            if (c.getStatus().canReceiveOffers()
                    && !c.getFreeSince().isAfter(now)
                    && c.getVehicle().getType() == type
                    && c.getLocation().isWithinKm(pickup, MAX_MATCH_RADIUS_KM)) {
                count++;
            }
        }
        return count;
    }

    public String ineligibilityReason(Captain captain, Ride ride, LocalDateTime now) {
        if (!captain.getStatus().canReceiveOffers()) {
            return captain.getStatus().getLabel().toLowerCase();
        }
        if (captain.getFreeSince().isAfter(now)) {
            return "busy until " + captain.getFreeSince().toLocalTime();
        }
        if (captain.getVehicle().getType() != ride.getRequest().getVehicleType()) {
            return "wrong vehicle (" + captain.getVehicle().getType().getDisplayName() + ")";
        }
        double distKm = captain.getLocation().distanceTo(ride.getRequest().getPickup());
        if (distKm > MAX_MATCH_RADIUS_KM) {
            return String.format("too far (%.1f km at %s)", distKm, captain.getLocation().getName());
        }
        if (ride.getRequest().getPaymentMethod() == PaymentMethod.CASH && captain.isBlockedForCash()) {
            return String.format("blocked for cash rides (owes %s)", captain.getDuesOwed());
        }
        if (ride.hasCaptainRejectedOrCancelled(captain.getId())) {
            return "already rejected or cancelled this ride";
        }
        return null;
    }

    public Captain dispatch(Ride ride) throws NoCaptainAvailableException, InvalidRideStatusException {
        lastOfferLog.clear();
        LocalDateTime now = clock.now();
        Location pickup = ride.getRequest().getPickup();
        double tripKm = pickup.distanceTo(ride.getRequest().getDrop());

        List<Captain> eligible = new ArrayList<>();
        for (Captain c : captainService.getAll()) {
            String reason = ineligibilityReason(c, ride, now);
            if (reason == null) {
                eligible.add(c);
            } else {
                lastOfferLog.add(String.format("Skip %s (%s): %s", c.getName(), c.getId(), reason));
            }
        }

        eligible.sort(Comparator
                .comparingDouble((Captain c) -> c.getLocation().distanceTo(pickup))
                .thenComparing(Captain::getId));

        int rejections = 0;
        for (Captain candidate : eligible) {
            if (rejections >= MAX_REJECTIONS) {
                break;
            }
            candidate.recordOfferReceived();
            double pickupDistKm = candidate.getLocation().distanceTo(pickup);

            if (tripKm > candidate.getMaxPreferredTripKm()) {
                rejections++;
                ride.recordCaptainRejection(candidate.getId());
                lastOfferLog.add(String.format("Offer -> %s (%s, %.1f km away): REJECTED (trip %.1f km > max %.1f km)",
                        candidate.getName(), candidate.getId(), pickupDistKm, tripKm, candidate.getMaxPreferredTripKm()));
                continue;
            }

            try {
                candidate.acceptRide(ride.getId(), now);
                boolean peak = ServiceArea.isPeakHour(now);
                boolean congested = ServiceArea.isCongestedZone(candidate.getLocation()) || ServiceArea.isCongestedZone(pickup);
                long etaMinutes = candidate.getVehicle().travelMinutes(pickupDistKm, peak, congested);
                LocalDateTime eta = now.plusMinutes(etaMinutes);

                ride.assignCaptain(candidate, now, eta);
                lastOfferLog.add(String.format("Offer -> %s (%s, %.1f km away): ACCEPTED (ETA %d min)",
                        candidate.getName(), candidate.getId(), pickupDistKm, etaMinutes));
                return candidate;
            } catch (CaptainBusyException e) {
                lastOfferLog.add("Offer -> " + candidate.getId() + ": failed (" + e.getMessage() + ")");
            }
        }

        ride.cancel(CancellationReason.NO_CAPTAIN_AVAILABLE, CancellationReason.Party.SYSTEM,
                com.ridehailing.model.common.Money.ZERO, now);
        throw new NoCaptainAvailableException("No eligible captain accepted ride " + ride.getId()
                + " (rejections: " + rejections + ")");
    }
}
