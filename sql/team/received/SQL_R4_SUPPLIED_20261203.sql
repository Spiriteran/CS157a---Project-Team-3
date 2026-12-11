-- Supplied by the team in chat on 2026-12-03 13:40 PST, recorded verbatim (statements and comments unchanged).
-- Only this header was added. Do not edit below this line. Dispositions are in audit/SQL_INTAKE_R4.md.

-- ===== Batch 1: Booking Integrity =====

-- read booking eligibility
SELECT r.role_name,
       u.email_verified,
       u.twofa_enabled,
       u.billing_address,
       u.payment_method_stub
FROM USER u
JOIN ROLE r ON u.role_id = r.role_id
WHERE u.user_id = ?;

-- read and lock a slot for booking
SELECT ts.status,
       (ts.start_time > NOW()) AS is_future,
       s.is_active AS space_active,
       f.is_active AS facility_active
FROM TIME_SLOT ts
JOIN SPACE s ON ts.space_id = s.space_id
JOIN FACILITY f ON s.facility_id = f.facility_id
WHERE ts.slot_id = ?
FOR UPDATE OF ts;

-- check if the slot is already reserved
SELECT 1
FROM RESERVATION
WHERE slot_id = ?
  AND status = 'CONFIRMED'
LIMIT 1;

-- check if another user holds a live hold on the slot
SELECT 1
FROM SLOT_LOCK
WHERE slot_id = ?
  AND user_id <> ?
  AND expires_at > NOW()
LIMIT 1;

-- clear the caller's own or an expired hold
DELETE FROM SLOT_LOCK
WHERE slot_id = ?
  AND (user_id = ? OR expires_at <= NOW());

-- create a timed hold
INSERT INTO SLOT_LOCK (slot_id, user_id, expires_at)
VALUES (?, ?, DATE_ADD(NOW(), INTERVAL ? MINUTE));

-- check if the caller holds a live hold on the slot
SELECT 1
FROM SLOT_LOCK
WHERE slot_id = ?
  AND user_id = ?
  AND expires_at > NOW()
LIMIT 1;

-- remove the caller's hold on a slot
DELETE FROM SLOT_LOCK
WHERE slot_id = ?
  AND user_id = ?;

-- return a reserved slot to available
UPDATE TIME_SLOT
SET status = 'AVAILABLE'
WHERE slot_id = ?
  AND status = 'RESERVED';

-- read and lock a confirmed reservation for cancellation
SELECT slot_id, user_id
FROM RESERVATION
WHERE reservation_id = ?
  AND status = 'CONFIRMED'
FOR UPDATE;

-- resolve a hold id to its slot
SELECT slot_id
FROM SLOT_LOCK
WHERE lock_id = ?
  AND user_id = ?
  AND expires_at > NOW();

-- read and lock the caller's reservation before a move
SELECT r.slot_id,
       (ts.start_time > NOW()) AS is_future
FROM RESERVATION r
JOIN TIME_SLOT ts ON r.slot_id = ts.slot_id
WHERE r.reservation_id = ?
  AND r.user_id = ?
  AND r.status = 'CONFIRMED'
FOR UPDATE OF r;

-- point a reservation at its new slot
UPDATE RESERVATION
SET slot_id = ?
WHERE reservation_id = ?;

-- list a space's bookable slots
SELECT ts.slot_id, ts.start_time, ts.end_time, ts.status
FROM TIME_SLOT ts
JOIN SPACE s ON ts.space_id = s.space_id
JOIN FACILITY f ON s.facility_id = f.facility_id
WHERE ts.space_id = ?
  AND ts.status = 'AVAILABLE'
  AND ts.start_time > NOW()
  AND s.is_active = TRUE
  AND f.is_active = TRUE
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

-- save 2FA flag, billing address, and payment stub
UPDATE USER
SET twofa_enabled = ?,
    billing_address = ?,
    payment_method_stub = ?
WHERE user_id = ?;

-- write a system-log entry
INSERT INTO SYSTEM_LOG (user_id, action)
VALUES (?, ?);

-- ===== Batch 2: Events, Cleanup, Invitations & Demotion =====

-- set or replace a user's RSVP or invitation
INSERT INTO EVENT_PARTICIPANT (user_id, event_id, joined_time, status)
VALUES (?, ?, NOW(), ?) AS incoming
ON DUPLICATE KEY UPDATE
    status = incoming.status,
    joined_time = NOW();

-- add a comment
INSERT INTO COMMENT (event_id, user_id, body)
VALUES (?, ?, ?);

-- remove images of the caller's own comment
DELETE i
FROM IMAGE i
JOIN COMMENT c ON i.comment_id = c.comment_id
WHERE c.comment_id = ?
  AND c.user_id = ?;

-- remove the caller's own comment
DELETE FROM COMMENT
WHERE comment_id = ?
  AND user_id = ?;

-- list an event's participants
SELECT ep.user_id,
       u.email AS user_email,
       ep.status,
       ep.joined_time
FROM EVENT_PARTICIPANT ep
JOIN USER u ON ep.user_id = u.user_id
WHERE ep.event_id = ?
ORDER BY ep.joined_time ASC;

-- list an event's comments with authors
SELECT c.comment_id,
       c.event_id,
       c.user_id,
       u.email AS user_email,
       c.body,
       c.created_time
FROM COMMENT c
JOIN USER u ON c.user_id = u.user_id
WHERE c.event_id = ?
ORDER BY c.created_time ASC, c.comment_id ASC;

