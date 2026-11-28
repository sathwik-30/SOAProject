package com.example.billing.controller;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.example.billing.entity.Bill;
import com.example.billing.service.BillingService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/billing")
public class BillingController {
    private final BillingService billingService;
    public BillingController(BillingService billingService) { this.billingService = billingService; }

    @PostMapping
    public ResponseEntity<Bill> createBill(@Valid @RequestBody Bill bill) {
        return ResponseEntity.status(HttpStatus.CREATED).body(billingService.createBill(bill));
    }

    // Called directly by Booking-Service, not exposed through the API Gateway.
    @PutMapping("/internal/bookings/{bookingId}/amount")
    public ResponseEntity<Bill> updateBillAmount(@PathVariable Long bookingId,
            @RequestParam double amount) {
        return ResponseEntity.ok(billingService.updateBillAmount(bookingId, amount));
    }

    @GetMapping
    public ResponseEntity<List<Bill>> getAllBills() {
        return ResponseEntity.ok(billingService.getAllBills());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Bill> getBillById(@PathVariable Long id) {
        return ResponseEntity.ok(billingService.getBillById(id));
    }

    @GetMapping("/my")
    public ResponseEntity<List<Bill>> getMyBills(@RequestHeader("X-Username") String username) {
        return ResponseEntity.ok(billingService.getBillsByUsername(username));
    }

    @PatchMapping("/{id}/payment-status")
    public ResponseEntity<Bill> updatePaymentStatus(@PathVariable Long id,
            @RequestBody Map<String, String> request) {
        return ResponseEntity.ok(billingService.updatePaymentStatus(id, request.get("paymentStatus")));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteBill(@PathVariable Long id) {
        billingService.deleteBill(id);
        return ResponseEntity.noContent().build();
    }
}