package com.example.booking.controller;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.example.booking.entity.Booking;
import com.example.booking.service.BookingService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/bookings")
public class BookingController {
    private final BookingService bookingService;
    public BookingController(BookingService bookingService) { this.bookingService = bookingService; }

    @PostMapping
    public ResponseEntity<Booking> createBooking(@Valid @RequestBody Booking booking,
            @RequestHeader("X-Username") String authenticatedUsername) {
        booking.setUsername(authenticatedUsername);
        return ResponseEntity.status(HttpStatus.CREATED).body(bookingService.createBooking(booking));
    }

    @GetMapping
    public ResponseEntity<List<Booking>> getAllBookings() {
        return ResponseEntity.ok(bookingService.getAllBookings());
    }

    @GetMapping("/my")
    public ResponseEntity<List<Booking>> getMyBookings(@RequestHeader("X-Username") String username) {
        return ResponseEntity.ok(bookingService.getBookingsForUser(username));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Booking> getBookingById(@PathVariable Long id) {
        return ResponseEntity.ok(bookingService.getBookingById(id));
    }

    @PostMapping("/{id}/check-in")
    public ResponseEntity<Booking> checkIn(@PathVariable Long id,
            @RequestHeader("X-Username") String username) {
        return ResponseEntity.ok(bookingService.checkIn(id, username));
    }

    @PostMapping("/{id}/check-out")
    public ResponseEntity<Booking> checkOut(@PathVariable Long id,
            @RequestHeader("X-Username") String username) {
        return ResponseEntity.ok(bookingService.checkOut(id, username));
    }

    @PostMapping("/{id}/admin-release")
    public ResponseEntity<Booking> adminRelease(@PathVariable Long id) {
        return ResponseEntity.ok(bookingService.adminRelease(id));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<Booking> updateStatus(@PathVariable Long id,
            @RequestBody Map<String, String> request) {
        return ResponseEntity.ok(bookingService.updateBookingStatus(id, request.get("status")));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteBooking(@PathVariable Long id) {
        bookingService.deleteBooking(id);
        return ResponseEntity.noContent().build();
    }
}