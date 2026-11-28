package com.example.booking.controller;

import java.util.List;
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
}