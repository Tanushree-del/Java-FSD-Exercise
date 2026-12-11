package com.ridehailing.model.ride;

import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

public class Ride {
    private static int idCounter = 5001;
    private static final int MAX_OTP_ATTEMPTS = 3;

    private final String id;
    private final RideRequest request;
    private final String otp;
    private final BigDecimal lockedSurge;
    private final FareEstimate fareEstimate;

    private RideStatus status;
    private Captain captain;
    private LocalDateTime assignedAt;
    private LocalDateTime etaAtPickup;
    private LocalDateTime arrivedAt;
    private LocalDateTime startedAt;
    private LocalDateTime expectedDropAt;
    private LocalDateTime completedAt;

    private int otpAttempts;
    private boolean destinationChanged;
    private Location currentLegStart;
    private Location currentDrop;
    private double completedLegsDistanceKm;

    private FareReceipt receipt;
    private PaymentMethod paidMethod;
    private CancellationReason cancellationReason;
    private Money cancellationFee = Money.ZERO;

    private boolean captainRated;
    private boolean customerRated;

    private final Set<String> excludedCaptainIds = new HashSet<>();
    private final List<TimelineEntry> timeline = new ArrayList<>();

    public Ride(RideRequest request, BigDecimal lockedSurge, FareEstimate fareEstimate, Random random) {
        this.id = "RIDE-" + (idCounter++);
        this.request = Objects.requireNonNull(request);
        this.lockedSurge = Objects.requireNonNull(lockedSurge);
        this.fareEstimate = Objects.requireNonNull(fareEstimate);
        int otpNum = 1000 + Objects.requireNonNull(random).nextInt(9000);
        this.otp = String.valueOf(otpNum);

        this.status = RideStatus.REQUESTED;
        this.currentLegStart = request.getPickup();
        this.currentDrop = request.getDrop();
        this.completedLegsDistanceKm = 0.0;

        addTimeline(request.getRequestedAt(), RideStatus.REQUESTED,
                "Ride requested (" + request.getPickup().getName() + " -> " + request.getDrop().getName() + ")");
    }

    private void addTimeline(LocalDateTime time, RideStatus st, String note) {
        timeline.add(new TimelineEntry(time, st, note));
    }

    public String getId() { return id; }
    public RideRequest getRequest() { return request; }
    public Customer getCustomer() { return request.getCustomer(); }
    public BigDecimal getLockedSurge() { return lockedSurge; }
    public FareEstimate getFareEstimate() { return fareEstimate; }
    public RideStatus getStatus() { return status; }
    public Captain getCaptain() { return captain; }
    public LocalDateTime getAssignedAt() { return assignedAt; }
    public LocalDateTime getArrivedAt() { return arrivedAt; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public Location getCurrentDrop() { return currentDrop; }
    public FareReceipt getReceipt() { return receipt; }
    public PaymentMethod getPaidMethod() { return paidMethod; }
    public CancellationReason getCancellationReason() { return cancellationReason; }
    public Money getCancellationFee() { return cancellationFee; }
    public boolean isCaptainRated() { return captainRated; }
    public boolean isCustomerRated() { return customerRated; }

    public void markCaptainRated() { this.captainRated = true; }
    public void markCustomerRated() { this.customerRated = true; }

    public void recordCaptainRejection(String captainId) {
        excludedCaptainIds.add(captainId);
    }

    public boolean hasCaptainRejectedOrCancelled(String captainId) {
        return excludedCaptainIds.contains(captainId);
    }

    public String revealOtpTo(Customer requester) {
        if (requester == null || !this.getCustomer().equals(requester)) {
            throw new IllegalArgumentException("Security violation: OTP can only be revealed to the ride's customer");
        }
        return otp;
    }
    public void assignCaptain(Captain captain, LocalDateTime at, LocalDateTime eta) throws InvalidRideStatusException {
        if (status != RideStatus.REQUESTED) {
            throw new InvalidRideStatusException("Cannot assign captain when ride status is " + status);
        }
        Objects.requireNonNull(captain);
        if (captain.getVehicle().getType() != request.getVehicleType()) {
            throw new IllegalArgumentException("Captain vehicle type does not match requested vehicle type");
        }
        this.captain = captain;
        this.assignedAt = Objects.requireNonNull(at);
        this.etaAtPickup = Objects.requireNonNull(eta);
        this.status = RideStatus.CAPTAIN_ASSIGNED;
        addTimeline(at, status, "Assigned to " + captain.getName() + " (" + captain.getId() + "), ETA " + eta.toLocalTime());
    }

    public void markArrived(LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.CAPTAIN_ASSIGNED) {
            throw new InvalidRideStatusException("Captain cannot arrive when ride status is " + status);
        }
        if (at.isBefore(etaAtPickup)) {
            throw new IllegalStateException("No teleporting: captain cannot arrive before ETA " + etaAtPickup.toLocalTime());
        }
        if (!captain.getLocation().isWithinMeters(request.getPickup(), 100.0)) {
            throw new IllegalStateException("Captain is not within 100m of pickup location");
        }
        this.arrivedAt = at;
        this.status = RideStatus.CAPTAIN_ARRIVED;
        addTimeline(at, status, "Captain arrived at pickup (" + request.getPickup().getName() + ")");
    }

