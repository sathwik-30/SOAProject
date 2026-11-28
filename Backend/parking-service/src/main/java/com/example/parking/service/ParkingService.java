package com.example.parking.service;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.parking.entity.ParkingSlot;
import com.example.parking.repository.ParkingSlotRepository;

@Service
public class ParkingService {
    private final ParkingSlotRepository parkingSlotRepository;

    public ParkingService(ParkingSlotRepository repository) {
        this.parkingSlotRepository = repository;
    }

    @Transactional
    public ParkingSlot addSlot(ParkingSlot slot) {
        slot.setId(null);
        slot.setSlotNumber(slot.getSlotNumber().trim());
        slot.setLocation(slot.getLocation().trim());
        // New slots are always free. Clients cannot create an occupied slot.
        slot.setAvailable(true);
        return parkingSlotRepository.saveAndFlush(slot);
    }

    @Transactional(readOnly = true)
    public List<ParkingSlot> getAllSlots() {
        return parkingSlotRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<ParkingSlot> getSlotById(Long id) {
        return parkingSlotRepository.findById(id);
    }

    @Transactional
    public ParkingSlot updateSlot(Long id, ParkingSlot request) {
        ParkingSlot slot = findSlot(id);

        // Updating descriptive fields must never overwrite assignment state.
        slot.setSlotNumber(request.getSlotNumber().trim());
        slot.setLocation(request.getLocation().trim());
        return parkingSlotRepository.saveAndFlush(slot);
    }

    /**
     * available=false claims a slot for a booking.
     * available=true releases it after cancellation, checkout or deletion.
     * The repository update is atomic to prevent two bookings claiming one slot.
     */
    @Transactional
    public ParkingSlot updateAvailability(Long id, boolean available) {
        ParkingSlot slot = findSlot(id);

        if (!available) {
            int updated = parkingSlotRepository.claimIfAvailable(id);
            if (updated == 0) {
                throw new IllegalStateException("Parking slot is already assigned");
            }
        } else {
            // Releasing an already-free slot is safe and idempotent.
            parkingSlotRepository.releaseIfOccupied(id);
        }

        return findSlot(id);
    }

    @Transactional
    public void deleteSlot(Long id) {
        ParkingSlot slot = findSlot(id);
        if (!slot.isAvailable()) {
            throw new IllegalStateException(
                    "Cannot delete an assigned parking slot. Complete or cancel its booking first.");
        }

        parkingSlotRepository.delete(slot);
        parkingSlotRepository.flush();
    }

    private ParkingSlot findSlot(Long id) {
        return parkingSlotRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Parking slot not found"));
    }
}
