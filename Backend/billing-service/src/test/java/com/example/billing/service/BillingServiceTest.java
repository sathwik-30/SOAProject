package com.example.billing.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.billing.entity.Bill;
import com.example.billing.repository.BillRepository;

@ExtendWith(MockitoExtension.class)
class BillingServiceTest {

    @Mock
    private BillRepository billRepository;

    @InjectMocks
    private BillingService billingService;

    @Test
    void newBillAlwaysStartsAtZeroEvenIfCallerSendsLegacyDefaultAmount() {
        when(billRepository.findFirstByBookingIdOrderByIdDesc(42L))
                .thenReturn(Optional.empty());
        when(billRepository.save(any(Bill.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Bill request = new Bill(42L, "ravi", 1000.0, "PENDING");
        Bill saved = billingService.createBill(request);

        assertEquals(0.0, saved.getAmount());
        assertEquals("PENDING", saved.getPaymentStatus());
        verify(billRepository).save(request);
    }

    @Test
    void checkoutAmountCanBeUpdatedToZero() {
        Bill existing = new Bill(43L, "ravi", 1000.0, "PENDING");
        when(billRepository.findFirstByBookingIdOrderByIdDesc(43L))
                .thenReturn(Optional.of(existing));
        when(billRepository.save(existing)).thenReturn(existing);

        Bill updated = billingService.updateBillAmount(43L, 0.0);

        assertEquals(0.0, updated.getAmount());
        assertEquals("PENDING", updated.getPaymentStatus());
    }
}
