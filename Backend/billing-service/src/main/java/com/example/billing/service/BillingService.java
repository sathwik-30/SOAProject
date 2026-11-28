package com.example.billing.service;

import java.util.List;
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