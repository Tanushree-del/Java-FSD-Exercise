package com.ridehailing.service;

import com.ridehailing.exception.ActiveRideExistsException;
import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.exception.InvalidBookingException;
import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.NoCaptainAvailableException;
import com.ridehailing.exception.OutOfServiceAreaException;
import com.ridehailing.exception.PaymentPendingException;
import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.payment.Payable;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideRequest;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.user.User;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.Notifier;
import com.ridehailing.notification.RideEvent;
import com.ridehailing.time.SimulatedClock;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

public class RideService {
    private static final double MIN_TRIP_KM = 0.5;
    private static final double MAX_TRIP_KM = 60.0;
    private static final double MAX_PICKUP_WALK_KM = 1.0;

    private final FareService fareService;
    private final MatchingService matchingService;
    private final PaymentService paymentService;
    private final EarningsService earningsService;
    private final List<Notifier> notifiers;
    private final SimulatedClock clock;
    private final Random random;

    private final Map<String, Ride> rides = new LinkedHashMap<>();

    public RideService(FareService fareService,
                       MatchingService matchingService,
                       PaymentService paymentService,
                       EarningsService earningsService,
                       List<Notifier> notifiers,
                       SimulatedClock clock,
                       Random random) {
        this.fareService = Objects.requireNonNull(fareService);
        this.matchingService = Objects.requireNonNull(matchingService);
        this.paymentService = Objects.requireNonNull(paymentService);
        this.earningsService = Objects.requireNonNull(earningsService);
        this.notifiers = List.copyOf(Objects.requireNonNull(notifiers));
        this.clock = Objects.requireNonNull(clock);
        this.random = Objects.requireNonNull(random);
    }

    private void broadcast(User recipient, RideEvent event, String message) {
        if (recipient == null) return;
        for (Notifier notifier : notifiers) {
            if (notifier.handles(event)) {
                notifier.notify(recipient, event, message);
            }
        }
    }

    public int countOpenRequestsNear(Location pickup) {
        int count = 0;
        for (Ride r : rides.values()) {
            if (r.getStatus() == RideStatus.REQUESTED && r.getRequest().getPickup().isWithinKm(pickup, 3.0)) {
                count++;
            }
        }
        return count;
    }

    public List<FareEstimate> getFareEstimates(Location pickup, Location drop) throws OutOfServiceAreaException {
        ServiceArea.validateTrip(pickup, drop);
        LocalDateTime now = clock.now();
        int openReqs = countOpenRequestsNear(pickup);
        return fareService.estimateAllTypes(pickup, drop, now, openReqs,
                type -> matchingService.countFreeCaptainsNear(pickup, type, now));
    }
    // Overload 1: Defaults to CASH and no coupon
    public Ride bookRide(Customer customer, Location pickup, Location drop, VehicleType vehicleType, int passengers)
            throws OutOfServiceAreaException, InvalidBookingException, ActiveRideExistsException, PaymentPendingException {
        return bookRide(customer, pickup, drop, vehicleType, passengers, PaymentMethod.CASH, null);
    }

    // Overload 2: Accepts PaymentMethod, no coupon
    public Ride bookRide(Customer customer, Location pickup, Location drop, VehicleType vehicleType,
                         int passengers, PaymentMethod paymentMethod)
            throws OutOfServiceAreaException, InvalidBookingException, ActiveRideExistsException, PaymentPendingException {
        return bookRide(customer, pickup, drop, vehicleType, passengers, paymentMethod, null);
    }

