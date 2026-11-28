package com.example.booking.service;

import java.util.List;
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

    public BookingService(BookingRepository repository, ParkingClient parkingClient, BillingClient billingClient) {
        this.bookingRepository = repository;
        this.parkingClient = parkingClient;
        this.billingClient = billingClient;
    }

    @Transactional
    public Booking createBooking(Booking booking) {
        if (booking.getUsername() == null || booking.getUsername().isBlank())
            throw new IllegalArgumentException("Authenticated username is required");
        ParkingSlotResponse slot = parkingClient.getParkingSlot(booking.getParkingSlotId());
        if (!slot.isAvailable()) throw new IllegalStateException("Parking slot is not available");

        booking.setUsername(booking.getUsername().trim());
        booking.setStatus("BOOKED");
        Booking saved = bookingRepository.save(booking);
        parkingClient.updateAvailability(booking.getParkingSlotId(), false);
        billingClient.createBill(new BillingRequest(saved.getId(), saved.getUsername(), 1000.0));
        return saved;
    }

    public List<Booking> getAllBookings() { return bookingRepository.findAll(); }

    public List<Booking> getBookingsForUser(String username) {
        return bookingRepository.findByUsernameOrderByIdDesc(username);
    }

    public Booking getBookingById(Long id) {
        return bookingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Booking not found"));
    }

    @Transactional
    public Booking updateBookingStatus(Long id, String status) {
        if (status == null || !List.of("BOOKED", "CANCELLED", "COMPLETED").contains(status.toUpperCase()))
            throw new IllegalArgumentException("Status must be BOOKED, CANCELLED or COMPLETED");
        Booking booking = getBookingById(id);
        booking.setStatus(status.toUpperCase());
        return bookingRepository.save(booking);
    }

    public void deleteBooking(Long id) {
        if (!bookingRepository.existsById(id)) throw new RuntimeException("Booking not found");
        bookingRepository.deleteById(id);
    }
}