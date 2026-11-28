-- ParkGrid billing database correction.
-- Run once in pgAdmin against parkgrid_auth after taking a database backup.
--
-- Fee policy:
--   * Up to and including 60 minutes: ₹0.
--   * More than 60 minutes: ₹100/hour for the ENTIRE stay, prorated by minute.
--
-- 1) Replace any old database default (including 1000) with 0.
-- 2) Recalculate all PENDING bills from the booking's recorded timestamps.
-- 3) BOOKED/ACTIVE bookings remain at 0 until checkout records check_out_time.
-- 4) PAID/FAILED/REFUNDED bills are not changed; no bill rows are deleted.

BEGIN;

-- Remove the old fixed amount default at database level.
ALTER TABLE bill
    ALTER COLUMN amount SET DEFAULT 0.00;

WITH recalculated AS (
    SELECT
        b.id AS bill_id,
        CASE
            WHEN UPPER(COALESCE(bk.status, '')) = 'COMPLETED'
             AND bk.check_in_time IS NOT NULL
             AND bk.check_out_time IS NOT NULL
             AND bk.check_out_time > bk.check_in_time
             AND bk.check_out_time > bk.check_in_time + INTERVAL '1 hour'
            THEN ROUND(
                EXTRACT(EPOCH FROM (bk.check_out_time - bk.check_in_time))
                / 3600.0 * 100.0,
                2
            )
            ELSE 0.00
        END AS corrected_amount
    FROM bill b
    INNER JOIN booking bk ON bk.id = b.booking_id
    WHERE UPPER(COALESCE(b.payment_status, 'PENDING')) = 'PENDING'
)
UPDATE bill b
SET amount = r.corrected_amount
FROM recalculated r
WHERE b.id = r.bill_id
  AND b.amount IS DISTINCT FROM r.corrected_amount
RETURNING b.id AS bill_id, b.booking_id, b.username, b.amount, b.payment_status;

COMMIT;

-- Verify bill amounts and booking timestamps.
SELECT
    b.id AS bill_id,
    b.booking_id,
    b.username,
    b.amount,
    b.payment_status,
    bk.status AS booking_status,
    bk.check_in_time,
    bk.check_out_time
FROM bill b
JOIN booking bk ON bk.id = b.booking_id
ORDER BY b.id DESC;
