-- ParkGrid billing repair for legacy fixed/default amounts.
-- Run this once against parkgrid_auth in pgAdmin after backing up the database.
--
-- Policy:
--   * Up to and including 60 minutes: ₹0.
--   * More than 60 minutes: ₹100/hour for the entire stay, prorated by minute.
--
-- Only PENDING bills are changed. PAID/FAILED/REFUNDED bills are preserved.
-- Existing bill rows are retained; this does not delete payment history.
-- Bookings without a completed parking duration are reset to ₹0.

BEGIN;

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

-- Verify the updated amounts:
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
