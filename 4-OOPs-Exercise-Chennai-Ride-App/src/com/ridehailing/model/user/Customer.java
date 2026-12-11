package com.ridehailing.model.user;

import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class Customer extends User {
    private static int idCounter = 1001;
    private static final Money MAX_TOP_UP = Money.of(10000);

    private final String upiId;
    private Money walletBalance;
    private final List<Ride> rideHistory;
    private final List<OutstandingFee> outstandingFees;
    private final Set<String> usedCoupons;

    public Customer(String name, String phone, Location initialLocation, String upiId) {
        super("CUS-" + (idCounter++), name, phone, initialLocation);
        if (upiId == null || !upiId.contains("@") || upiId.trim().length() < 3) {
            throw new IllegalArgumentException("Invalid UPI ID (must contain '@'): " + upiId);
        }
        this.upiId = upiId.trim();
        this.walletBalance = Money.ZERO;
        this.rideHistory = new ArrayList<>();
        this.outstandingFees = new ArrayList<>();
        this.usedCoupons = new HashSet<>();
    }

    @Override
    public String getRole() {
        return "Customer";
    }

    public String getUpiId() {
        return upiId;
    }

    public Money getWalletBalance() {
        return walletBalance;
    }

    public void topUpWallet(Money amount) {
        Objects.requireNonNull(amount, "Top-up amount cannot be null");
        if (amount.isZero() || amount.isGreaterThan(MAX_TOP_UP)) {
            throw new IllegalArgumentException("Top-up must be positive and at most " + MAX_TOP_UP);
        }
        this.walletBalance = this.walletBalance.plus(amount);
    }

    public void debitWallet(Money amount) throws InsufficientWalletBalanceException {
        Objects.requireNonNull(amount, "Debit amount cannot be null");
        if (this.walletBalance.isLessThan(amount)) {
            throw new InsufficientWalletBalanceException(this.walletBalance, amount);
        }
        this.walletBalance = this.walletBalance.minus(amount);
    }

    public void updateLocation(Location newLocation) {
        moveTo(newLocation);
    }

    public void addRideToHistory(Ride ride) {
        Objects.requireNonNull(ride, "Ride cannot be null");
        if (!rideHistory.contains(ride)) {
            rideHistory.add(ride);
        }
    }

    public List<Ride> getRideHistory() {
        return Collections.unmodifiableList(rideHistory);
    }

    public void addOutstandingFee(OutstandingFee fee) {
        outstandingFees.add(Objects.requireNonNull(fee, "Outstanding fee cannot be null"));
    }

    public List<OutstandingFee> getOutstandingFees() {
        return Collections.unmodifiableList(outstandingFees);
    }

    public Money getTotalOutstandingFeeAmount() {
        Money total = Money.ZERO;
        for (OutstandingFee fee : outstandingFees) {
            total = total.plus(fee.getAmount());
        }
        return total;
    }

    public List<OutstandingFee> consumeOutstandingFees() {
        List<OutstandingFee> snapshot = List.copyOf(outstandingFees);
        outstandingFees.clear();
        return snapshot;
    }

    public boolean hasUsedCoupon(String couponCode) {
        if (couponCode == null) return false;
        return usedCoupons.contains(couponCode.trim().toUpperCase());
    }

    public void markCouponUsed(String couponCode) {
        if (couponCode != null && !couponCode.isBlank()) {
            usedCoupons.add(couponCode.trim().toUpperCase());
        }
    }
}

