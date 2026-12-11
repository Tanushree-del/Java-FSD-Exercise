package com.ridehailing.app;

import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.NotificationLog;
import com.ridehailing.notification.Notifier;
import com.ridehailing.notification.PushNotifier;
import com.ridehailing.notification.SmsNotifier;
import com.ridehailing.notification.WhatsAppNotifier;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.CustomerService;
import com.ridehailing.service.EarningsService;
import com.ridehailing.service.FareService;
import com.ridehailing.service.MatchingService;
import com.ridehailing.service.PaymentService;
import com.ridehailing.service.RatingService;
import com.ridehailing.service.RideService;
import com.ridehailing.time.SimulatedClock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

public class ChennaiRideApp {
    public static void main(String[] args) {
        SimulatedClock clock = new SimulatedClock(LocalDateTime.of(2026, 12, 10, 8, 30));
        Random seededRandom = new Random(42L);

        CustomerService customerService = new CustomerService();
        CaptainService captainService = new CaptainService();
        FareService fareService = new FareService();
        MatchingService matchingService = new MatchingService(captainService, clock);
        PaymentService paymentService = new PaymentService(seededRandom);
        EarningsService earningsService = new EarningsService(captainService);
        RatingService ratingService = new RatingService(captainService);
        

        NotificationLog notificationLog = new NotificationLog();
        List<Notifier> notifiers = List.of(
                new PushNotifier(notificationLog, clock),
                new SmsNotifier(notificationLog, clock),
                new WhatsAppNotifier(notificationLog, clock)
        );

        RideService rideService = new RideService(
                fareService, matchingService, paymentService, earningsService, notifiers, clock, seededRandom
        );

        List<Customer> customers = ChennaiWorld.seedCustomers(customerService);
        ChennaiWorld.seedCaptains(captainService, clock);

        Customer arun = customers.get(0);
        Customer priya = customers.get(1);
        Customer karthik = customers.get(2);
        Customer divya = customers.get(3);

        System.out.println("=== CHENNAI RIDE APP: SIMULATED DAY (" + clock.now().toLocalDate() + ") ===\n");

        // 1. Fare estimates at 9:10 AM
        clock.setTime(LocalDateTime.of(2026, 12, 10, 9, 10));
        System.out.println("--- 1. Fare Estimates: Egmore -> Tambaram at 09:10 ---");
        try {
            for (FareEstimate est : rideService.getFareEstimates(ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM)) {
                System.out.println("  " + est);
            }
        } catch (RideHailingException e) {
            System.out.println("  Error: " + e.getMessage());
        }
        // 2 & 3. Long trip with rejection (Ramesh rejects >15km, Suresh accepts) + Happy path Wallet payment
        System.out.println("\n--- 2 & 3. Happy Path + Captain Rejection (Egmore -> Tambaram, Wallet) ---");
        try {
            Ride r1 = rideService.bookRide(arun, ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM,
                    VehicleType.CAB_ECONOMY, 2, PaymentMethod.WALLET);
            rideService.assignNearestCaptain(r1);
            System.out.println("  Offer Log:");
            matchingService.getLastOfferLog().forEach(line -> System.out.println("    " + line));

            clock.advanceMinutes(10);
            rideService.captainArrives(r1);
            String otp1 = r1.revealOtpTo(arun);
            rideService.startRide(r1, otp1);

            clock.advanceMinutes(55);
            FareReceipt rec1 = rideService.completeTripAndGenerateReceipt(r1);
            rideService.collectPayment(r1);
            System.out.print(r1.timelineAsText());
            System.out.println(rec1);
            ratingService.rateCaptain(r1, 5);
            ratingService.rateCustomer(r1, 5);
        } catch (RideHailingException e) {
            System.out.println("  Handled failure: " + e.getMessage());
        }

        // 4. Late cancellation (after 4 mins) -> fee carried to next ride
        System.out.println("\n--- 4. Late Cancellation & Fee Carried Forward ---");
        try {
            Ride r2 = rideService.bookRide(priya, ChennaiPlaces.T_NAGAR, ChennaiPlaces.GUINDY,
                    VehicleType.BIKE, 1, PaymentMethod.CASH);
            rideService.assignNearestCaptain(r2);
            clock.advanceMinutes(4);
            rideService.cancelByCustomer(r2);
            System.out.println("  Priya outstanding fees after late cancel: " + priya.getTotalOutstandingFeeAmount());

            Ride r2Next = rideService.bookRide(priya, ChennaiPlaces.T_NAGAR, ChennaiPlaces.GUINDY,
                    VehicleType.BIKE, 1, PaymentMethod.WALLET);
            rideService.assignNearestCaptain(r2Next);
            clock.advanceMinutes(8);
            rideService.captainArrives(r2Next);
            rideService.startRide(r2Next, r2Next.revealOtpTo(priya));
            clock.advanceMinutes(20);
            FareReceipt rec2 = rideService.completeTripAndGenerateReceipt(r2Next);
            rideService.collectPayment(r2Next);
            System.out.println("  Receipt with carried-forward fee:\n" + rec2);
            ratingService.rateCaptain(r2Next, 5);
            ratingService.rateCustomer(r2Next, 4);
        } catch (RideHailingException e) {
            System.out.println("  Handled failure: " + e.getMessage());
        }
        // 5. Customer No-show after 5 minutes
        System.out.println("\n--- 5. Customer No-Show ---");
        try {
            Ride r3 = rideService.bookRide(karthik, ChennaiPlaces.ADYAR, ChennaiPlaces.VELACHERY,
                    VehicleType.AUTO, 2, PaymentMethod.CASH);
            rideService.assignNearestCaptain(r3);
            clock.advanceMinutes(8);
            rideService.captainArrives(r3);
            clock.advanceMinutes(5);
            rideService.reportCustomerNoShow(r3);
            System.out.println("  Karthik outstanding no-show fee: " + karthik.getTotalOutstandingFeeAmount());
        } catch (RideHailingException e) {
            System.out.println("  Handled failure: " + e.getMessage());
        }

        // 6. Wrong OTP twice then right; separate ride with 3 wrong OTPs
        System.out.println("\n--- 6. Wrong OTP Handling ---");
        try {
            Ride r4 = rideService.bookRide(divya, ChennaiPlaces.VELACHERY, ChennaiPlaces.GUINDY,
                    VehicleType.CAB_PREMIUM, 3, PaymentMethod.WALLET);
            rideService.assignNearestCaptain(r4);
            clock.advanceMinutes(5);
            rideService.captainArrives(r4);

            for (int i = 1; i <= 2; i++) {
                try {
                    rideService.startRide(r4, "0000");
                } catch (RideHailingException e) {
                    System.out.println("  Attempt " + i + ": " + e.getMessage());
                }
            }
            rideService.startRide(r4, r4.revealOtpTo(divya));
            System.out.println("  3rd attempt succeeded! Ride status: " + r4.getStatus());
            clock.advanceMinutes(20);
            rideService.completeTripAndGenerateReceipt(r4);
            rideService.collectPayment(r4);
            ratingService.rateCaptain(r4, 4);
            ratingService.rateCustomer(r4, 5);

            // Separate ride with 3 wrong OTPs -> auto-cancel
            Ride r5 = rideService.bookRide(divya, ChennaiPlaces.GUINDY, ChennaiPlaces.VELACHERY,
                    VehicleType.CAB_PREMIUM, 2, PaymentMethod.CASH);
            rideService.assignNearestCaptain(r5);
            clock.advanceMinutes(5);
            rideService.captainArrives(r5);
            for (int i = 1; i <= 3; i++) {
                try {
                    rideService.startRide(r5, "9999");
                } catch (RideHailingException e) {
                    System.out.println("  Auto-cancel test attempt " + i + ": " + e.getMessage());
                }
            }
            System.out.println("  Ride r5 final status: " + r5.getStatus() + ", Reason: " + r5.getCancellationReason());
        } catch (RideHailingException e) {
            System.out.println("  Handled failure: " + e.getMessage());
        }
        // 7. Change destination mid-trip & End early on another ride
        System.out.println("\n--- 7. Change Destination & End Early ---");
        try {
            Ride r6 = rideService.bookRide(arun, ChennaiPlaces.TAMBARAM, ChennaiPlaces.CHENNAI_AIRPORT,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.WALLET);
            rideService.assignNearestCaptain(r6);
            clock.advanceMinutes(15);
            rideService.captainArrives(r6);
            rideService.startRide(r6, r6.revealOtpTo(arun));
            clock.advanceMinutes(10);
            rideService.changeDestination(r6, ChennaiPlaces.GUINDY);
            clock.advanceMinutes(20);
            FareReceipt rec6 = rideService.completeTripAndGenerateReceipt(r6);
            rideService.collectPayment(r6);
            System.out.println("  Changed-destination trip distance: " + String.format("%.2f km", r6.actualDistanceKm()) + ", Total: " + rec6.getTotal());
            ratingService.rateCaptain(r6, 5);

            Ride r7 = rideService.bookRide(arun, ChennaiPlaces.GUINDY, ChennaiPlaces.EGMORE,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.WALLET);
            rideService.assignNearestCaptain(r7);
            clock.advanceMinutes(10);
            rideService.captainArrives(r7);
            rideService.startRide(r7, r7.revealOtpTo(arun));
            clock.advanceMinutes(8);
            rideService.endTripEarly(r7);
            FareReceipt rec7 = rideService.completeTripAndGenerateReceipt(r7);
            rideService.collectPayment(r7);
            System.out.println("  Ended-early trip distance: " + String.format("%.2f km", r7.actualDistanceKm()) + ", Total: " + rec7.getTotal());
            ratingService.rateCaptain(r7, 5);
        } catch (RideHailingException e) {
            System.out.println("  Handled failure: " + e.getMessage());
        }

        // 8 & 9. UPI outage -> PAYMENT_PENDING -> booking refused -> Cash retry -> Captain crosses ₹500 dues
        System.out.println("\n--- 8 & 9. UPI Outage, Pending Payment Block, Cash Retry & Dues Limit ---");
        try {
            paymentService.setUpiBankOutage(true);
            Ride r8 = rideService.bookRide(karthik, ChennaiPlaces.ADYAR, ChennaiPlaces.T_NAGAR,
                    VehicleType.AUTO, 2, PaymentMethod.UPI);
            rideService.assignNearestCaptain(r8);
            clock.advanceMinutes(5);
            rideService.captainArrives(r8);
            rideService.startRide(r8, r8.revealOtpTo(karthik));
            clock.advanceMinutes(20);
            rideService.completeTripAndGenerateReceipt(r8);
            rideService.collectPayment(r8);
            System.out.println("  Ride r8 status after UPI outage: " + r8.getStatus());

            try {
                rideService.bookRide(karthik, ChennaiPlaces.T_NAGAR, ChennaiPlaces.EGMORE, VehicleType.AUTO, 1);
            } catch (RideHailingException e) {
                System.out.println("  Blocked new booking: " + e.getMessage());
            }

            paymentService.setUpiBankOutage(false);
            rideService.collectPaymentWithMethod(r8, PaymentMethod.CASH);
            Captain kannan = r8.getCaptain();
            System.out.println("  Retry with Cash succeeded! Kannan dues now: " + kannan.getDuesOwed() + " (Blocked for cash: " + kannan.isBlockedForCash() + ")");
            ratingService.rateCaptain(r8, 4);

            Ride r9 = rideService.bookRide(karthik, ChennaiPlaces.T_NAGAR, ChennaiPlaces.EGMORE,
                    VehicleType.AUTO, 1, PaymentMethod.CASH);
            rideService.assignNearestCaptain(r9);
            System.out.println("  Next cash ride assigned to: " + r9.getCaptain().getName() + " (Kannan skipped due to >₹500 dues)");
            clock.advanceMinutes(15);
            rideService.captainArrives(r9);
            rideService.startRide(r9, r9.revealOtpTo(karthik));
            clock.advanceMinutes(25);
            rideService.completeTripAndGenerateReceipt(r9);
            rideService.collectPayment(r9);
            ratingService.rateCaptain(r9, 5);
        } catch (RideHailingException e) {
            System.out.println("  Handled failure: " + e.getMessage());
        }
        // 10. Night ride at 11:30 PM with FIRSTRIDE coupon
        System.out.println("\n--- 10. Night Ride (23:30) with FIRSTRIDE Coupon ---");
        clock.setTime(LocalDateTime.of(2026, 12, 10, 23, 30));
        try {
            Ride r10 = rideService.bookRide(divya, ChennaiPlaces.GUINDY, ChennaiPlaces.CHENNAI_AIRPORT,
                    VehicleType.CAB_PREMIUM, 2, PaymentMethod.UPI, "FIRSTRIDE");
            rideService.assignNearestCaptain(r10);
            clock.advanceMinutes(6);
            rideService.captainArrives(r10);
            rideService.startRide(r10, r10.revealOtpTo(divya));
            clock.advanceMinutes(25);
            FareReceipt rec10 = rideService.completeTripAndGenerateReceipt(r10);
            rideService.collectPayment(r10);
            System.out.println(rec10);
            ratingService.rateCaptain(r10, 5);
        } catch (RideHailingException e) {
            System.out.println("  Handled failure: " + e.getMessage());
        }

        // 11. Leaderboard & Flagged Captains
        System.out.println("\n--- 11. Captain Leaderboard & Flagged Captains ---");
        for (Captain c : ratingService.leaderboard()) {
            System.out.printf("  %-10s (%s) | Avg: %.2f★ (%d ratings) | Acceptance: %.0f%%%n",
                    c.getName(), c.getId(), c.getAverageRating(), c.getRatingCount(), c.getAcceptanceRate());
        }
        System.out.println("  Flagged Captains (<4.0★ with >=5 ratings): " + ratingService.flaggedCaptains());

        // 12. End-of-day report
        System.out.println();
        earningsService.printEndOfDayReport();
    }
}
