-- Supplied by the repository owner in chat on 2026-12-08, recorded verbatim (statements and comments unchanged).
-- Only these two header lines were added.

-- add the user activation flag
ALTER TABLE USER
ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE;

-- set one user's activation flag
UPDATE USER
SET is_active = ?
WHERE user_id = ?;

-- look up a user account by email for sign-in
SELECT u.user_id,
       u.role_id,
       r.role_name,
       u.email,
       u.password_hash,
       u.phone_num,
       u.email_verified,
       u.twofa_enabled,
       u.billing_address,
       u.payment_method_stub,
       u.is_active
FROM USER u
JOIN ROLE r ON u.role_id = r.role_id
WHERE u.email = ?;

-- reload a user account by user id
SELECT u.user_id,
       u.role_id,
       r.role_name,
       u.email,
       u.password_hash,
       u.phone_num,
       u.email_verified,
       u.twofa_enabled,
       u.billing_address,
       u.payment_method_stub,
       u.is_active
FROM USER u
JOIN ROLE r ON u.role_id = r.role_id
WHERE u.user_id = ?;

-- read and lock user eligibility with activation flag
SELECT r.role_name,
       u.email_verified,
       u.twofa_enabled,
       u.billing_address,
       u.payment_method_stub,
       u.is_active
FROM USER u
JOIN ROLE r ON u.role_id = r.role_id
WHERE u.user_id = ?
FOR UPDATE OF u;

-- list all users for the admin with activation flag
SELECT u.user_id,
       u.email,
       r.role_name,
       u.email_verified,
       u.twofa_enabled,
       u.phone_num,
       u.is_active
FROM USER u
JOIN ROLE r ON u.role_id = r.role_id
ORDER BY u.user_id ASC;

-- read the database's current time
SELECT NOW() AS db_now;

-- edit a comment's text as an admin
UPDATE `COMMENT`
SET body = ?
WHERE comment_id = ?;

-- change a user's email and reset email verification
UPDATE USER
SET email = ?,
    email_verified = FALSE
WHERE user_id = ?;

-- add paid access columns and constraints to spaces
ALTER TABLE SPACE
ADD COLUMN access_fee DECIMAL(10,2) NOT NULL DEFAULT 0.00,
ADD COLUMN is_reservable BOOLEAN NOT NULL DEFAULT FALSE,
ADD COLUMN reservation_fee DECIMAL(10,2) NOT NULL DEFAULT 0.00,
ADD COLUMN description VARCHAR(500) NULL,
ADD CONSTRAINT chk_space_access_fee CHECK (access_fee >= 0.00),
ADD CONSTRAINT chk_space_reservation_fee CHECK (reservation_fee >= 0.00),
ADD CONSTRAINT chk_space_reservable_fee CHECK (is_reservable = TRUE OR reservation_fee = 0.00);

-- backfill paid access seed values for existing spaces
UPDATE SPACE
SET access_fee = CASE
        WHEN space_id = 2 THEN 5.00
        WHEN space_id = 6 THEN 20.00
        WHEN space_id = 8 THEN 0.00
        WHEN access_mode = 'PAY_TO_PLAY' THEN price
        ELSE 0.00
    END,
    is_reservable = CASE
        WHEN space_id IN (2, 6, 8) THEN TRUE
        WHEN access_mode = 'RESERVATION_ONLY' THEN TRUE
        ELSE FALSE
    END,
    reservation_fee = CASE
        WHEN space_id = 2 THEN 15.00
        WHEN space_id IN (6, 8) THEN 0.00
        WHEN access_mode = 'RESERVATION_ONLY' THEN price
        ELSE 0.00
    END
WHERE space_id > 0;

-- read details for one active space
SELECT s.space_id,
       s.name AS space_name,
       s.space_type,
       s.access_fee,
       s.is_reservable,
       s.reservation_fee,
       s.description,
       f.name AS facility_name,
       f.address,
       c.name AS city_name,
       c.state
FROM SPACE s
JOIN FACILITY f ON s.facility_id = f.facility_id
JOIN CITY c ON f.city_id = c.city_id
WHERE s.space_id = ?
  AND s.is_active = TRUE
  AND f.is_active = TRUE
  AND c.is_active = TRUE;

-- list all active spaces for the catalog
SELECT s.space_id,
       s.name AS space_name,
       s.space_type,
       s.access_fee,
       s.is_reservable,
       s.reservation_fee,
       s.description,
       f.name AS facility_name,
       f.address,
       c.name AS city_name,
       c.state
FROM SPACE s
JOIN FACILITY f ON s.facility_id = f.facility_id
JOIN CITY c ON f.city_id = c.city_id
WHERE s.is_active = TRUE
  AND f.is_active = TRUE
  AND c.is_active = TRUE
