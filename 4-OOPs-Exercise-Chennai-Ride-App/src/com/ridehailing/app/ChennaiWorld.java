package com.ridehailing.app;

import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.CabPremium;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.CustomerService;
import com.ridehailing.time.SimulatedClock;
import java.time.LocalDateTime;
import java.util.List;

public final class ChennaiWorld {
    private ChennaiWorld() {}

    public static List<Customer> seedCustomers(CustomerService customerService) {
        Customer arun = new Customer("Arun Kumar", "+91 98401 11111", ChennaiPlaces.EGMORE, "arun@okhdfcbank");
        arun.topUpWallet(Money.of(2000));

        Customer priya = new Customer("Priya Sharma", "+91 98401 22222", ChennaiPlaces.T_NAGAR, "priya@okicici");
        priya.topUpWallet(Money.of(1500));

        Customer karthik = new Customer("Karthik Raja", "+91 98401 33333", ChennaiPlaces.ADYAR, "karthik@oksbi");
        karthik.topUpWallet(Money.of(500));

        Customer divya = new Customer("Divya Nair", "+91 98401 44444", ChennaiPlaces.VELACHERY, "divya@okaxis");
        divya.topUpWallet(Money.of(1000));

        List<Customer> all = List.of(arun, priya, karthik, divya);
        all.forEach(customerService::register);
        return all;
    }

    public static List<Captain> seedCaptains(CaptainService captainService, SimulatedClock clock) {
        LocalDateTime start = clock.now();

        Captain c1 = new Captain("Murugan", "+91 98402 10001", ChennaiPlaces.EGMORE,
                new Bike("TN-01-AB-1001", "Hero Splendor", "Black"));
        c1.verifyKyc();

        Captain c2 = new Captain("Senthil", "+91 98402 10002", ChennaiPlaces.T_NAGAR,
                new Bike("TN-09-CD-1002", "Honda Shine", "Red"));
        c2.verifyKyc();

        Captain c3 = new Captain("Bala", "+91 98402 10003", ChennaiPlaces.EGMORE,
                new Auto("TN-01-EF-2001", "Bajaj RE"));
        c3.verifyKyc();

        Captain c4 = new Captain("Kannan", "+91 98402 10004", ChennaiPlaces.ADYAR,
                new Auto("TN-07-GH-2002", "Piaggio Ape"), 60.0, 4, 18, Money.of(480), true);

        Captain c5 = new Captain("Ramesh", "+91 98402 10005", ChennaiPlaces.EGMORE,
                new CabEconomy("TN-01-IJ-3001", "Maruti Dzire"), 15.0);
        c5.verifyKyc();

        Captain c6 = new Captain("Suresh", "+91 98402 10006", ChennaiPlaces.CHENNAI_CENTRAL,
                new CabEconomy("TN-02-KL-3002", "Hyundai Aura", "Silver"));
        c6.verifyKyc();

        Captain c7 = new Captain("Vikram", "+91 98402 10007", ChennaiPlaces.VELACHERY,
                new CabPremium("TN-07-MN-4001", "Toyota Innova Crysta", "White"));
        c7.verifyKyc();

        Captain c8 = new Captain("Dinesh", "+91 98402 10008", ChennaiPlaces.KOYAMBEDU,
                new CabPremium("TN-10-OP-4002", "Maruti XL6", "Blue"), 60.0, 5, 17, Money.ZERO, false);

        List<Captain> all = List.of(c1, c2, c3, c4, c5, c6, c7, c8);
        for (Captain c : all) {
            captainService.register(c);
            if (c != c8) {
                try {
                    c.goOnline(c.getLocation(), start);
                } catch (CaptainNotEligibleException ignored) {}
            }
        }
        return all;
    }
}
