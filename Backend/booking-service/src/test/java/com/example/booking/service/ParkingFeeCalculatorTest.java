package com.example.booking.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class ParkingFeeCalculatorTest {
    private final LocalDateTime start = LocalDateTime.of(2026, 11, 28, 10, 0);

    @Test
    void staysOfOneHourOrLessAreFree() {
        assertEquals(0.0, ParkingFeeCalculator.calculate(start, start.plusMinutes(30)));
        assertEquals(0.0, ParkingFeeCalculator.calculate(start, start.plusHours(1)));
    }

    @Test
    void chargesFullDurationAfterFreeThresholdIsCrossed() {
        assertEquals(125.0, ParkingFeeCalculator.calculate(start, start.plusMinutes(75)));
        assertEquals(150.0, ParkingFeeCalculator.calculate(start, start.plusMinutes(90)));
        assertEquals(200.0, ParkingFeeCalculator.calculate(start, start.plusHours(2)));
        assertEquals(250.0, ParkingFeeCalculator.calculate(start, start.plusMinutes(150)));
    }

    @Test
    void invalidOrMissingTimesAreFree() {
        assertEquals(0.0, ParkingFeeCalculator.calculate(null, start));
        assertEquals(0.0, ParkingFeeCalculator.calculate(start, null));
        assertEquals(0.0, ParkingFeeCalculator.calculate(start, start));
        assertEquals(0.0, ParkingFeeCalculator.calculate(start, start.minusMinutes(1)));
    }
}
