package com.ridehailing.model.payment;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;
import java.util.Objects;

public class CashPayment implements Payable {
    private final Captain captain;
    private PaymentStatus status = PaymentStatus.NOT_ATTEMPTED;
    private String resultMessage = "Not attempted";

    public CashPayment(Captain captain) {
        this.captain = Objects.requireNonNull(captain);
    }

    // Overriding method declares NO checked exceptions
    @Override
    public PaymentStatus pay(Money amount) {
        if (status != PaymentStatus.NOT_ATTEMPTED) {
            throw new IllegalStateException("Payment object has already been used");
        }
        Objects.requireNonNull(amount);
        this.status = PaymentStatus.SUCCESS;
        this.resultMessage = String.format("Cash payment of %s collected by Captain %s (%s)",
                amount, captain.getName(), captain.getId());
        return status;
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.CASH;
    }

    @Override
    public PaymentStatus status() {
        return status;
    }

    @Override
    public String resultMessage() {
        return resultMessage;
    }
}
