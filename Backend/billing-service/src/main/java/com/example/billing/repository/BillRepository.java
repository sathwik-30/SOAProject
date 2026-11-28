package com.example.billing.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.billing.entity.Bill;

public interface BillRepository extends JpaRepository<Bill, Long> {

    List<Bill> findByUsernameOrderByIdDesc(String username);

    List<Bill> findAllByOrderByIdDesc();

    List<Bill> findAllByBookingIdOrderByIdDesc(Long bookingId);

    Optional<Bill> findFirstByBookingIdOrderByIdDesc(Long bookingId);
}
