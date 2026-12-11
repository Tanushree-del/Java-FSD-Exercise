# Chennai Ride App

A core Java 17 ride-hailing engine for Chennai supporting Bike, Auto, Cab Economy, and Cab Premium rides, dynamic surge pricing, multi-channel notifications, payment retries, and end-of-day financial reconciliation.

## How to Compile and Run

### Windows
```bat
build.bat
```

### Mac / Linux / Manual Compilation (Java 17)
```bash
mkdir -p out
javac --release 17 -d out \$(find src -name "*.java")
java -cp out com.ridehailing.check.SelfCheck
java -cp out com.ridehailing.app.ChennaiRideApp
```

## OOPs Concepts Mapping

| OOPs Concept | Where It Appears (Class + Method / Field) |
|---|---|
| **Encapsulation** | All domain classes use `private` fields; `Ride` has no `setStatus()`—state transitions occur strictly via `assignCaptain()`, `markArrived()`, `start()`, `complete()`, and `cancel()`. |
| **Abstraction (abstract class)** | `User`, `Vehicle`, and `Cab` are declared `abstract` with abstract template methods (`getRole()`, `baseFare()`, `luggageCapacity()`). |
| **Abstraction (interface)** | `Payable` (`pay()`, `method()`, `status()`, `resultMessage()`) and `Notifier` (`notify()`, `handles()`). |
| **Hierarchical inheritance** | `User` -> `Customer`, `Captain`; `Vehicle` -> `Bike`, `Auto`, `Cab`. |
| **Multilevel inheritance** | `Vehicle` -> `Cab` -> `CabEconomy`, `CabPremium`. |
| **Runtime polymorphism** | `Vehicle.calculateBaseFare(double, long)` invokes subclass-overridden methods (`baseFare()`, `perKmRate()`, `perMinuteRate()`, `minimumFare()`). |
| **Dynamic dispatch** | `PaymentService.processPayment(Payable, Money)` calls `payable.pay(amount)` without checking concrete payment classes (`instanceof` is never used). |
| **Method overloading** | Three chained `Captain(...)` constructors using `this(...)`, two chained `Vehicle(...)` constructors, `Money.of(...)` factories, and three overloaded `RideService.bookRide(...)` methods. |
| **Composition** | `Captain` holds a `private final Vehicle` reference assigned once at construction. |
| **Aggregation** | `Ride` references independent `Customer` and `Captain` entities. |
| **Immutability / value object** | `Money`, `Location`, `FareReceipt`, `FareEstimate`, `RideRequest`, `TimelineEntry`, and `OutstandingFee` are `final` classes with `final` fields and no mutators. |
| **Enums with fields & methods** | `VehicleType` (`canCarry()`), `RideStatus` (`isActive()`, `canBeCancelled()`), `CaptainStatus` (`canReceiveOffers()`), `PaymentMethod`, and `CancellationReason` (`isAllowedFor()`). |
| **`static` members** | Auto-incrementing ID counters (`Customer.idCounter`, `Captain.idCounter`, `Ride.idCounter`), `Money.ZERO`, `FareReceipt.GST_PERCENT`, `EarningsService.COMMISSION_PERCENT`, and nested class `EarningsService.DayEarnings`. |
| **`final` keyword** | `final` classes (`Money`, `Location`, `Bike`, `Auto`, `CabEconomy`, `CabPremium`, `FareReceipt`), `final` methods (`Vehicle.calculateBaseFare()`, `User.equals()`, `User.hashCode()`), and `final` fields. |
| **`equals()` / `hashCode()` / `toString()`** | Entity equality by `id` in `User` and `Ride`; registration number equality in `Vehicle`; value/coordinate equality in `Money` and `Location`. |
| **Custom exceptions** | Checked `RideHailingException` hierarchy (`InvalidBookingException`, `OutOfServiceAreaException`, `ActiveRideExistsException`, `PaymentPendingException`, `NoCaptainAvailableException`, `CaptainNotEligibleException`, `CaptainBusyException`, `InvalidRideStatusException`, `InvalidOtpException`, `InsufficientWalletBalanceException`). |

## Checked vs. Unchecked Exception Design

- **Checked Exceptions (`RideHailingException` hierarchy):** Used for expected **business outcomes** that callers must explicitly anticipate and recover from—such as out-of-area locations, no available captains, wrong OTP attempts, active ride conflicts, or insufficient wallet balance.
- **Unchecked Exceptions (`IllegalArgumentException` / `IllegalStateException`):** Used for **programming mistakes and invariant violations** that should never occur in valid code—such as negative `Money` amounts, null arguments, malformed Tamil Nadu license plates, or attempting to reuse a single-use `Payable` object.

## Class Diagram

```mermaid
classDiagram
    class User {
        <<abstract>>
        -String id
        -String name
        -String phone
        -Location location
        +getRole()* String
        +receiveRating(int) void
        +getAverageRating() double
    }
    class Customer {
        -String upiId
        -Money walletBalance
        -List~Ride~ rideHistory
        +topUpWallet(Money) void
        +debitWallet(Money) void
    }
    class Captain {
        -Vehicle vehicle
        -CaptainStatus status
        -Money duesOwed
        +verifyKyc() void
        +goOnline(Location, LocalDateTime) void
        +acceptRide(String, LocalDateTime) void
    }
    class Vehicle {
        <<abstract>>
        -String registrationNumber
        -String model
        -String colour
        +calculateBaseFare(double, long) Money
        +travelMinutes(double, boolean, boolean) long
    }
    class Bike
    class Auto
    class Cab {
        <<abstract>>
        +luggageCapacity()* int
    }
    class CabEconomy
    class CabPremium
    class Ride {
        -String id
        -RideStatus status
        -Customer customer
        -Captain captain
        +assignCaptain(...) void
        +start(...) void
        +complete(...) void
        +cancel(...) void
    }
    class Payable {
        <<interface>>
        +pay(Money) PaymentStatus
    }
    class UpiPayment
    class CashPayment
    class WalletPayment
    class Notifier {
        <<interface>>
        +notify(User, RideEvent, String) void
    }
    class PushNotifier
    class SmsNotifier
    class WhatsAppNotifier

    User <|-- Customer
    User <|-- Captain
    Captain *-- Vehicle : has-a
    Vehicle <|-- Bike
    Vehicle <|-- Auto
    Vehicle <|-- Cab
    Cab <|-- CabEconomy
    Cab <|-- CabPremium
    Ride o-- Customer : refers-to
    Ride o-- Captain : refers-to
    Payable <|.. UpiPayment
    Payable <|.. CashPayment
    Payable <|.. WalletPayment
    Notifier <|.. PushNotifier
    Notifier <|.. SmsNotifier
    Notifier <|.. WhatsAppNotifier
```
