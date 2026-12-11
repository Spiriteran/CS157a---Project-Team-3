-- "Reservation User" functional reqs
--
-- load schema.sql first, then run this script once:
--   mysql -u root city_recreation < reservation_user_functional_requirements.sql

USE city_recreation;

-- use the same isolation level as the application
SET SESSION TRANSACTION ISOLATION LEVEL READ COMMITTED;

-- save the phone number used for two-factor sign-in
UPDATE USER
SET phone_num = '408-555-0106'
WHERE user_id = 6;

-- upgrade a general user to a reservation user
UPDATE USER
SET role_id = 2
WHERE user_id = 6;

-- save two-factor, billing address and payment placeholder
UPDATE USER
SET twofa_enabled = TRUE,
    billing_address = '1 Washington Sq, San Jose, CA',
    payment_method_stub = 'VISA-4242'
WHERE user_id = 6;

-- list the times that can be booked for a space
SELECT ts.slot_id,
       ts.start_time,
       ts.end_time,
       ts.status,
       s.reservation_fee
FROM TIME_SLOT ts
JOIN SPACE s ON ts.space_id = s.space_id
JOIN FACILITY f ON s.facility_id = f.facility_id
JOIN CITY c ON f.city_id = c.city_id
WHERE ts.space_id = 1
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

-- start holding a slot
START TRANSACTION;

-- lock the user's row and read booking eligibility
SELECT r.role_name,
       u.email_verified,
       u.twofa_enabled,
       u.billing_address,
       u.payment_method_stub,
       u.is_active
FROM USER u
JOIN ROLE r ON u.role_id = r.role_id
WHERE u.user_id = 2
FOR UPDATE OF u;

-- lock the time slot and read its booking and fee details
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
WHERE ts.slot_id = 13
FOR UPDATE OF ts;

-- check that the slot has no confirmed reservation
SELECT 1
FROM RESERVATION
WHERE slot_id = 13
  AND status = 'CONFIRMED'
LIMIT 1;

-- check that nobody else holds the slot
SELECT 1
FROM SLOT_LOCK
WHERE slot_id = 13
  AND user_id <> 2
  AND expires_at > NOW()
LIMIT 1;

-- clear the user's old hold or an expired hold
DELETE FROM SLOT_LOCK
WHERE slot_id = 13
  AND (user_id = 2 OR expires_at <= NOW());

-- hold the slot for five minutes
INSERT INTO SLOT_LOCK (slot_id, user_id, expires_at)
VALUES (13, 2, DATE_ADD(NOW(), INTERVAL 5 MINUTE));

-- remember the new hold id for this script
SET @hold_id = LAST_INSERT_ID();

-- save the hold
COMMIT;

-- find the slot behind a hold
SELECT slot_id
FROM SLOT_LOCK
WHERE lock_id = @hold_id
  AND user_id = 2
  AND expires_at > NOW();

-- start confirming the reservation
START TRANSACTION;

-- lock the user's row and read booking eligibility
SELECT r.role_name,
       u.email_verified,
       u.twofa_enabled,
       u.billing_address,
       u.payment_method_stub,
       u.is_active
FROM USER u
JOIN ROLE r ON u.role_id = r.role_id
WHERE u.user_id = 2
FOR UPDATE OF u;

-- lock the time slot and read its booking and fee details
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
WHERE ts.slot_id = 13
FOR UPDATE OF ts;

-- check that the slot has no confirmed reservation
SELECT 1
FROM RESERVATION
WHERE slot_id = 13
  AND status = 'CONFIRMED'
LIMIT 1;

-- check that nobody else holds the slot
SELECT 1
FROM SLOT_LOCK
WHERE slot_id = 13
  AND user_id <> 2
  AND expires_at > NOW()
LIMIT 1;

-- check that this hold is still live
SELECT 1
FROM SLOT_LOCK
WHERE lock_id = @hold_id
  AND user_id = 2
  AND slot_id = 13
  AND expires_at > NOW()
LIMIT 1;

-- check that the user still holds the slot
SELECT 1
FROM SLOT_LOCK
WHERE slot_id = 13
  AND user_id = 2
  AND expires_at > NOW()
LIMIT 1;

-- create the confirmed reservation
INSERT INTO RESERVATION (user_id, slot_id, status)
VALUES (2, 13, 'CONFIRMED');

-- remember the new reservation id for this script
SET @reservation_id = LAST_INSERT_ID();

-- remove the hold that was used
DELETE FROM SLOT_LOCK
WHERE slot_id = 13
  AND user_id = 2;

