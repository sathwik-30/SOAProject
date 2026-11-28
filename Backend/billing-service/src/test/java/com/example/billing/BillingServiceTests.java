package com.example.billing;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.example.billing.entity.Bill;
import com.example.billing.repository.BillRepository;
import com.example.billing.service.BillingService;

@SpringBootTest
@ActiveProfiles("test")
class BillingServiceTests {

    @Autowired
    private BillingService billingService;

    @Autowired
    private BillRepository billRepository;

    @BeforeEach
    void cleanDatabase() {
        billRepository.deleteAll();
        billRepository.flush();
    }

    @Test
    void createBillIsIdempotentAndInitializesToZeroPending() {
        Bill first = billingService.createBill(new Bill(101L, "alice", 999.0, "PAID"));
        assertEquals(0.0, first.getAmount());
        assertEquals("PENDING", first.getPaymentStatus());

        Bill retry = billingService.createBill(new Bill(101L, "alice", 0.0, "PENDING"));
        assertEquals(first.getId(), retry.getId());
        assertEquals(1, billRepository.count());

        assertThrows(IllegalStateException.class,
                () -> billingService.createBill(new Bill(101L, "bob", 0.0, "PENDING")));
    }

    @Test
    void updateBillAmountAndPaymentStatusPersist() {
        Bill created = billingService.createBill(new Bill(202L, "alice", 0.0, "PENDING"));
        Bill updated = billingService.updateBillAmount(202L, 125.456);
        assertEquals(125.46, updated.getAmount());

        Bill paid = billingService.updatePaymentStatus(created.getId(), "paid");
        assertEquals("PAID", paid.getPaymentStatus());

        List<Bill> myBills = billingService.getBillsByUsername("alice");
        assertEquals(1, myBills.size());
        assertEquals("PAID", myBills.get(0).getPaymentStatus());
    }
}
