-- ParkGrid billing repair: recalculate PENDING bills for bookings that are
-- already COMPLETED or CANCELLED, using the current fee policy.
--
-- Fee policy:
--   * Up to and including 60 minutes: FREE.
--   * Above 60 minutes: ₹100/hour for the ENTIRE stay, prorated by minutes.
--
-- This script does NOT delete bills and does NOT change payment statuses.
-- It intentionally skips PAID/FAILED/REFUNDED bills and active bookings.
-- Review the returned rows before closing pgAdmin's query tab.

BEGIN;

WITH recalculated AS (
    SELECT
        b.id AS bill_id,
        CASE
            WHEN UPPER(COALESCE(bk.status, '')) = 'CANCELLED' THEN 0.00
            WHEN bk.check_in_time IS NULL
              OR bk.check_out_time IS NULL
              OR bk.check_out_time <= bk.check_in_time THEN 0.00
            WHEN bk.check_out_time <= bk.check_in_time + INTERVAL '1 hour' THEN 0.00
            ELSE ROUND(
                (EXTRACT(EPOCH FROM (bk.check_out_time - bk.check_in_time)) / 3600.0) * 100.0,
                2
            )
        END AS corrected_amount
    FROM bill b
    INNER JOIN booking bk ON bk.id = b.booking_id
    WHERE UPPER(COALESCE(b.payment_status, 'PENDING')) = 'PENDING'
      AND UPPER(COALESCE(bk.status, '')) IN ('COMPLETED', 'CANCELLED')
)
UPDATE bill b
SET amount = r.corrected_amount
FROM recalculated r
WHERE b.id = r.bill_id
RETURNING b.id AS bill_id, b.booking_id, b.username, b.amount, b.payment_status;

COMMIT;
