package com.example.booking.service;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Centralized ParkGrid parking fee policy.
 *
 * Up to and including 60 minutes is free. Once the stay exceeds 60 minutes,
 * the full stay is charged at ₹100 per hour, prorated by elapsed minutes.
 */
public final class ParkingFeeCalculator {
    private static final Duration FREE_LIMIT = Duration.ofHours(1);
    private static final double HOURLY_RATE = 100.0;

    private ParkingFeeCalculator() {
    }

    public static double calculate(LocalDateTime checkIn, LocalDateTime checkOut) {
        if (checkIn == null || checkOut == null || !checkOut.isAfter(checkIn)) {
            return 0.0;
        }

        Duration duration = Duration.between(checkIn, checkOut);
        if (duration.compareTo(FREE_LIMIT) <= 0) {
            return 0.0;
        }

        double charge = duration.toMillis() / 3_600_000.0 * HOURLY_RATE;
        return Math.round(charge * 100.0) / 100.0;
    }
}
