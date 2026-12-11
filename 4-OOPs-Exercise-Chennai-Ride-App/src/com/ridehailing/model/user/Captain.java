package com.ridehailing.model.user;

import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.vehicle.Vehicle;
import java.time.LocalDateTime;
import java.util.Objects;

public final class Captain extends User {
    private static int idCounter = 2001;
    public static final double DEFAULT_MAX_TRIP_KM = 60.0;
    public static final Money CASH_DUES_LIMIT = Money.of(500);

    private final Vehicle vehicle;
    private CaptainStatus status;
    private final double maxPreferredTripKm;
    private Money duesOwed;
    private LocalDateTime freeSince;
    private int offersReceived;
    private int offersAccepted;

    // Constructor 1: Simple constructor
    public Captain(String name, String phone, Location initialLocation, Vehicle vehicle) {
        this(name, phone, initialLocation, vehicle, DEFAULT_MAX_TRIP_KM);
    }

    // Constructor 2: With preferred max trip length
    public Captain(String name, String phone, Location initialLocation, Vehicle vehicle, double maxPreferredTripKm) {
        this(name, phone, initialLocation, vehicle, maxPreferredTripKm, 0, 0, Money.ZERO, false);
    }

    // Constructor 3: Full constructor for existing captain with past ratings, opening dues, and optional verified KYC
    public Captain(String name, String phone, Location initialLocation, Vehicle vehicle,
                   double maxPreferredTripKm, int pastRatingCount, int pastRatingTotal,
                   Money openingDues, boolean kycVerified) {
        super("CAP-" + (idCounter++), name, phone, initialLocation, pastRatingCount, pastRatingTotal);
        this.vehicle = Objects.requireNonNull(vehicle, "Captain must have a vehicle");
        if (maxPreferredTripKm <= 0) {
            throw new IllegalArgumentException("Max preferred trip km must be positive");
        }
        this.maxPreferredTripKm = maxPreferredTripKm;
        this.duesOwed = Objects.requireNonNull(openingDues, "Opening dues cannot be null");
        this.status = kycVerified ? CaptainStatus.OFFLINE : CaptainStatus.KYC_PENDING;
        this.freeSince = LocalDateTime.MIN;
        this.offersReceived = 0;
        this.offersAccepted = 0;
    }

    @Override
    public String getRole() {
        return "Captain";
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public CaptainStatus getStatus() {
        return status;
    }

    public double getMaxPreferredTripKm() {
        return maxPreferredTripKm;
    }

    public Money getDuesOwed() {
        return duesOwed;
    }

    public LocalDateTime getFreeSince() {
        return freeSince;
    }

    public boolean isBlockedForCash() {
        return duesOwed.isGreaterThan(CASH_DUES_LIMIT);
    }

    public void addDues(Money amount) {
        this.duesOwed = this.duesOwed.plus(amount);
    }

    public void settleDues() {
        this.duesOwed = Money.ZERO;
    }

    public boolean isFlagged() {
        return getRatingCount() >= 5 && getAverageRating() < 4.0;
    }

    public void recordOfferReceived() {
        this.offersReceived++;
    }

    public int getOffersReceived() {
        return offersReceived;
    }

    public int getOffersAccepted() {
        return offersAccepted;
    }

    public double getAcceptanceRate() {
        return offersReceived == 0 ? 100.0 : (offersAccepted * 100.0) / offersReceived;
    }

    public void verifyKyc() {
        if (status != CaptainStatus.KYC_PENDING) {
            throw new IllegalStateException("KYC can only be verified when status is KYC_PENDING; current: " + status);
        }
        this.status = CaptainStatus.OFFLINE;
    }

    public void goOnline(Location location, LocalDateTime time) throws CaptainNotEligibleException {
        Objects.requireNonNull(location, "Location cannot be null");
        Objects.requireNonNull(time, "Time cannot be null");
        if (status == CaptainStatus.KYC_PENDING) {
            throw new CaptainNotEligibleException("Captain " + getId() + " cannot go online before KYC verification");
        }
        if (status != CaptainStatus.OFFLINE) {
            throw new CaptainNotEligibleException("Captain " + getId() + " must be OFFLINE to go online; current: " + status);
        }
        moveTo(location);
        this.status = CaptainStatus.AVAILABLE;
        if (this.freeSince.equals(LocalDateTime.MIN)) {
            this.freeSince = time;
        }
    }

    public void goOffline() throws CaptainBusyException {
        if (status == CaptainStatus.ON_RIDE) {
            throw new CaptainBusyException("Captain " + getId() + " cannot go offline while ON_RIDE");
        }
        if (status == CaptainStatus.KYC_PENDING) {
            throw new IllegalStateException("Captain " + getId() + " has not completed KYC");
        }
        this.status = CaptainStatus.OFFLINE;
    }

    public void acceptRide(String rideId, LocalDateTime time) throws CaptainBusyException {
        Objects.requireNonNull(rideId, "Ride ID cannot be null");
        Objects.requireNonNull(time, "Time cannot be null");
        if (status != CaptainStatus.AVAILABLE) {
            throw new CaptainBusyException("Captain " + getId() + " is not AVAILABLE to accept ride " + rideId + "; current: " + status);
        }
        this.offersAccepted++;
        this.status = CaptainStatus.ON_RIDE;
    }

    public void reachPickup(Location pickupLocation) {
        if (status != CaptainStatus.ON_RIDE) {
            throw new IllegalStateException("Captain " + getId() + " must be ON_RIDE to reach pickup; current: " + status);
        }
        moveTo(pickupLocation);
    }

    public void finishRide(Location dropLocation, LocalDateTime dropTime) {
        if (status != CaptainStatus.ON_RIDE) {
            throw new IllegalStateException("Captain " + getId() + " must be ON_RIDE to finish a ride; current: " + status);
        }
        moveTo(dropLocation);
        this.freeSince = Objects.requireNonNull(dropTime, "Drop time cannot be null");
        this.status = CaptainStatus.AVAILABLE;
    }

    public void abortRideBeforeStart(LocalDateTime time) {
        if (status == CaptainStatus.ON_RIDE) {
            this.freeSince = Objects.requireNonNull(time, "Time cannot be null");
            this.status = CaptainStatus.AVAILABLE;
        }
    }

    @Override
    public String toString() {
        return String.format("%s | %s | Status: %s | Dues: %s",
                super.toString(), vehicle, status.getLabel(), duesOwed);
    }
}