-- record the action in the system log
INSERT INTO SYSTEM_LOG (user_id, action)
VALUES (2, 'BOOKING_CONFIRM');

-- save the reservation
COMMIT;

-- list the user's reservations
SELECT r.reservation_id, r.slot_id, r.status, ts.start_time, ts.end_time, sp.name AS space_name, f.name AS facility_name
FROM RESERVATION r
JOIN TIME_SLOT ts ON ts.slot_id = r.slot_id
JOIN SPACE sp ON sp.space_id = ts.space_id
JOIN FACILITY f ON f.facility_id = sp.facility_id
WHERE r.user_id = 2
ORDER BY ts.start_time DESC;

-- start moving the reservation to another time
START TRANSACTION;

-- lock the user's row and read booking eligibility
SELECT r.role_name,
       u.email_verified,
       u.twofa_enabled,
       u.billing_address,
       u.payment_method_stub,
       u.is_active
FROM USER u
JOIN ROLE r ON u.role_id = r.role_id
WHERE u.user_id = 2
FOR UPDATE OF u;

-- lock the user's reservation and check it has not started
SELECT r.slot_id,
       (ts.start_time > NOW()) AS is_future
FROM RESERVATION r
JOIN TIME_SLOT ts ON r.slot_id = ts.slot_id
WHERE r.reservation_id = @reservation_id
  AND r.user_id = 2
  AND r.status = 'CONFIRMED'
FOR UPDATE OF r;

-- lock the new time slot and read its details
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
WHERE ts.slot_id = 2
FOR UPDATE OF ts;

-- check that the new slot has no confirmed reservation
SELECT 1
FROM RESERVATION
WHERE slot_id = 2
  AND status = 'CONFIRMED'
LIMIT 1;

-- check that nobody else holds the new slot
SELECT 1
FROM SLOT_LOCK
WHERE slot_id = 2
  AND user_id <> 2
  AND expires_at > NOW()
LIMIT 1;

-- move the reservation to the new slot
UPDATE RESERVATION
SET slot_id = 2
WHERE reservation_id = @reservation_id;

-- make the old slot available again
UPDATE TIME_SLOT
SET status = 'AVAILABLE'
WHERE slot_id = 13
  AND status = 'RESERVED';

-- remove any hold on the old slot
DELETE FROM SLOT_LOCK
WHERE slot_id = 13
  AND user_id = 2;

-- remove any hold on the new slot
DELETE FROM SLOT_LOCK
WHERE slot_id = 2
  AND user_id = 2;

-- record the action in the system log
INSERT INTO SYSTEM_LOG (user_id, action)
VALUES (2, 'BOOKING_UPDATE');

-- save the move
COMMIT;

-- list the user's reservations with their events
SELECT r.reservation_id, ts.start_time, ts.end_time, sp.name AS space_name, f.name AS facility_name, e.event_id, e.title, e.description, e.visibility
FROM RESERVATION r
JOIN TIME_SLOT ts ON ts.slot_id = r.slot_id
JOIN SPACE sp ON sp.space_id = ts.space_id
JOIN FACILITY f ON f.facility_id = sp.facility_id
LEFT JOIN EVENT e ON e.reservation_id = r.reservation_id
WHERE r.user_id = 2 AND r.status = 'CONFIRMED'
ORDER BY ts.start_time DESC;

-- create an event on a confirmed reservation
INSERT INTO EVENT (reservation_id, title, description, visibility)
SELECT r.reservation_id, 'Evening pickup game', 'Bring a light and dark shirt', 'PRIVATE'
FROM RESERVATION r
WHERE r.reservation_id = @reservation_id AND r.user_id = 2 AND r.status = 'CONFIRMED';

-- remember the new event id for this script
SET @event_id = LAST_INSERT_ID();

-- edit the host's own event
UPDATE EVENT e
JOIN RESERVATION r ON r.reservation_id = e.reservation_id
SET e.title = 'Evening pickup game', e.description = 'All levels welcome', e.visibility = 'PUBLIC'
WHERE e.event_id = @event_id AND r.user_id = 2;

-- invite a user without replacing an existing reply
INSERT IGNORE INTO EVENT_PARTICIPANT (user_id, event_id, joined_time, status)
VALUES (1, @event_id, NOW(), 'INVITED');

-- list the event's participants
SELECT ep.user_id,
       u.email AS user_email,
       ep.status,
       ep.joined_time
FROM EVENT_PARTICIPANT ep
JOIN USER u ON ep.user_id = u.user_id
WHERE ep.event_id = @event_id
ORDER BY ep.joined_time ASC;