ORDER BY s.name ASC;

-- list active spaces with coordinates for the map
SELECT s.space_id,
       s.name AS space_name,
       s.space_type,
       s.access_fee,
       s.is_reservable,
       s.reservation_fee,
       s.description,
       f.facility_id,
       f.name AS facility_name,
       f.address,
       c.name AS city_name,
       c.state,
       f.latitude,
       f.longitude
FROM SPACE s
JOIN FACILITY f ON s.facility_id = f.facility_id
JOIN CITY c ON f.city_id = c.city_id
WHERE s.is_active = TRUE
  AND f.is_active = TRUE
  AND c.is_active = TRUE
  AND f.latitude IS NOT NULL
  AND f.longitude IS NOT NULL

-- search active facilities by city name and space type
SELECT f.facility_id,
       f.name AS facility_name,
       f.address,
       c.name AS city_name,
       s.space_type
FROM FACILITY f
JOIN CITY c ON f.city_id = c.city_id
JOIN SPACE s ON s.facility_id = f.facility_id
WHERE c.name = ?
  AND s.space_type = ?
  AND s.is_active = TRUE
  AND f.is_active = TRUE
  AND c.is_active = TRUE
GROUP BY f.facility_id, f.name, f.address, c.name, s.space_type;

-- list bookable slots for a reservable space
SELECT ts.slot_id,
       ts.start_time,
       ts.end_time,
       ts.status,
       s.reservation_fee
FROM TIME_SLOT ts
JOIN SPACE s ON ts.space_id = s.space_id
JOIN FACILITY f ON s.facility_id = f.facility_id
JOIN CITY c ON f.city_id = c.city_id
WHERE ts.space_id = ?
  AND ts.status = 'AVAILABLE'
  AND ts.start_time > NOW()
  AND s.is_active = TRUE
  AND s.is_reservable = TRUE
  AND f.is_active = TRUE
  AND c.is_active = TRUE
  AND NOT EXISTS (
      SELECT 1
      FROM RESERVATION r
      WHERE r.slot_id = ts.slot_id
        AND r.status = 'CONFIRMED'
  )
  AND NOT EXISTS (
      SELECT 1
      FROM SLOT_LOCK sl
      WHERE sl.slot_id = ts.slot_id
        AND sl.expires_at > NOW()
  )
ORDER BY ts.start_time ASC;

-- read and lock a slot with booking and fee details
SELECT ts.status,
       (ts.start_time > NOW()) AS is_future,
       s.is_active AS space_active,
       f.is_active AS facility_active,
       c.is_active AS city_active,
       s.is_reservable,
       s.reservation_fee
FROM TIME_SLOT ts
JOIN SPACE s ON ts.space_id = s.space_id
JOIN FACILITY f ON s.facility_id = f.facility_id
JOIN CITY c ON f.city_id = c.city_id
WHERE ts.slot_id = ?
FOR UPDATE OF ts;

-- list a user's favorite spaces with availability status
SELECT s.space_id,
       s.name AS space_name,
       s.space_type,
       s.access_fee,
       s.is_reservable,
       s.reservation_fee,
       s.description,
       f.name AS facility_name,
       c.name AS city_name,
       uf.created_at AS favorited_at,
       (s.is_active AND f.is_active AND c.is_active) AS is_available
FROM USER_FAVORITE uf
JOIN SPACE s ON uf.space_id = s.space_id
JOIN FACILITY f ON s.facility_id = f.facility_id
JOIN CITY c ON f.city_id = c.city_id
WHERE uf.user_id = ?
ORDER BY uf.created_at DESC;

-- add a new space
INSERT INTO SPACE (facility_id, name, space_type, access_fee, is_reservable, reservation_fee, description)
VALUES (?, ?, ?, ?, ?, ?, ?);

-- update an existing space
UPDATE SPACE
SET name = ?,
    space_type = ?,
    access_fee = ?,
    is_reservable = ?,
    reservation_fee = ?,
    description = ?
WHERE space_id = ?;

-- list all spaces for the admin
SELECT s.space_id,
       s.name AS space_name,
       f.name AS facility_name,
       s.space_type,
       s.access_fee,
       s.is_reservable,
       s.reservation_fee,
       s.description,
       s.is_active
FROM SPACE s
JOIN FACILITY f ON s.facility_id = f.facility_id
ORDER BY f.name ASC, s.name ASC;

-- remove legacy access mode and price columns from spaces
ALTER TABLE SPACE
DROP CHECK chk_space_access_mode,
DROP COLUMN access_mode,
DROP COLUMN price;
