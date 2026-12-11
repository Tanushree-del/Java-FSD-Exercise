package com.ridehailing.model.payment;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Customer;
import java.util.Objects;
import java.util.Random;

public class UpiPayment implements Payable {
    private final Customer customer;
    private final boolean bankOutage;
    private final Random random;
    private PaymentStatus status = PaymentStatus.NOT_ATTEMPTED;
    private String resultMessage = "Not attempted";
    private String upiReference;

    public UpiPayment(Customer customer, boolean bankOutage, Random random) {
        this.customer = Objects.requireNonNull(customer);
        this.bankOutage = bankOutage;
        this.random = Objects.requireNonNull(random);
    }

    // Overriding method declares NO checked exceptions (narrowing throws clause)
    @Override
    public PaymentStatus pay(Money amount) {
        if (status != PaymentStatus.NOT_ATTEMPTED) {
            throw new IllegalStateException("Payment object has already been used");
        }
        Objects.requireNonNull(amount);

        if (bankOutage) {
            this.status = PaymentStatus.FAILED;
            this.resultMessage = "UPI payment failed: Bank server outage for " + customer.getUpiId();
            return status;
        }

        long refNumber = 100_000_000_000L + (Math.abs(random.nextLong()) % 900_000_000_000L);
        this.upiReference = String.valueOf(refNumber);
        this.status = PaymentStatus.SUCCESS;
        this.resultMessage = String.format("UPI payment of %s succeeded via %s (Ref: %s)",
                amount, customer.getUpiId(), upiReference);
        return status;
    }

    public String getUpiReference() {
        return upiReference;
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.UPI;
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