-- list images of an event
SELECT image_id, user_id, file_path, image_type, img_size
FROM IMAGE
WHERE event_id = ?
ORDER BY image_id ASC;

-- list images of a comment
SELECT image_id, user_id, file_path, image_type, img_size
FROM IMAGE
WHERE comment_id = ?
ORDER BY image_id ASC;

-- delete an event's own images
DELETE FROM IMAGE
WHERE event_id = ?;

-- change a user's role
UPDATE USER
SET role_id = ?
WHERE user_id = ?;

-- list and lock a user's outstanding reservations
SELECT r.reservation_id, r.slot_id
FROM RESERVATION r
JOIN TIME_SLOT ts ON r.slot_id = ts.slot_id
WHERE r.user_id = ?
  AND r.status = 'CONFIRMED'
  AND ts.end_time > NOW()
FOR UPDATE OF r;

-- release all holds of a user
DELETE FROM SLOT_LOCK
WHERE user_id = ?;

-- delete an event without cancelling the reservation
DELETE FROM EVENT
WHERE event_id = ?;

-- ===== Batch 3: Image Metadata =====

-- add an image row
INSERT INTO IMAGE (user_id, event_id, comment_id, file_path, image_type, img_size)
VALUES (?, ?, ?, ?, ?, ?);

-- count images of an event, serialized
SELECT (
    SELECT COUNT(*)
    FROM IMAGE i
    WHERE i.event_id = e.event_id
) AS image_count
FROM EVENT e
WHERE e.event_id = ?
FOR UPDATE;

-- count images of a comment, serialized
SELECT (
    SELECT COUNT(*)
    FROM IMAGE i
    WHERE i.comment_id = c.comment_id
) AS image_count
FROM COMMENT c
WHERE c.comment_id = ?
FOR UPDATE;

-- delete one image row
DELETE FROM IMAGE
WHERE image_id = ?;

-- read one image with its owning event
SELECT i.image_id,
       i.user_id,
       i.event_id,
       i.comment_id,
       i.file_path,
       i.image_type,
       i.img_size,
       COALESCE(i.event_id, c.event_id) AS owning_event_id
FROM IMAGE i
LEFT JOIN COMMENT c ON i.comment_id = c.comment_id
WHERE i.image_id = ?;

-- ===== Batch 4: User & Admin =====

-- read the signed-in user's profile
SELECT u.user_id,
       u.email,
       r.role_name,
       u.phone_num,
       u.email_verified,
       u.twofa_enabled,
       u.billing_address,
       u.payment_method_stub,
       p.default_city_id,
       c.name AS default_city_name,
       p.default_sport,
       p.map_radius,
       p.notify_pref,
       p.calendar_view
FROM USER u
JOIN ROLE r ON u.role_id = r.role_id
LEFT JOIN PREFERENCE p ON u.user_id = p.user_id
LEFT JOIN CITY c ON p.default_city_id = c.city_id
WHERE u.user_id = ?;

-- list the user's favorite spaces
SELECT s.space_id,
       s.name AS space_name,
       s.space_type,
       s.access_mode,
       s.price,
       f.name AS facility_name,
       c.name AS city_name,
       uf.created_at AS favorited_at
FROM USER_FAVORITE uf
JOIN SPACE s ON uf.space_id = s.space_id
JOIN FACILITY f ON s.facility_id = f.facility_id
JOIN CITY c ON f.city_id = c.city_id
WHERE uf.user_id = ?
ORDER BY uf.created_at DESC;

-- save the user's phone number
UPDATE USER
SET phone_num = ?
WHERE user_id = ?;

-- list users for the admin
SELECT u.user_id,
       u.email,
       r.role_name,
       u.email_verified,
       u.twofa_enabled,
       u.phone_num
FROM USER u
JOIN ROLE r ON u.role_id = r.role_id
ORDER BY u.user_id ASC;

-- add a facility
INSERT INTO FACILITY (city_id, name, address, latitude, longitude)
VALUES (?, ?, ?, ?, ?);

-- find an overlapping slot in a space
SELECT slot_id
FROM TIME_SLOT
WHERE space_id = ?
  AND start_time < ?
  AND end_time > ?;

-- add a slot
INSERT INTO TIME_SLOT (space_id, start_time, end_time, status)
VALUES (?, ?, ?, ?);

-- create a city
INSERT INTO CITY (name, state)
VALUES (?, ?);

-- rename a city
UPDATE CITY
SET name = ?,
    state = ?
WHERE city_id = ?;

-- set a city's active flag
UPDATE CITY
SET is_active = ?
WHERE city_id = ?;

-- list all cities for the admin
SELECT city_id, name, state, is_active
FROM CITY
ORDER BY name ASC;

-- update a facility
UPDATE FACILITY
SET city_id = ?,
    name = ?,
    address = ?,
    latitude = ?,
    longitude = ?
WHERE facility_id = ?;

-- set a facility's active flag
UPDATE FACILITY
SET is_active = ?
WHERE facility_id = ?;

-- set a space's active flag
UPDATE SPACE
SET is_active = ?
WHERE space_id = ?;

-- read the system log
SELECT sl.log_id,
       sl.user_id,
       u.email AS user_email,
       sl.action,
       sl.logged_at
FROM SYSTEM_LOG sl
LEFT JOIN USER u ON sl.user_id = u.user_id
WHERE (? IS NULL OR sl.action LIKE CONCAT(?, '%'))
  AND (? IS NULL OR sl.user_id = ?)
ORDER BY sl.logged_at DESC, sl.log_id DESC
LIMIT ?;
