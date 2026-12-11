package com.ridehailing.service;

import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.CashPayment;
import com.ridehailing.model.payment.Payable;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.payment.UpiPayment;
import com.ridehailing.model.payment.WalletPayment;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import java.util.Objects;
import java.util.Random;

public class PaymentService {
    private final Random random;
    private boolean upiBankOutage = false;

    public PaymentService(Random random) {
        this.random = Objects.requireNonNull(random, "Random cannot be null");
    }

    public void setUpiBankOutage(boolean upiBankOutage) {
        this.upiBankOutage = upiBankOutage;
    }

    public boolean isUpiBankOutage() {
        return upiBankOutage;
    }

    public Payable createPayable(PaymentMethod method, Customer customer, Captain captain) {
        Objects.requireNonNull(method, "Payment method cannot be null");
        return switch (method) {
            case UPI -> new UpiPayment(customer, upiBankOutage, random);
            case CASH -> new CashPayment(captain);
            case WALLET -> new WalletPayment(customer);
        };
    }

    // Dynamic dispatch: invokes payable.pay(amount) without checking concrete class
    public PaymentStatus processPayment(Payable payable, Money amount) throws RideHailingException {
        Objects.requireNonNull(payable, "Payable cannot be null");
        Objects.requireNonNull(amount, "Amount cannot be null");
        return payable.pay(amount);
    }
}
