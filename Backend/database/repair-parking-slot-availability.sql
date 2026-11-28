-- ParkGrid one-time data repair
-- Run against the same PostgreSQL database used by parking-service and booking-service.
-- A slot is occupied only while a booking is BOOKED or ACTIVE.
-- Keep those slots unavailable; mark every other slot available.

BEGIN;

UPDATE parking_slot AS slot
SET available = NOT EXISTS (
    SELECT 1
    FROM booking AS b
    WHERE b.parking_slot_id = slot.id
      AND UPPER(b.status) IN ('BOOKED', 'ACTIVE')
);

COMMIT;
