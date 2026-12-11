package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public final class FareReceipt {
    public static final int GST_PERCENT = 5;

    private final String rideId;
    private final double distanceKm;
    private final long durationMinutes;
    private final BigDecimal surgeMultiplier;
    private final Money fareBeforeSurge;
    private final Money waitingCharge;
    private final Money surgeCharge;
    private final Money nightCharge;
    private final Money tripFare;
    private final String couponCode;
    private final Money couponDiscount;
    private final List<OutstandingFee> previousFees;
    private final Money previousFeesTotal;
    private final Money subtotal;
    private final Money gst;
    private final Money total;

    public FareReceipt(String rideId, double distanceKm, long durationMinutes, BigDecimal surgeMultiplier,
                       Money fareBeforeSurge, Money waitingCharge, Money surgeCharge, Money nightCharge,
                       String couponCode, Money couponDiscount, List<OutstandingFee> previousFees) {
        this.rideId = Objects.requireNonNull(rideId);
        this.distanceKm = distanceKm;
        this.durationMinutes = durationMinutes;
        this.surgeMultiplier = Objects.requireNonNull(surgeMultiplier);
        this.fareBeforeSurge = Objects.requireNonNull(fareBeforeSurge);
        this.waitingCharge = Objects.requireNonNull(waitingCharge);
        this.surgeCharge = Objects.requireNonNull(surgeCharge);
        this.nightCharge = Objects.requireNonNull(nightCharge);
        this.couponCode = couponCode;
        this.couponDiscount = Objects.requireNonNull(couponDiscount);
        this.previousFees = previousFees == null ? List.of() : List.copyOf(previousFees);

        this.tripFare = fareBeforeSurge.plus(waitingCharge).plus(surgeCharge).plus(nightCharge);

        Money prevSum = Money.ZERO;
        for (OutstandingFee fee : this.previousFees) {
            prevSum = prevSum.plus(fee.getAmount());
        }
        this.previousFeesTotal = prevSum;

        this.subtotal = tripFare.minus(couponDiscount).plus(previousFeesTotal);
        this.gst = subtotal.percent(GST_PERCENT);
        this.total = subtotal.plus(gst);
    }

    public String getRideId() { return rideId; }
    public double getDistanceKm() { return distanceKm; }
    public long getDurationMinutes() { return durationMinutes; }
    public BigDecimal getSurgeMultiplier() { return surgeMultiplier; }
    public Money getFareBeforeSurge() { return fareBeforeSurge; }
    public Money getWaitingCharge() { return waitingCharge; }
    public Money getSurgeCharge() { return surgeCharge; }
    public Money getNightCharge() { return nightCharge; }
    public Money getTripFare() { return tripFare; }
    public String getCouponCode() { return couponCode; }
    public Money getCouponDiscount() { return couponDiscount; }
    public List<OutstandingFee> getPreviousFees() { return previousFees; }
    public Money getPreviousFeesTotal() { return previousFeesTotal; }
    public Money getNetTripFare() { return tripFare.minus(couponDiscount); }
    public Money getSubtotal() { return subtotal; }
    public Money getGst() { return gst; }
    public Money getTotal() { return total; }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("========== FARE RECEIPT (%s) ==========%n", rideId));
        sb.append(String.format("Distance: %.2f km | Duration: %d min | Surge: %sx%n", distanceKm, durationMinutes, surgeMultiplier));
        sb.append(String.format("Base / Distance / Time : %s%n", fareBeforeSurge));
        if (!waitingCharge.isZero()) sb.append(String.format("Waiting Charge         : %s%n", waitingCharge));
        if (!surgeCharge.isZero())   sb.append(String.format("Surge Charge           : %s%n", surgeCharge));
        if (!nightCharge.isZero())   sb.append(String.format("Night Charge (20%%)     : %s%n", nightCharge));
        sb.append(String.format("Trip Fare              : %s%n", tripFare));
        if (!couponDiscount.isZero()) sb.append(String.format("Coupon (%s)     : -%s%n", couponCode, couponDiscount));
        if (!previousFeesTotal.isZero()) sb.append(String.format("Previous Fees          : %s%n", previousFeesTotal));
        sb.append(String.format("Subtotal               : %s%n", subtotal));
        sb.append(String.format("GST (5%%)               : %s%n", gst));
        sb.append(String.format("TOTAL PAYABLE          : %s%n", total));
        sb.append("=============================================");
        return sb.toString();
    }
}