    // Overload 3: Accepts PaymentMethod and optional coupon code
    public Ride bookRide(Customer customer, Location pickup, Location drop, VehicleType vehicleType,
                         int passengers, PaymentMethod paymentMethod, String couponCode)
            throws OutOfServiceAreaException, InvalidBookingException, ActiveRideExistsException, PaymentPendingException {
        Objects.requireNonNull(customer);
        Objects.requireNonNull(pickup);
        Objects.requireNonNull(drop);
        Objects.requireNonNull(vehicleType);
        Objects.requireNonNull(paymentMethod);

        // Rule 1: Inside Chennai Metro
        ServiceArea.validateTrip(pickup, drop);

        // Rule 2: Distance between 0.5 km and 60 km
        double tripKm = pickup.distanceTo(drop);
        if (tripKm < MIN_TRIP_KM || tripKm > MAX_TRIP_KM) {
            throw new InvalidBookingException(String.format("Trip distance %.2f km must be between 0.5 km and 60 km", tripKm));
        }

        // Rule 3 & 4: No active ride or pending payment
        for (Ride existing : customer.getRideHistory()) {
            if (existing.getStatus().isActive()) {
                throw new ActiveRideExistsException("Customer " + customer.getName() + " already has an active ride: " + existing.getId());
            }
            if (existing.getStatus() == RideStatus.PAYMENT_PENDING) {
                throw new PaymentPendingException("Customer " + customer.getName() + " has an unpaid ride: " + existing.getId());
            }
        }

        // Rule 5: Seat capacity check
        if (!vehicleType.canCarry(passengers)) {
            throw new InvalidBookingException(vehicleType.getDisplayName() + " cannot carry " + passengers + " passengers (max " + vehicleType.getSeatCapacity() + ")");
        }

        // Rule 6: Pickup within 1 km of customer's current location
        if (!customer.getLocation().isWithinKm(pickup, MAX_PICKUP_WALK_KM)) {
            throw new InvalidBookingException(String.format("Pickup %s is %.2f km away from customer (max 1.0 km)",
                    pickup.getName(), customer.getLocation().distanceTo(pickup)));
        }

        // Rule 7: Coupon validation
        fareService.validateCoupon(customer, couponCode);

        LocalDateTime now = clock.now();
        int openReqs = countOpenRequestsNear(pickup);
        int freeCaptains = matchingService.countFreeCaptainsNear(pickup, vehicleType, now);
        BigDecimal surge = fareService.calculateSurge(pickup, now, openReqs, freeCaptains);
        FareEstimate estimate = fareService.estimateFare(vehicleType, pickup, drop, now, openReqs, freeCaptains);

        RideRequest request = new RideRequest(customer, pickup, drop, vehicleType, passengers, paymentMethod, couponCode, now);
        Ride ride = new Ride(request, surge, estimate, random);

        rides.put(ride.getId(), ride);
        customer.addRideToHistory(ride);
        broadcast(customer, RideEvent.RIDE_REQUESTED, "Ride " + ride.getId() + " requested from " + pickup.getName() + " to " + drop.getName());
        return ride;
    }
    public Captain assignNearestCaptain(Ride ride) throws NoCaptainAvailableException, InvalidRideStatusException {
        try {
            Captain assigned = matchingService.dispatch(ride);
            broadcast(ride.getCustomer(), RideEvent.CAPTAIN_ASSIGNED,
                    "Captain " + assigned.getName() + " (" + assigned.getVehicle().getRegistrationNumber() + ") assigned to " + ride.getId());
            broadcast(assigned, RideEvent.CAPTAIN_ASSIGNED,
                    "New ride " + ride.getId() + ": pickup at " + ride.getRequest().getPickup().getName());
            return assigned;
        } catch (NoCaptainAvailableException e) {
            broadcast(ride.getCustomer(), RideEvent.RIDE_CANCELLED,
                    "Ride " + ride.getId() + " cancelled: No captain available");
            throw e;
        }
    }

    public void captainArrives(Ride ride) throws InvalidRideStatusException {
        LocalDateTime now = clock.now();
        Captain captain = ride.getCaptain();
        if (captain != null) {
            captain.reachPickup(ride.getRequest().getPickup());
        }
        ride.markArrived(now);
        broadcast(ride.getCustomer(), RideEvent.CAPTAIN_ARRIVED,
                "Captain " + captain.getName() + " has arrived at " + ride.getRequest().getPickup().getName());
    }

