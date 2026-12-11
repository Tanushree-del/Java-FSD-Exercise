package com.ridehailing.model.payment;

import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Customer;
import java.util.Objects;

public class WalletPayment implements Payable {
    private final Customer customer;
    private PaymentStatus status = PaymentStatus.NOT_ATTEMPTED;
    private String resultMessage = "Not attempted";

    public WalletPayment(Customer customer) {
        this.customer = Objects.requireNonNull(customer);
    }

    // Narrows interface exception to InsufficientWalletBalanceException
    @Override
    public PaymentStatus pay(Money amount) throws InsufficientWalletBalanceException {
        if (status != PaymentStatus.NOT_ATTEMPTED) {
            throw new IllegalStateException("Payment object has already been used");
        }
        Objects.requireNonNull(amount);
        try {
            customer.debitWallet(amount);
            this.status = PaymentStatus.SUCCESS;
            this.resultMessage = String.format("Wallet payment of %s succeeded (Remaining balance: %s)",
                    amount, customer.getWalletBalance());
            return status;
        } catch (InsufficientWalletBalanceException e) {
            this.status = PaymentStatus.FAILED;
            this.resultMessage = e.getMessage();
            throw e;
        }
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.WALLET;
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