-- add a comment to the event
INSERT INTO COMMENT (event_id, user_id, body)
VALUES (@event_id, 2, 'See you there');

-- remember the new comment id for this script
SET @comment_id = LAST_INSERT_ID();

-- start attaching an image to the event
START TRANSACTION;

-- lock the event and count its images
SELECT (
    SELECT COUNT(*)
    FROM IMAGE i
    WHERE i.event_id = e.event_id
) AS image_count
FROM EVENT e
WHERE e.event_id = @event_id
FOR UPDATE;

-- add an image to the event
INSERT INTO IMAGE (user_id, event_id, comment_id, file_path, image_type, img_size)
VALUES (2, @event_id, NULL, 'event-example.png', 'image/png', 2048);

-- remember the new image id for this script
SET @image_id = LAST_INSERT_ID();

-- save the event image
COMMIT;

-- start attaching an image to the comment
START TRANSACTION;

-- lock the comment and count its images
SELECT (
    SELECT COUNT(*)
    FROM IMAGE i
    WHERE i.comment_id = c.comment_id
) AS image_count
FROM COMMENT c
WHERE c.comment_id = @comment_id
FOR UPDATE;

-- add an image to the comment
INSERT INTO IMAGE (user_id, event_id, comment_id, file_path, image_type, img_size)
VALUES (2, NULL, @comment_id, 'comment-example.png', 'image/png', 1024);

-- save the comment image
COMMIT;

-- list the event's images
SELECT image_id, user_id, file_path, image_type, img_size
FROM IMAGE
WHERE event_id = @event_id
ORDER BY image_id ASC;

-- list the comment's images
SELECT image_id, user_id, file_path, image_type, img_size
FROM IMAGE
WHERE comment_id = @comment_id
ORDER BY image_id ASC;

-- read one image and the event it belongs to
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
WHERE i.image_id = @image_id;

-- delete one image
DELETE FROM IMAGE
WHERE image_id = @image_id;

-- start cancelling the reservation and its event
START TRANSACTION;

-- lock the confirmed reservation
SELECT slot_id, user_id
FROM RESERVATION
WHERE reservation_id = @reservation_id
  AND status = 'CONFIRMED'
FOR UPDATE;

-- list the event's comments
SELECT c.comment_id,
       c.event_id,
       c.user_id,
       u.email AS user_email,
       c.body,
       c.created_time
FROM COMMENT c
JOIN USER u ON c.user_id = u.user_id
WHERE c.event_id = @event_id
ORDER BY c.created_time ASC, c.comment_id ASC;

-- list the images of a comment
SELECT image_id, user_id, file_path, image_type, img_size
FROM IMAGE
WHERE comment_id = @comment_id
ORDER BY image_id ASC;

-- delete the images of a comment
DELETE FROM IMAGE
WHERE comment_id = @comment_id;

-- delete the comment
DELETE FROM `COMMENT`
WHERE comment_id = @comment_id;

-- list the event's participants
SELECT ep.user_id,
       u.email AS user_email,
       ep.status,
       ep.joined_time
FROM EVENT_PARTICIPANT ep
JOIN USER u ON ep.user_id = u.user_id
WHERE ep.event_id = @event_id
ORDER BY ep.joined_time ASC;

-- remove a participant
DELETE FROM EVENT_PARTICIPANT
WHERE user_id = 1 AND event_id = @event_id;

-- list the event's own images
SELECT image_id, user_id, file_path, image_type, img_size
FROM IMAGE
WHERE event_id = @event_id
ORDER BY image_id ASC;

-- delete the event's own images
DELETE FROM IMAGE
WHERE event_id = @event_id;

-- delete the host's own event
DELETE e
FROM EVENT e
JOIN RESERVATION r ON r.reservation_id = e.reservation_id
WHERE e.event_id = @event_id AND r.user_id = 2;

-- mark the reservation cancelled
UPDATE RESERVATION
SET status = 'CANCELLED'
WHERE reservation_id = @reservation_id;

-- make the slot available again
UPDATE TIME_SLOT
SET status = 'AVAILABLE'
WHERE slot_id = 2
  AND status = 'RESERVED';

-- remove any hold on the slot
DELETE FROM SLOT_LOCK
WHERE slot_id = 2
  AND user_id = 2;

-- record the action in the system log
INSERT INTO SYSTEM_LOG (user_id, action)
VALUES (2, 'BOOKING_CANCEL');

-- save the cancellation
COMMIT;
