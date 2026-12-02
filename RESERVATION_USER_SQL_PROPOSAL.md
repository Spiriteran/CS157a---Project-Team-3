# Reservation User SQL Proposal

These queries cover the **Reservation User** functional requirements against `city_recreation` (`schema.sql`), separated from `schema.sql`, `functional_requirements.sql`, and `GENERAL_USER_SQL_PROPOSAL.md`.

```sql
USE city_recreation;

-- 1. Check reservation eligibility (must be RESERVATION_USER, email_verified, twofa_enabled, billing_address, payment_method_stub)
SELECT u.user_id,
       r.role_name,
       u.email_verified,
       u.twofa_enabled,
       u.billing_address,
       u.payment_method_stub
FROM USER u
JOIN ROLE r ON r.role_id = u.role_id
WHERE u.user_id = ?;

-- 2. Update 2FA and billing/payment info for reservation eligibility
UPDATE USER
SET twofa_enabled = ?,
    billing_address = ?,
    payment_method_stub = ?
WHERE user_id = ?;

-- 3. Clean up expired slot locks before acquiring a lock
DELETE FROM SLOT_LOCK
WHERE slot_id = ?
  AND expires_at <= NOW();

-- 4. Acquire a temporary slot lock (transactional)
INSERT INTO SLOT_LOCK (slot_id, user_id, created_at, expires_at)
VALUES (?, ?, NOW(), DATE_ADD(NOW(), INTERVAL 10 MINUTE));

-- 5. Check slot availability before confirming reservation
SELECT ts.slot_id,
       ts.status,
       r.reservation_id
FROM TIME_SLOT ts
LEFT JOIN RESERVATION r
       ON r.slot_id = ts.slot_id
      AND r.status = 'CONFIRMED'
WHERE ts.slot_id = ?;

-- 6. Create a confirmed reservation
INSERT INTO RESERVATION (user_id, slot_id, status, created_at)
VALUES (?, ?, 'CONFIRMED', NOW());

-- 7. Release slot lock after reservation is created
DELETE FROM SLOT_LOCK
WHERE slot_id = ? AND user_id = ?;

-- 8. View my reservations
SELECT r.reservation_id,
       r.status AS reservation_status,
       r.created_at,
       ts.slot_id,
       ts.start_time,
       ts.end_time,
       s.space_id,
       s.name AS space_name,
       s.access_mode,
       s.price,
       f.name AS facility_name,
       c.name AS city_name
FROM RESERVATION r
JOIN TIME_SLOT ts ON ts.slot_id = r.slot_id
JOIN SPACE s ON s.space_id = ts.space_id
JOIN FACILITY f ON f.facility_id = s.facility_id
JOIN CITY c ON c.city_id = f.city_id
WHERE r.user_id = ?
ORDER BY ts.start_time DESC;

-- 9. Cancel a reservation
UPDATE RESERVATION
SET status = 'CANCELLED'
WHERE reservation_id = ?
  AND user_id = ?
  AND status = 'CONFIRMED';

-- 10. Create an event for a confirmed reservation
INSERT INTO EVENT (reservation_id, title, description, visibility)
VALUES (?, ?, ?, ?);
```
