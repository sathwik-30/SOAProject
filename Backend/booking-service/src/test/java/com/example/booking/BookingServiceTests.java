package com.example.booking;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.booking.client.BillingClient;
import com.example.booking.client.ParkingClient;
import com.example.booking.dto.ParkingSlotResponse;
import com.example.booking.entity.Booking;
import com.example.booking.repository.BookingRepository;
import com.example.booking.service.BookingService;

@ExtendWith(MockitoExtension.class)
class BookingServiceTests {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private ParkingClient parkingClient;

    @Mock
    private BillingClient billingClient;

    @InjectMocks
    private BookingService bookingService;

    @Test
    void createBookingReleasesSlotIfBillingFails() {
        ParkingSlotResponse slot = new ParkingSlotResponse();
        slot.setId(10L);
        slot.setAvailable(true);

        Booking booking = new Booking("alice", 10L, "2026-11-29", null);
        when(parkingClient.getParkingSlot(10L)).thenReturn(slot);
        when(bookingRepository.saveAndFlush(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            b.setId(55L);
            return b;
        });
        when(billingClient.createBill(any())).thenThrow(new RuntimeException("Billing down"));

        assertThrows(RuntimeException.class, () -> bookingService.createBooking(booking));
        verify(parkingClient).updateAvailability(10L, false);
        verify(parkingClient).updateAvailability(10L, true);
    }

    @Test
    void checkOutCalculatesFreeAndProratedFeesCorrectly() {
        Booking underOneHour = new Booking("alice", 1L, "2026-11-29", "ACTIVE");
        underOneHour.setId(1L);
        underOneHour.setCheckInTime(LocalDateTime.now().minusMinutes(45));

        when(bookingRepository.findById(1L)).thenReturn(Optional.of(underOneHour));
        when(bookingRepository.saveAndFlush(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        Booking completedFree = bookingService.checkOut(1L, "alice");
        assertEquals("COMPLETED", completedFree.getStatus());
        verify(billingClient).updateBillAmount(1L, 0.0);
        verify(parkingClient).updateAvailability(1L, true);

        Booking ninetyMinutes = new Booking("alice", 2L, "2026-11-29", "ACTIVE");
        ninetyMinutes.setId(2L);
        ninetyMinutes.setCheckInTime(LocalDateTime.now().minusMinutes(90));

        when(bookingRepository.findById(2L)).thenReturn(Optional.of(ninetyMinutes));

        bookingService.checkOut(2L, "alice");
        verify(billingClient).updateBillAmount(eq(2L), doubleThat(amount -> amount >= 149.9 && amount <= 150.1));
        verify(parkingClient).updateAvailability(2L, true);
    }

    @Test
    void checkInRejectsNonOwner() {
        Booking booking = new Booking("alice", 1L, "2026-11-29", "BOOKED");
        booking.setId(5L);
        when(bookingRepository.findById(5L)).thenReturn(Optional.of(booking));

        assertThrows(SecurityException.class, () -> bookingService.checkIn(5L, "bob"));
    }
}
