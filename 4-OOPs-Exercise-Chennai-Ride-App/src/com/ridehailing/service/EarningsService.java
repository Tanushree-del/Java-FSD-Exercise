package com.ridehailing.service;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public class EarningsService {
    public static final int COMMISSION_PERCENT = 20;

    public static class DayEarnings {
        private final String captainId;
        private final String captainName;
        private final LocalDate date;
        private int ridesCompleted;
        private Money grossEarnings = Money.ZERO;
        private Money platformCommission = Money.ZERO;
        private Money netEarnings = Money.ZERO;
        private Money cashCollected = Money.ZERO;

        public DayEarnings(String captainId, String captainName, LocalDate date) {
            this.captainId = captainId;
            this.captainName = captainName;
            this.date = date;
        }

        private void addRideShare(Money gross, Money commission, Money net, Money cash) {
            this.ridesCompleted++;
            this.grossEarnings = this.grossEarnings.plus(gross);
            this.platformCommission = this.platformCommission.plus(commission);
            this.netEarnings = this.netEarnings.plus(net);
            this.cashCollected = this.cashCollected.plus(cash);
        }

        private void addFeeShare(Money gross, Money commission, Money net) {
            this.grossEarnings = this.grossEarnings.plus(gross);
            this.platformCommission = this.platformCommission.plus(commission);
            this.netEarnings = this.netEarnings.plus(net);
        }

        public String getCaptainId() { return captainId; }
        public String getCaptainName() { return captainName; }
        public LocalDate getDate() { return date; }
        public int getRidesCompleted() { return ridesCompleted; }
        public Money getGrossEarnings() { return grossEarnings; }
        public Money getPlatformCommission() { return platformCommission; }
        public Money getNetEarnings() { return netEarnings; }
        public Money getCashCollected() { return cashCollected; }

        @Override
        public String toString() {
            return String.format("%-8s %-14s | Rides: %d | Gross: %9s | Comm: %8s | Net: %9s | Cash: %9s",
                    captainId, captainName, ridesCompleted, grossEarnings, platformCommission, netEarnings, cashCollected);
        }
    }

    private final CaptainService captainService;
    private final Map<String, DayEarnings> ledger = new LinkedHashMap<>();

    private Money totalPaidByCustomers = Money.ZERO;
    private Money totalCaptainEarnings = Money.ZERO;
    private Money totalPlatformCommission = Money.ZERO;
    private Money totalGstCollected = Money.ZERO;
    private Money totalCashCollected = Money.ZERO;
    private Money totalDigitalCollected = Money.ZERO;

    public EarningsService(CaptainService captainService) {
        this.captainService = Objects.requireNonNull(captainService);
    }

    private DayEarnings entryFor(Captain captain, LocalDate date) {
        String key = captain.getId() + "_" + date;
        return ledger.computeIfAbsent(key, k -> new DayEarnings(captain.getId(), captain.getName(), date));
    }

    public void recordSettlement(Ride ride, PaymentMethod method, LocalDate date) {
        FareReceipt receipt = ride.getReceipt();
        if (receipt == null) {
            throw new IllegalStateException("Cannot settle earnings without a FareReceipt");
        }
        Captain rideCaptain = Objects.requireNonNull(ride.getCaptain(), "Ride must have a captain");

        // 1. Ride portion: tripFare - couponDiscount
        Money rideGross = receipt.getNetTripFare();
        Money rideCommission = rideGross.percent(COMMISSION_PERCENT);
        Money rideCaptainNet = rideGross.minus(rideCommission);

        // 2. Previous cancellation/no-show fees go to the captain who waited/lost time
        Money feesCaptainNetTotal = Money.ZERO;
        Money feesCommissionTotal = Money.ZERO;

        for (OutstandingFee fee : receipt.getPreviousFees()) {
            Money feeGross = fee.getAmount();
            Money feeComm = feeGross.percent(COMMISSION_PERCENT);
            Money feeNet = feeGross.minus(feeComm);

            feesCaptainNetTotal = feesCaptainNetTotal.plus(feeNet);
            feesCommissionTotal = feesCommissionTotal.plus(feeComm);

            if (fee.getBeneficiaryCaptainId() != null) {
                Captain beneficiary = captainService.getById(fee.getBeneficiaryCaptainId());
                entryFor(beneficiary, date).addFeeShare(feeGross, feeComm, feeNet);
            }
        }

        // 3. GST & Total paid
        Money gst = receipt.getGst();
        Money grandTotal = receipt.getTotal();

        Money cashThisRide = (method == PaymentMethod.CASH) ? grandTotal : Money.ZERO;
        Money digitalThisRide = (method != PaymentMethod.CASH) ? grandTotal : Money.ZERO;

        entryFor(rideCaptain, date).addRideShare(rideGross, rideCommission, rideCaptainNet, cashThisRide);

        // If paid in cash, captain keeps cash and owes platform (grandTotal - rideCaptainNet)
        if (method == PaymentMethod.CASH) {
            Money duesToAdd = grandTotal.minus(rideCaptainNet);
            rideCaptain.addDues(duesToAdd);
        }

        // 4. Update global platform totals
        totalPaidByCustomers = totalPaidByCustomers.plus(grandTotal);
        totalCaptainEarnings = totalCaptainEarnings.plus(rideCaptainNet).plus(feesCaptainNetTotal);
        totalPlatformCommission = totalPlatformCommission.plus(rideCommission).plus(feesCommissionTotal);
        totalGstCollected = totalGstCollected.plus(gst);
        totalCashCollected = totalCashCollected.plus(cashThisRide);
        totalDigitalCollected = totalDigitalCollected.plus(digitalThisRide);
    }

    public boolean isBalanced() {
        Money splitSum = totalCaptainEarnings.plus(totalPlatformCommission).plus(totalGstCollected);
        Money collectionSum = totalCashCollected.plus(totalDigitalCollected);
        return totalPaidByCustomers.equals(splitSum) && totalPaidByCustomers.equals(collectionSum);
    }

    public Map<String, DayEarnings> getLedger() {
        return Collections.unmodifiableMap(ledger);
    }

    public Money getTotalPaidByCustomers() { return totalPaidByCustomers; }
    public Money getTotalCaptainEarnings() { return totalCaptainEarnings; }
    public Money getTotalPlatformCommission() { return totalPlatformCommission; }
    public Money getTotalGstCollected() { return totalGstCollected; }
    public Money getTotalCashCollected() { return totalCashCollected; }
    public Money getTotalDigitalCollected() { return totalDigitalCollected; }

    public void printEndOfDayReport() {
        System.out.println("====================================================================================");
        System.out.println("                          END-OF-DAY EARNINGS REPORT                                ");
        System.out.println("====================================================================================");
        for (DayEarnings de : ledger.values()) {
            Captain c = captainService.getById(de.getCaptainId());
            System.out.println(de + " | Current Dues: " + c.getDuesOwed());
        }
        System.out.println("------------------------------------------------------------------------------------");
        System.out.printf("Total Paid by Customers : %s%n", totalPaidByCustomers);
        System.out.printf("  -> Captain Earnings   : %s%n", totalCaptainEarnings);
        System.out.printf("  -> Platform Commission: %s%n", totalPlatformCommission);
        System.out.printf("  -> GST Collected      : %s%n", totalGstCollected);
        System.out.printf("Collection Breakdown    : Cash %s + Digital %s%n", totalCashCollected, totalDigitalCollected);
        System.out.printf("Books balanced          : %s%n", isBalanced() ? "YES" : "NO");
        System.out.println("====================================================================================");
    }
}
