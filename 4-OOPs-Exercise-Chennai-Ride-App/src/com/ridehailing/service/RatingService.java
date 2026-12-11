package com.ridehailing.service;

import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public class RatingService {
    private final CaptainService captainService;

    public RatingService(CaptainService captainService) {
        this.captainService = Objects.requireNonNull(captainService);
    }

    public void rateCaptain(Ride ride, int stars) throws InvalidRideStatusException {
        Objects.requireNonNull(ride);
        if (ride.getStatus() != RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Cannot rate captain on ride " + ride.getId() + " with status " + ride.getStatus());
        }
        if (ride.isCaptainRated()) {
            throw new IllegalStateException("Captain has already been rated for ride " + ride.getId());
        }
        ride.getCaptain().receiveRating(stars);
        ride.markCaptainRated();
    }

    public void rateCustomer(Ride ride, int stars) throws InvalidRideStatusException {
        Objects.requireNonNull(ride);
        if (ride.getStatus() != RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Cannot rate customer on ride " + ride.getId() + " with status " + ride.getStatus());
        }
        if (ride.isCustomerRated()) {
            throw new IllegalStateException("Customer has already been rated for ride " + ride.getId());
        }
        ride.getCustomer().receiveRating(stars);
        ride.markCustomerRated();
    }

    public List<Captain> leaderboard() {
        List<Captain> ranked = new ArrayList<>(captainService.getAll());
        Comparator<Captain> byRatingThenCount = new Comparator<>() {
            @Override
            public int compare(Captain c1, Captain c2) {
                int avgCmp = Double.compare(c2.getAverageRating(), c1.getAverageRating());
                if (avgCmp != 0) {
                    return avgCmp;
                }
                int countCmp = Integer.compare(c2.getRatingCount(), c1.getRatingCount());
                if (countCmp != 0) {
                    return countCmp;
                }
                return c1.getId().compareTo(c2.getId());
            }
        };
        ranked.sort(byRatingThenCount);
        return ranked;
    }

    public List<Captain> flaggedCaptains() {
        List<Captain> flagged = new ArrayList<>();
        for (Captain c : captainService.getAll()) {
            if (c.isFlagged()) {
                flagged.add(c);
            }
        }
        return flagged;
    }
}
