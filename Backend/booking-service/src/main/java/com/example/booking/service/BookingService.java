package com.example.booking.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.booking.client.BillingClient;
import com.example.booking.client.ParkingClient;
import com.example.booking.dto.BillingRequest;
import com.example.booking.dto.ParkingSlotResponse;
import com.example.booking.entity.Booking;
import com.example.booking.repository.BookingRepository;

@Service
public class BookingService {
    private final BookingRepository bookingRepository;
    private final ParkingClient parkingClient;
    private final BillingClient billingClient;

    public BookingService(BookingRepository repository, ParkingClient parkingClient,
                          BillingClient billingClient) {
        this.bookingRepository = repository;
        this.parkingClient = parkingClient;
        this.billingClient = billingClient;
    }

    @Transactional
    public Booking createBooking(Booking booking) {
        if (booking.getUsername() == null || booking.getUsername().isBlank()) {
            throw new IllegalArgumentException("Authenticated username is required");
        }
        if (booking.getParkingSlotId() == null) {
            throw new IllegalArgumentException("Parking slot ID is required");
        }

        ParkingSlotResponse slot = parkingClient.getParkingSlot(booking.getParkingSlotId());
        if (slot == null || !slot.isAvailable()) {
            throw new IllegalStateException("Parking slot is not available");
        }

        // Claim at the parking service using an atomic database update.
        // If anything in this service fails, release the remote slot as compensation.
        parkingClient.updateAvailability(booking.getParkingSlotId(), false);
        try {
            booking.setId(null);
            booking.setUsername(booking.getUsername().trim());
            booking.setStatus("BOOKED");
            Booking saved = bookingRepository.saveAndFlush(booking);
            billingClient.createBill(new BillingRequest(saved.getId(), saved.getUsername(), 0.0));
            return saved;
        } catch (RuntimeException ex) {
            try {
                parkingClient.updateAvailability(booking.getParkingSlotId(), true);
            } catch (RuntimeException releaseError) {
                ex.addSuppressed(releaseError);
            }
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public List<Booking> getAllBookings() {
        return bookingRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<Booking> getBookingsForUser(String username) {
        return bookingRepository.findByUsernameOrderByIdDesc(username);
    }

    @Transactional(readOnly = true)
    public Booking getBookingById(Long id) {
        return bookingRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Booking not found"));
    }

    @Transactional
    public Booking checkIn(Long id, String username) {
        Booking booking = getBookingById(id);
        ensureOwner(booking, username);
        if (!"BOOKED".equals(booking.getStatus())) {
            throw new IllegalStateException("Only BOOKED bookings can be checked in");
        }
        booking.setStatus("ACTIVE");
        booking.setCheckInTime(LocalDateTime.now());
        return bookingRepository.save(booking);
    }

    @Transactional
    public Booking checkOut(Long id, String username) {
        Booking booking = getBookingById(id);
        ensureOwner(booking, username);
        return completeBookingAndReleaseSlot(booking);
    }

    @Transactional
    public Booking adminRelease(Long id) {
        return completeBookingAndReleaseSlot(getBookingById(id));
    }

    private void ensureOwner(Booking booking, String username) {
        if (username == null || !booking.getUsername().equals(username)) {
            throw new SecurityException("You can only manage your own booking");
        }
    }

    private Booking completeBookingAndReleaseSlot(Booking booking) {
        if (!"ACTIVE".equals(booking.getStatus()) && !"BOOKED".equals(booking.getStatus())) {
            throw new IllegalStateException("Only BOOKED or ACTIVE bookings can be checked out");
        }

        booking.setStatus("COMPLETED");
        booking.setCheckOutTime(LocalDateTime.now());
        Booking completed = bookingRepository.saveAndFlush(booking);

        // Calculate and persist the final parking charge when the customer checks out.
        billingClient.updateBillAmount(booking.getId(),
                calculateParkingCharge(booking.getCheckInTime(), booking.getCheckOutTime()));

        // Release only after the booking update and bill have been persisted successfully.
        parkingClient.updateAvailability(booking.getParkingSlotId(), true);
        return completed;
    }

    /**
     * Admin status changes must also update the parking service. A status-only
     * database update previously left slots stuck as assigned or incorrectly free.
     */
    @Transactional
    public Booking updateBookingStatus(Long id, String requestedStatus) {
        if (requestedStatus == null || requestedStatus.isBlank()) {
            throw new IllegalArgumentException("Booking status is required");
        }

        String target = requestedStatus.trim().toUpperCase(Locale.ROOT);
        if (!List.of("BOOKED", "CANCELLED", "COMPLETED").contains(target)) {
            throw new IllegalArgumentException("Status must be BOOKED, CANCELLED or COMPLETED");
        }

        Booking booking = getBookingById(id);
        String current = booking.getStatus() == null ? "" : booking.getStatus().toUpperCase(Locale.ROOT);

        if (target.equals(current)) {
            return booking;
        }

        if ("BOOKED".equals(target)) {
            if (!"CANCELLED".equals(current)) {
                throw new IllegalStateException("Only a CANCELLED booking can be reactivated");
            }
            ParkingSlotResponse slot = parkingClient.getParkingSlot(booking.getParkingSlotId());
            if (slot == null || !slot.isAvailable()) {
                throw new IllegalStateException("Parking slot is not available");
            }
            parkingClient.updateAvailability(booking.getParkingSlotId(), false);
            booking.setCheckInTime(null);
            booking.setCheckOutTime(null);
        } else {
            if (!"BOOKED".equals(current) && !"ACTIVE".equals(current)) {
                throw new IllegalStateException("Only BOOKED or ACTIVE bookings can be closed");
            }
            booking.setCheckOutTime(LocalDateTime.now());
        }

        booking.setStatus(target);
        Booking updated = bookingRepository.saveAndFlush(booking);

        if ("COMPLETED".equals(target)) {
            billingClient.updateBillAmount(booking.getId(),
                    calculateParkingCharge(booking.getCheckInTime(), booking.getCheckOutTime()));
        }

        if ("CANCELLED".equals(target) || "COMPLETED".equals(target)) {
            parkingClient.updateAvailability(booking.getParkingSlotId(), true);
        }
        return updated;
    }

    /**
     * ParkGrid fee policy:
     * - Total duration up to and including 60 minutes: FREE.
     * - If total duration exceeds 60 minutes, charge ₹100/hour from the
     *   beginning of the stay, prorated by minutes.
     *
     * Examples: 60m = ₹0, 75m = ₹125, 90m = ₹150, 120m = ₹200.
     */
    private double calculateParkingCharge(LocalDateTime checkIn, LocalDateTime checkOut) {
        if (checkIn == null || checkOut == null || !checkOut.isAfter(checkIn)) {
            return 0.0;
        }

        Duration duration = Duration.between(checkIn, checkOut);
        if (duration.compareTo(Duration.ofHours(1)) <= 0) {
            return 0.0;
        }

        double totalMinutes = duration.toMillis() / 60_000.0;
        double charge = (totalMinutes / 60.0) * 100.0;
        return Math.round(charge * 100.0) / 100.0;
    }

    @Transactional
    public void deleteBooking(Long id) {
        Booking booking = getBookingById(id);
        boolean occupiesSlot = "BOOKED".equalsIgnoreCase(booking.getStatus())
                || "ACTIVE".equalsIgnoreCase(booking.getStatus());

        bookingRepository.delete(booking);
        bookingRepository.flush();

        if (occupiesSlot) {
            parkingClient.updateAvailability(booking.getParkingSlotId(), true);
        }
    }
}
