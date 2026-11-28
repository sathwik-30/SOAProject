package com.example.parking;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.example.parking.entity.ParkingSlot;
import com.example.parking.repository.ParkingSlotRepository;
import com.example.parking.service.ParkingService;

@SpringBootTest
@ActiveProfiles("test")
class ParkingServiceStateTests {

    @Autowired
    private ParkingService parkingService;

    @Autowired
    private ParkingSlotRepository repository;

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAll();
        repository.flush();
    }

    @Test
    void editingSlotMustNotTurnAssignedSlotBackToAvailable() {
        ParkingSlot slot = parkingService.addSlot(new ParkingSlot("A-01", "Ground floor", true));
        parkingService.updateAvailability(slot.getId(), false);

        ParkingSlot edit = new ParkingSlot("A-01", "Basement", true);
        ParkingSlot updated = parkingService.updateSlot(slot.getId(), edit);

        assertFalse(updated.isAvailable());
        assertEquals("Basement", updated.getLocation());
    }

    @Test
    void assignedSlotCannotBeDeleted() {
        ParkingSlot slot = parkingService.addSlot(new ParkingSlot("A-02", "Ground floor", true));
        parkingService.updateAvailability(slot.getId(), false);

        assertThrows(IllegalStateException.class, () -> parkingService.deleteSlot(slot.getId()));
        assertTrue(repository.existsById(slot.getId()));
    }

    @Test
    void assignedSlotCanBeReleasedAndThenDeleted() {
        ParkingSlot slot = parkingService.addSlot(new ParkingSlot("A-03", "Ground floor", false));
        parkingService.updateAvailability(slot.getId(), false);
        parkingService.updateAvailability(slot.getId(), true);

        assertTrue(parkingService.getSlotById(slot.getId()).orElseThrow().isAvailable());
        assertDoesNotThrow(() -> parkingService.deleteSlot(slot.getId()));
        assertFalse(repository.existsById(slot.getId()));
    }

    @Test
    void twoClaimsCannotAssignTheSameSlot() {
        ParkingSlot slot = parkingService.addSlot(new ParkingSlot("A-04", "Ground floor", true));
        parkingService.updateAvailability(slot.getId(), false);

        assertThrows(IllegalStateException.class,
                () -> parkingService.updateAvailability(slot.getId(), false));
    }
}
