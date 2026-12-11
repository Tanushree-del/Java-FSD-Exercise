package com.ridehailing.check;

import com.ridehailing.exception.ActiveRideExistsException;
import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.exception.InvalidBookingException;
import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.WalletPayment;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.NotificationLog;
import com.ridehailing.notification.PushNotifier;
import com.ridehailing.notification.RideEvent;
import com.ridehailing.notification.SmsNotifier;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.CustomerService;
import com.ridehailing.service.EarningsService;
import com.ridehailing.service.FareService;
import com.ridehailing.service.MatchingService;
import com.ridehailing.service.PaymentService;
import com.ridehailing.service.RatingService;
import com.ridehailing.service.RideService;
import com.ridehailing.time.SimulatedClock;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

public class SelfCheck {
    private static int passed = 0;
    private static int failed = 0;

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("[PASS] " + name);
        } else {
            failed++;
            System.out.println("[FAIL] " + name);
        }
    }

    public static void main(String[] args) throws Exception {
        SimulatedClock clock = new SimulatedClock(LocalDateTime.of(2026, 12, 10, 10, 0));
        Random rng = new Random(100L);

        CustomerService customerService = new CustomerService();
        CaptainService captainService = new CaptainService();
        FareService fareService = new FareService();
        MatchingService matchingService = new MatchingService(captainService, clock);
        PaymentService paymentService = new PaymentService(rng);
        EarningsService earningsService = new EarningsService(captainService);
        RatingService ratingService = new RatingService(captainService);
        NotificationLog log = new NotificationLog();
        SmsNotifier sms = new SmsNotifier(log, clock);
        RideService rideService = new RideService(fareService, matchingService, paymentService,
                earningsService, List.of(new PushNotifier(log, clock), sms), clock, rng);

        // 1. Money rounding
        check("1. Money.of(\"10.005\") -> ₹10.01", Money.of("10.005").equals(Money.of("10.01")));

        // 2. Negative money throws
        boolean negThrew = false;
        try { Money.of(10).minus(Money.of(20)); } catch (IllegalArgumentException e) { negThrew = true; }
        check("2. Negative money throws IllegalArgumentException", negThrew);

        // 3. Invalid number plate
        boolean badPlate = false;
        try { new Bike("KA-01-AB-1234", "Splendor"); } catch (IllegalArgumentException e) { badPlate = true; }
        check("3. Non-TN plate throws IllegalArgumentException", badPlate);

        // 4. Bike minimum fare
        Bike bike = new Bike("TN-01-AA-1111", "Splendor");
        check("4. Bike 1 km, 3 min -> minimum fare ₹25.00", bike.calculateBaseFare(1.0, 3).equals(Money.of(25)));

        // 5. Worked Example 1
        FareReceipt ex1 = fareService.buildReceipt("R-EX1", new CabEconomy("TN-01-AA-2222", "Dzire"),
                10.0, 25, 0, new BigDecimal("1.0"), false, null, List.of());
        check("5. Worked Example 1 total ₹238.88", ex1.getTotal().equals(Money.of("238.88")));

        // 6. Worked Example 2
        Captain noShowCap = new Captain("TestCap", "+91 98400 00001", ChennaiPlaces.EGMORE, new Auto("TN-01-AA-3333", "RE"));
        noShowCap.verifyKyc();
        captainService.register(noShowCap);
        OutstandingFee prevFee = new OutstandingFee("R-OLD", noShowCap.getId(), Money.of(25), "No-show", clock.now());
        FareReceipt ex2 = fareService.buildReceipt("R-EX2", new Auto("TN-01-AA-3334", "RE"),
                8.0, 20, 6, new BigDecimal("1.2"), true, "FIRSTRIDE", List.of(prevFee));
        check("6. Worked Example 2 total ₹178.00", ex2.getTotal().equals(Money.of("178.00")));

        // 7. Surge peak + hotspot + 4 open + 2 free = 1.8
        BigDecimal s1 = fareService.calculateSurge(ChennaiPlaces.CHENNAI_CENTRAL,
                LocalDateTime.of(2026, 12, 10, 9, 0), 4, 2);
        check("7. Surge peak+hotspot+4 req+2 free -> 1.8", s1.equals(new BigDecimal("1.8")));

        // 8. Surge 0 free captains at 3 PM = 1.5
        BigDecimal s2 = fareService.calculateSurge(ChennaiPlaces.EGMORE,
                LocalDateTime.of(2026, 12, 10, 15, 0), 0, 0);
        check("8. Surge 0 free captains at 3 PM -> 1.5", s2.equals(new BigDecimal("1.5")));
        // Setup test customer & captain
        Customer c1 = new Customer("TestUser", "+91 98400 11111", ChennaiPlaces.EGMORE, "test@upi");
        c1.topUpWallet(Money.of(1000));
        customerService.register(c1);

        Captain cap1 = new Captain("CapOne", "+91 98400 22222", ChennaiPlaces.EGMORE, new Auto("TN-01-BB-1111", "Bajaj"));
        cap1.verifyKyc();
        cap1.goOnline(ChennaiPlaces.EGMORE, clock.now());
        captainService.register(cap1);

        // 9. Active ride blocks second booking
        Ride activeRide = rideService.bookRide(c1, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR, VehicleType.AUTO, 1);
        boolean activeBlocked = false;
        try {
            rideService.bookRide(c1, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR, VehicleType.AUTO, 1);
        } catch (ActiveRideExistsException e) { activeBlocked = true; }
        check("9. Booking with active ride throws ActiveRideExistsException", activeBlocked);

        // 10. 4 passengers on Auto throws InvalidBookingException
        Customer c2 = new Customer("UserTwo", "+91 98400 33333", ChennaiPlaces.EGMORE, "u2@upi");
        boolean overCap = false;
        try {
            rideService.bookRide(c2, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR, VehicleType.AUTO, 4);
        } catch (InvalidBookingException e) { overCap = true; }
        check("10. 4 passengers on Auto throws InvalidBookingException", overCap);

        // 11. Calling start() while CAPTAIN_ASSIGNED throws InvalidRideStatusException
        rideService.assignNearestCaptain(activeRide);
        boolean badStart = false;
        try {
            rideService.startRide(activeRide, activeRide.revealOtpTo(c1));
        } catch (InvalidRideStatusException e) { badStart = true; }
        check("11. start() while CAPTAIN_ASSIGNED throws InvalidRideStatusException", badStart);

        // 19. Captain on ride calling goOffline() throws CaptainBusyException
        boolean busyOffline = false;
        try { cap1.goOffline(); } catch (CaptainBusyException e) { busyOffline = true; }
        check("19. Captain on ride calling goOffline() throws CaptainBusyException", busyOffline);

        clock.advanceMinutes(15);
        rideService.captainArrives(activeRide);
        rideService.startRide(activeRide, activeRide.revealOtpTo(c1));

        // 12. Cancelling IN_PROGRESS ride throws InvalidRideStatusException
        boolean cancelInProgress = false;
        try { rideService.cancelByCustomer(activeRide); } catch (InvalidRideStatusException e) { cancelInProgress = true; }
        check("12. Cancelling IN_PROGRESS ride throws InvalidRideStatusException", cancelInProgress);

        // 14. Changing destination twice throws
        clock.advanceMinutes(5);
        rideService.changeDestination(activeRide, ChennaiPlaces.GUINDY);
        boolean secondChange = false;
        try { rideService.changeDestination(activeRide, ChennaiPlaces.ADYAR); } catch (IllegalStateException e) { secondChange = true; }
        check("14. Changing destination twice throws", secondChange);

        // 17. Paying COMPLETED ride again throws InvalidRideStatusException
        clock.advanceMinutes(25);
        rideService.completeTripAndGenerateReceipt(activeRide);
        rideService.collectPaymentWithMethod(activeRide, PaymentMethod.WALLET);
        boolean payTwice = false;
        try { rideService.collectPayment(activeRide); } catch (InvalidRideStatusException e) { payTwice = true; }
        check("17. Paying COMPLETED ride again throws InvalidRideStatusException", payTwice);
        // 13. Third wrong OTP auto-cancels with OTP_FAILED and ₹0 fee
        Ride otpRide = rideService.bookRide(c1, ChennaiPlaces.GUINDY, ChennaiPlaces.EGMORE, VehicleType.AUTO, 1);
        rideService.assignNearestCaptain(otpRide);
        clock.advanceMinutes(15);
        rideService.captainArrives(otpRide);
        for (int i = 0; i < 3; i++) {
            try { rideService.startRide(otpRide, "0000"); } catch (InvalidOtpException ignored) {}
        }
        check("13. Third wrong OTP auto-cancels with OTP_FAILED and ₹0",
                otpRide.getStatus() == RideStatus.CANCELLED
                        && otpRide.getCancellationReason() == CancellationReason.OTP_FAILED
                        && otpRide.getCancellationFee().isZero());

        // 15. Customer cancels within 2 min -> ₹0 fee
        Ride quickCancel = rideService.bookRide(c1, ChennaiPlaces.GUINDY, ChennaiPlaces.EGMORE, VehicleType.AUTO, 1);
        rideService.assignNearestCaptain(quickCancel);
        clock.advanceMinutes(2);
        rideService.cancelByCustomer(quickCancel);
        check("15. Customer cancels within 2 min -> ₹0 fee", quickCancel.getCancellationFee().isZero());

        // 16. Wallet ₹50, fare ₹238.88 -> InsufficientWalletBalanceException, balance still ₹50
        Customer lowWallet = new Customer("LowBal", "+91 98400 44444", ChennaiPlaces.EGMORE, "low@upi");
        lowWallet.topUpWallet(Money.of(50));
        WalletPayment wp = new WalletPayment(lowWallet);
        boolean insuff = false;
        try { wp.pay(Money.of("238.88")); } catch (InsufficientWalletBalanceException e) { insuff = true; }
        check("16. Low wallet throws and keeps ₹50 balance", insuff && lowWallet.getWalletBalance().equals(Money.of(50)));

        // 18. Captain with ₹540 dues ineligible on cash ride
        Captain highDuesCap = new Captain("DuesCap", "+91 98400 55555", ChennaiPlaces.EGMORE,
                new Auto("TN-01-CC-1111", "RE"), 60.0, 0, 0, Money.of(540), true);
        highDuesCap.goOnline(ChennaiPlaces.EGMORE, clock.now());
        Ride cashRide = rideService.bookRide(c1, ChennaiPlaces.GUINDY, ChennaiPlaces.EGMORE, VehicleType.AUTO, 1, PaymentMethod.CASH);
        check("18. Captain with ₹540 dues ineligible for cash ride",
                matchingService.ineligibilityReason(highDuesCap, cashRide, clock.now()) != null);

        // 20. Rating a cancelled ride throws InvalidRideStatusException
        boolean rateCancelled = false;
        try { ratingService.rateCaptain(quickCancel, 5); } catch (InvalidRideStatusException e) { rateCancelled = true; }
        check("20. Rating cancelled ride throws InvalidRideStatusException", rateCancelled);

        // 21. SmsNotifier.handles(RIDE_STARTED) is false
        check("21. SmsNotifier.handles(RIDE_STARTED) is false", !sms.handles(RideEvent.RIDE_STARTED));

        // 22. Another customer asking for OTP throws IllegalArgumentException
        boolean wrongCustOtp = false;
        try { cashRide.revealOtpTo(c2); } catch (IllegalArgumentException e) { wrongCustOtp = true; }
        check("22. Another customer asking for OTP throws IllegalArgumentException", wrongCustOtp);

        // 23. getRideHistory().add(...) throws UnsupportedOperationException
        boolean unmodHist = false;
        try { c1.getRideHistory().add(cashRide); } catch (UnsupportedOperationException e) { unmodHist = true; }
        check("23. Unmodifiable rideHistory throws UnsupportedOperationException", unmodHist);

        // 24. Two Money.of(20) objects are equal
        check("24. Two Money.of(20) objects equals is true", Money.of(20).equals(Money.of(20)));

        // 25. End of day books balanced
        check("25. EarningsService.isBalanced() is true", earningsService.isBalanced());

        System.out.printf("%nSummary: %d PASSED, %d FAILED (Total: %d)%n", passed, failed, passed + failed);
    }
}
