-- ParkGrid: protect booking history when an administrator removes a parking slot.
-- Run this once against the same PostgreSQL database used by Parking-Service
-- and Booking-Service. Take a database backup before applying schema changes.

BEGIN;

DO $$
BEGIN
    -- Do not install the FK if historical rows already point to missing slots.
    IF EXISTS (
        SELECT 1
        FROM booking b
        LEFT JOIN parking_slot p ON p.id = b.parking_slot_id
        WHERE b.parking_slot_id IS NOT NULL
          AND p.id IS NULL
    ) THEN
        RAISE EXCEPTION
            'Cannot add parking-slot foreign key: booking rows contain unknown parking_slot_id values. Repair these rows first.';
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'fk_booking_parking_slot'
          AND conrelid = 'booking'::regclass
    ) THEN
        ALTER TABLE booking
            ADD CONSTRAINT fk_booking_parking_slot
            FOREIGN KEY (parking_slot_id)
            REFERENCES parking_slot (id)
            ON DELETE RESTRICT;
    END IF;
END $$;

COMMIT;

-- After this constraint is installed:
-- * deleting an unreferenced, available slot removes it from parking_slot;
-- * a slot with any booking history is retained and DELETE returns HTTP 409;
-- * active/unavailable slots are already blocked by ParkingService.