    public void startRide(Ride ride, String otp) throws InvalidRideStatusException, InvalidOtpException {
        LocalDateTime now = clock.now();
        Location pickup = ride.getRequest().getPickup();
        Location drop = ride.getRequest().getDrop();
        double km = pickup.distanceTo(drop);
        boolean peak = ServiceArea.isPeakHour(now);
        boolean congested = ServiceArea.isCongestedZone(pickup) || ServiceArea.isCongestedZone(drop);
        long expectedMinutes = ride.getCaptain().getVehicle().travelMinutes(km, peak, congested);

        try {
            ride.start(otp, now, expectedMinutes);
            broadcast(ride.getCustomer(), RideEvent.RIDE_STARTED, "Ride " + ride.getId() + " started towards " + drop.getName());
            broadcast(ride.getCaptain(), RideEvent.RIDE_STARTED, "Trip " + ride.getId() + " started");
        } catch (InvalidOtpException e) {
            if (ride.getStatus() == RideStatus.CANCELLED) {
                broadcast(ride.getCustomer(), RideEvent.RIDE_CANCELLED, "Ride " + ride.getId() + " auto-cancelled after 3 wrong OTP attempts");
                broadcast(ride.getCaptain(), RideEvent.RIDE_CANCELLED, "Ride " + ride.getId() + " auto-cancelled due to OTP failure");
            }
            throw e;
        }
    }

    public void changeDestination(Ride ride, Location newDrop) throws OutOfServiceAreaException, InvalidBookingException, InvalidRideStatusException {
        ServiceArea.validateTrip(ride.getCurrentDrop(), newDrop);
        LocalDateTime now = clock.now();
        double totalRemainingKm = ride.getCurrentPosition(now).distanceTo(newDrop);
        if (totalRemainingKm < MIN_TRIP_KM || totalRemainingKm > MAX_TRIP_KM) {
            throw new InvalidBookingException("Updated route segment distance invalid: " + totalRemainingKm);
        }
        boolean peak = ServiceArea.isPeakHour(now);
        boolean congested = ServiceArea.isCongestedZone(newDrop);
        long newLegMinutes = ride.getCaptain().getVehicle().travelMinutes(totalRemainingKm, peak, congested);

        ride.changeDestination(newDrop, now, newLegMinutes);
        broadcast(ride.getCustomer(), RideEvent.DESTINATION_CHANGED, "Destination updated to " + newDrop.getName());
        broadcast(ride.getCaptain(), RideEvent.DESTINATION_CHANGED, "Customer changed destination to " + newDrop.getName());
    }

    public void endTripEarly(Ride ride) throws InvalidRideStatusException {
        ride.endEarly(clock.now());
    }

    public FareReceipt completeTripAndGenerateReceipt(Ride ride) throws InvalidRideStatusException {
        LocalDateTime now = clock.now();
        ride.reachDestination(now);

        Captain captain = ride.getCaptain();
        Customer customer = ride.getCustomer();
        Location finalDrop = ride.getCurrentDrop();

        captain.finishRide(finalDrop, now);
        customer.updateLocation(finalDrop);

        FareReceipt receipt = fareService.generateReceipt(ride);
        ride.attachReceipt(receipt);

        if (!receipt.getCouponDiscount().isZero() && receipt.getCouponCode() != null) {
            customer.markCouponUsed(receipt.getCouponCode());
        }

        broadcast(customer, RideEvent.RIDE_COMPLETED, "Trip " + ride.getId() + " completed. Total fare: " + receipt.getTotal());
        broadcast(captain, RideEvent.RIDE_COMPLETED, "Trip " + ride.getId() + " completed at " + finalDrop.getName());
        return receipt;
    }
    public PaymentStatus collectPayment(Ride ride) throws InvalidRideStatusException {
        return collectPaymentWithMethod(ride, ride.getRequest().getPaymentMethod());
    }

    public PaymentStatus collectPaymentWithMethod(Ride ride, PaymentMethod method) throws InvalidRideStatusException {
        if (ride.getStatus() == RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Ride " + ride.getId() + " is already completed and cannot be paid twice");
        }
        if (ride.getReceipt() == null) {
            throw new IllegalStateException("Receipt must be generated before collecting payment");
        }
        LocalDateTime now = clock.now();
        Payable payable = paymentService.createPayable(method, ride.getCustomer(), ride.getCaptain());

        try {
            PaymentStatus status = paymentService.processPayment(payable, ride.getReceipt().getTotal());
            if (status == PaymentStatus.SUCCESS) {
                ride.complete(method, now);
                earningsService.recordSettlement(ride, method, now.toLocalDate());
                broadcast(ride.getCustomer(), RideEvent.PAYMENT_SUCCESS, payable.resultMessage());
                broadcast(ride.getCaptain(), RideEvent.PAYMENT_SUCCESS, "Payment received for " + ride.getId() + " via " + method);
                return PaymentStatus.SUCCESS;
            } else {
                ride.markPaymentPending(now, payable.resultMessage());
                broadcast(ride.getCustomer(), RideEvent.PAYMENT_FAILED, payable.resultMessage());
                return PaymentStatus.FAILED;
            }
        } catch (InsufficientWalletBalanceException e) {
            ride.markPaymentPending(now, e.getMessage());
            broadcast(ride.getCustomer(), RideEvent.PAYMENT_FAILED, e.getMessage());
            return PaymentStatus.FAILED;
        } catch (RideHailingException e) {
            ride.markPaymentPending(now, e.getMessage());
            broadcast(ride.getCustomer(), RideEvent.PAYMENT_FAILED, e.getMessage());
            return PaymentStatus.FAILED;
        }
    }