    public void start(String enteredOtp, LocalDateTime at, long expectedTripMinutes)
            throws InvalidRideStatusException, InvalidOtpException {
        if (status != RideStatus.CAPTAIN_ARRIVED) {
            throw new InvalidRideStatusException("Cannot start ride when status is " + status);
        }
        if (!this.otp.equals(enteredOtp)) {
            otpAttempts++;
            int left = MAX_OTP_ATTEMPTS - otpAttempts;
            if (left <= 0) {
                cancel(CancellationReason.OTP_FAILED, CancellationReason.Party.SYSTEM, Money.ZERO, at);
                throw new InvalidOtpException("3 wrong OTPs entered. Ride auto-cancelled.", 0);
            }
            addTimeline(at, status, "Wrong OTP entered (" + left + " attempt(s) left)");
            throw new InvalidOtpException("Invalid OTP. Attempts left: " + left, left);
        }

        this.startedAt = at;
        this.expectedDropAt = at.plusMinutes(Math.max(1L, expectedTripMinutes));
        this.status = RideStatus.IN_PROGRESS;
        addTimeline(at, status, "OTP verified; trip started towards " + currentDrop.getName());
    }

    public Location getCurrentPosition(LocalDateTime at) {
        if (status != RideStatus.IN_PROGRESS || startedAt == null || expectedDropAt == null) {
            return currentDrop;
        }
        long totalMin = Math.max(1L, Duration.between(startedAt, expectedDropAt).toMinutes());
        long elapsedMin = Math.max(0L, Duration.between(startedAt, at).toMinutes());
        double fraction = Math.min(0.95, Math.max(0.1, (double) elapsedMin / totalMin));
        return currentLegStart.pointTowards(currentDrop, fraction, "Mid-trip point");
    }

