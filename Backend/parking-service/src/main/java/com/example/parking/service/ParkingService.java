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
    public ParkingService(ParkingSlotRepository repository) { this.parkingSlotRepository = repository; }

    public ParkingSlot addSlot(ParkingSlot slot) {
        slot.setId(null);
        return parkingSlotRepository.save(slot);
    }

    public List<ParkingSlot> getAllSlots() { return parkingSlotRepository.findAll(); }
    public Optional<ParkingSlot> getSlotById(Long id) { return parkingSlotRepository.findById(id); }

    @Transactional
    public ParkingSlot updateSlot(Long id, ParkingSlot request) {
        ParkingSlot slot = parkingSlotRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Parking slot not found"));
        slot.setSlotNumber(request.getSlotNumber().trim());
        slot.setLocation(request.getLocation().trim());
        slot.setAvailable(request.isAvailable());
        return parkingSlotRepository.save(slot);
    }

    @Transactional
    public ParkingSlot updateAvailability(Long id, boolean available) {
        ParkingSlot slot = parkingSlotRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Parking slot not found"));
        slot.setAvailable(available);
        return parkingSlotRepository.save(slot);
    }

    public void deleteSlot(Long id) {
        if (!parkingSlotRepository.existsById(id)) throw new RuntimeException("Parking slot not found");
        parkingSlotRepository.deleteById(id);
    }
}