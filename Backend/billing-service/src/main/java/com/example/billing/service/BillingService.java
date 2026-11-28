package com.example.billing.service;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.example.billing.entity.Bill;
import com.example.billing.repository.BillRepository;

@Service
public class BillingService {
    private final BillRepository billRepository;
    public BillingService(BillRepository billRepository) { this.billRepository = billRepository; }

    public Bill createBill(Bill bill) {
        bill.setId(null);
        bill.setPaymentStatus("PENDING");
        return billRepository.save(bill);
    }

    /**
     * Updates the automatically generated bill for a booking at checkout.
     * A bill is created with ₹0 when the booking is made.
     */
    @Transactional
    public Bill updateBillAmount(Long bookingId, double amount) {
        if (amount < 0 || !Double.isFinite(amount)) {
            throw new IllegalArgumentException("Bill amount cannot be negative or invalid");
        }
        Bill bill = billRepository.findFirstByBookingIdOrderByIdDesc(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Bill not found for booking"));
        bill.setAmount(Math.round(amount * 100.0) / 100.0);
        return billRepository.save(bill);
    }

    public List<Bill> getAllBills() { return billRepository.findAll(); }

    public Bill getBillById(Long id) {
        return billRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Bill not found"));
    }

    public List<Bill> getBillsByUsername(String username) {
        return billRepository.findByUsername(username);
    }

    @Transactional
    public Bill updatePaymentStatus(Long id, String status) {
        if (status == null || !List.of("PENDING", "PAID", "FAILED", "REFUNDED").contains(status.toUpperCase()))
            throw new IllegalArgumentException("Invalid payment status");
        Bill bill = getBillById(id);
        bill.setPaymentStatus(status.toUpperCase());
        return billRepository.save(bill);
    }

    public void deleteBill(Long id) {
        if (!billRepository.existsById(id)) throw new RuntimeException("Bill not found");
        billRepository.deleteById(id);
    }
}