    public void changeDestination(Location newDrop, LocalDateTime at, long remainingMinutes) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException("Destination can only be changed while IN_PROGRESS");
        }
        if (destinationChanged) {
            throw new IllegalStateException("Destination can only be changed once per ride");
        }
        Location changePoint = getCurrentPosition(at);
        this.completedLegsDistanceKm += currentLegStart.distanceTo(changePoint);
        this.currentLegStart = changePoint;
        this.currentDrop = Objects.requireNonNull(newDrop);
        this.destinationChanged = true;
        this.expectedDropAt = at.plusMinutes(Math.max(1L, remainingMinutes));
        addTimeline(at, status, "Destination changed mid-trip to " + newDrop.getName());
    }

    public void endEarly(LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException("Can only end trip early while IN_PROGRESS");
        }
        Location stopPoint = getCurrentPosition(at);
        this.completedLegsDistanceKm += currentLegStart.distanceTo(stopPoint);
        this.currentLegStart = stopPoint;
        this.currentDrop = stopPoint;
        this.expectedDropAt = at;
        addTimeline(at, status, "Customer requested early drop at " + stopPoint.getName());
    }
    public void reachDestination(LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException("Cannot reach destination when status is " + status);
        }
        if (expectedDropAt != null && at.isBefore(expectedDropAt)) {
            throw new IllegalStateException("No teleporting: cannot arrive at destination before " + expectedDropAt.toLocalTime());
        }
        this.completedLegsDistanceKm += currentLegStart.distanceTo(currentDrop);
        this.currentLegStart = currentDrop;
        this.completedAt = at;
        addTimeline(at, status, "Reached destination (" + currentDrop.getName() + ")");
    }

    public void attachReceipt(FareReceipt receipt) {
        this.receipt = Objects.requireNonNull(receipt);
    }

    public void markPaymentPending(LocalDateTime at, String reason) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS && status != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException("Cannot mark payment pending from status " + status);
        }
        this.status = RideStatus.PAYMENT_PENDING;
        addTimeline(at, status, "Payment pending: " + reason);
    }

    public void complete(PaymentMethod method, LocalDateTime at) throws InvalidRideStatusException {
        if (status == RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Ride " + id + " is already completed");
        }
        if (status != RideStatus.IN_PROGRESS && status != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException("Cannot complete ride from status " + status);
        }
        if (receipt == null) {
            throw new IllegalStateException("Cannot complete ride without an attached FareReceipt");
        }
        this.paidMethod = Objects.requireNonNull(method);
        this.status = RideStatus.COMPLETED;
        addTimeline(at, status, "Payment settled via " + method + " (" + receipt.getTotal() + ")");
    }

    public void cancel(CancellationReason reason, CancellationReason.Party party, Money fee, LocalDateTime at)
            throws InvalidRideStatusException {
        if (!status.canBeCancelled()) {
            throw new InvalidRideStatusException("Cannot cancel ride in status " + status);
        }
        if (!reason.isAllowedFor(party)) {
            throw new IllegalArgumentException("Reason " + reason + " is not allowed for party " + party);
        }
        this.cancellationReason = reason;
        this.cancellationFee = Objects.requireNonNull(fee);
        this.status = RideStatus.CANCELLED;
        if (captain != null) {
            captain.abortRideBeforeStart(at);
        }
        addTimeline(at, status, "Cancelled (" + reason + " by " + party + ", fee: " + fee + ")");
    }

    public void reopenAfterCaptainCancel(LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.CAPTAIN_ASSIGNED && status != RideStatus.CAPTAIN_ARRIVED) {
            throw new InvalidRideStatusException("Captain cannot cancel ride in status " + status);
        }
        Captain old = this.captain;
        if (old != null) {
            excludedCaptainIds.add(old.getId());
            old.abortRideBeforeStart(at);
        }
        this.captain = null;
        this.assignedAt = null;
        this.arrivedAt = null;
        this.status = RideStatus.REQUESTED;
        addTimeline(at, status, "Captain cancelled; ride returned to matching queue");
    }

    public double actualDistanceKm() {
        return completedLegsDistanceKm;
    }

    public long actualDurationMinutes() {
        if (startedAt == null || completedAt == null) return 1L;
        return Math.max(1L, Duration.between(startedAt, completedAt).toMinutes());
    }

    public long waitingMinutesAtPickup() {
        if (arrivedAt == null || startedAt == null) return 0L;
        return Math.max(0L, Duration.between(arrivedAt, startedAt).toMinutes());
    }

    public List<TimelineEntry> getTimeline() {
        return Collections.unmodifiableList(timeline);
    }

    public String timelineAsText() {
        StringBuilder sb = new StringBuilder("Timeline for " + id + ":\n");
        for (TimelineEntry entry : timeline) {
            sb.append("  ").append(entry).append("\n");
        }
        return sb.toString();
    }

    @Override
    public final boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Ride other)) return false;
        return id.equals(other.id);
    }

    @Override
    public final int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.format("Ride[%s | %s -> %s | %s | %s]",
                id, request.getPickup().getName(), currentDrop.getName(),
                request.getVehicleType().getDisplayName(), status.getLabel());
    }
}