    public void cancelByCustomer(Ride ride) throws InvalidRideStatusException {
        LocalDateTime now = clock.now();
        Money fee = Money.ZERO;
        Captain assignedCaptain = ride.getCaptain();

        if (ride.getStatus() == RideStatus.CAPTAIN_ARRIVED) {
            fee = ride.getRequest().getVehicleType().getLateCancelFee();
        } else if (ride.getStatus() == RideStatus.CAPTAIN_ASSIGNED && ride.getAssignedAt() != null) {
            long minutesSinceAssigned = Duration.between(ride.getAssignedAt(), now).toMinutes();
            if (minutesSinceAssigned > 2) {
                fee = ride.getRequest().getVehicleType().getLateCancelFee();
            }
        }

        ride.cancel(CancellationReason.CUSTOMER_CHANGED_PLANS, CancellationReason.Party.CUSTOMER, fee, now);

        if (!fee.isZero() && assignedCaptain != null) {
            ride.getCustomer().addOutstandingFee(
                    new OutstandingFee(ride.getId(), assignedCaptain.getId(), fee, "Late cancellation fee", now)
            );
        }

        broadcast(ride.getCustomer(), RideEvent.RIDE_CANCELLED,
                "Ride " + ride.getId() + " cancelled by customer" + (fee.isZero() ? "" : " (Fee " + fee + " added to next ride)"));
        if (assignedCaptain != null) {
            broadcast(assignedCaptain, RideEvent.RIDE_CANCELLED, "Customer cancelled ride " + ride.getId());
        }
    }

    public void reportCustomerNoShow(Ride ride) throws InvalidRideStatusException {
        LocalDateTime now = clock.now();
        if (ride.getStatus() != RideStatus.CAPTAIN_ARRIVED || ride.getArrivedAt() == null) {
            throw new InvalidRideStatusException("No-show can only be reported after captain has arrived");
        }
        long waitedMinutes = Duration.between(ride.getArrivedAt(), now).toMinutes();
        if (waitedMinutes < 5) {
            throw new IllegalStateException("Captain must wait at least 5 minutes before reporting no-show (waited " + waitedMinutes + " min)");
        }

        Captain captain = ride.getCaptain();
        Money fee = ride.getRequest().getVehicleType().getNoShowFee();

        ride.cancel(CancellationReason.CUSTOMER_NO_SHOW, CancellationReason.Party.CAPTAIN, fee, now);
        ride.getCustomer().addOutstandingFee(
                new OutstandingFee(ride.getId(), captain.getId(), fee, "Customer no-show fee", now)
        );

        broadcast(ride.getCustomer(), RideEvent.RIDE_CANCELLED,
                "Ride " + ride.getId() + " cancelled due to customer no-show (Fee " + fee + " added to next ride)");
        broadcast(captain, RideEvent.RIDE_CANCELLED, "No-show recorded for " + ride.getId());
    }

    public Captain cancelByCaptainAndReassign(Ride ride) throws InvalidRideStatusException, NoCaptainAvailableException {
        LocalDateTime now = clock.now();
        Captain previousCaptain = ride.getCaptain();
        ride.reopenAfterCaptainCancel(now);
        if (previousCaptain != null) {
            broadcast(previousCaptain, RideEvent.RIDE_CANCELLED, "You cancelled ride " + ride.getId());
        }
        return assignNearestCaptain(ride);
    }

    public List<Ride> getAllRides() {
        return Collections.unmodifiableList(new ArrayList<>(rides.values()));
    }
}
