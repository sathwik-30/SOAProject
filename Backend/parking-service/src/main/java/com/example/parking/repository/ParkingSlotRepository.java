package com.example.parking.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.parking.entity.ParkingSlot;

public interface ParkingSlotRepository extends JpaRepository<ParkingSlot, Long> {

    /**
     * Atomically claims a free slot. Only one concurrent booking can change
     * the row from available=true to available=false.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update ParkingSlot p set p.available = false where p.id = :id and p.available = true")
    int claimIfAvailable(@Param("id") Long id);

    /**
     * Atomically releases an occupied slot.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update ParkingSlot p set p.available = true where p.id = :id and p.available = false")
    int releaseIfOccupied(@Param("id") Long id);
}
