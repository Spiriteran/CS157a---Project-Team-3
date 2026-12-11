-- "Admin" functional reqs
--
-- load schema.sql first, then run this script once:
--   mysql -u root city_recreation < admin_user_functional_requirements.sql

USE city_recreation;

-- use the same isolation level as the application
SET SESSION TRANSACTION ISOLATION LEVEL READ COMMITTED;

-- list every city
SELECT city_id, name, state, is_active
FROM CITY
ORDER BY name ASC;

-- create a city
INSERT INTO CITY (name, state)
VALUES ('Example City', 'CA');

-- remember the new city id for this script
SET @city_id = LAST_INSERT_ID();

-- rename a city
UPDATE CITY
SET name = 'Example Heights',
    state = 'CA'
WHERE city_id = @city_id;

-- deactivate a city
UPDATE CITY
SET is_active = FALSE
WHERE city_id = @city_id;

-- reactivate a city
UPDATE CITY
SET is_active = TRUE
WHERE city_id = @city_id;

-- list every facility
SELECT f.facility_id, f.name AS facility_name, c.name AS city_name, f.address, f.is_active
FROM FACILITY f
JOIN CITY c ON c.city_id = f.city_id
ORDER BY f.name;

-- add a facility
INSERT INTO FACILITY (city_id, name, address, latitude, longitude)
VALUES (@city_id, 'Example Center', '10 Example Way', 37.34, -121.89);

-- remember the new facility id for this script
SET @facility_id = LAST_INSERT_ID();

-- edit a facility
UPDATE FACILITY
SET city_id = @city_id,
    name = 'Example Sports Center',
    address = '12 Example Way',
    latitude = 37.3401,
    longitude = -121.8901
WHERE facility_id = @facility_id;

-- deactivate a facility
UPDATE FACILITY
SET is_active = FALSE
WHERE facility_id = @facility_id;

-- reactivate a facility
UPDATE FACILITY
SET is_active = TRUE
WHERE facility_id = @facility_id;

-- add a space with its access and reservation fees
INSERT INTO SPACE (facility_id, name, space_type, access_fee, is_reservable, reservation_fee, description)
VALUES (@facility_id, 'Court 1', 'Tennis Court', 5.0, TRUE, 10.0, 'Lit outdoor court');

-- remember the new space id for this script
SET @space_id = LAST_INSERT_ID();

-- edit a space
UPDATE SPACE
SET name = 'Court 1',
    space_type = 'Tennis Court',
    access_fee = 0.0,
    is_reservable = TRUE,
    reservation_fee = 8.0,
    description = 'Lit outdoor court'
WHERE space_id = @space_id;

-- deactivate a space
UPDATE SPACE
SET is_active = FALSE
WHERE space_id = @space_id;

-- reactivate a space
UPDATE SPACE
SET is_active = TRUE
WHERE space_id = @space_id;

-- list every space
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

-- record the action in the system log
INSERT INTO SYSTEM_LOG (user_id, action)
VALUES (4, 'CREATE_SPACE');

-- read the database's current time
SELECT NOW() AS db_now;

-- start adding a time slot
START TRANSACTION;

-- lock the space so two slots cannot be added at once
SELECT space_id
FROM SPACE
WHERE space_id = @space_id
FOR UPDATE;

-- look for an overlapping slot
SELECT slot_id
FROM TIME_SLOT
WHERE space_id = @space_id
  AND start_time < '2027-03-01 10:00:00'
  AND end_time > '2027-03-01 09:00:00';

-- add the time slot
INSERT INTO TIME_SLOT (space_id, start_time, end_time, status)
VALUES (@space_id, '2027-03-01 09:00:00', '2027-03-01 10:00:00', 'AVAILABLE');

-- remember the new slot id for this script
SET @slot_id = LAST_INSERT_ID();

-- save the time slot
COMMIT;

-- change a time slot's status
UPDATE TIME_SLOT
SET status = 'CLOSED'
WHERE slot_id = @slot_id;

-- list every time slot
SELECT ts.slot_id, sp.name AS space_name, ts.start_time, ts.end_time, ts.status
FROM TIME_SLOT ts
JOIN SPACE sp ON sp.space_id = ts.space_id
ORDER BY ts.start_time;

-- list every reservation
SELECT r.reservation_id, r.status, u.email, sp.name AS space_name, ts.start_time, ts.end_time
FROM RESERVATION r
JOIN `USER` u ON u.user_id = r.user_id
JOIN TIME_SLOT ts ON ts.slot_id = r.slot_id
JOIN SPACE sp ON sp.space_id = ts.space_id
ORDER BY ts.start_time DESC;

-- find the owner of the reservation
START TRANSACTION;

-- lock the confirmed reservation and read its owner
SELECT slot_id, user_id
FROM RESERVATION
WHERE reservation_id = 1
  AND status = 'CONFIRMED'
FOR UPDATE;

-- release the lock before locking in the usual order
COMMIT;

-- start moving another user's reservation
START TRANSACTION;

-- lock the owner's row
SELECT r.role_name,
       u.email_verified,
       u.twofa_enabled,
       u.billing_address,
       u.payment_method_stub,
       u.is_active
FROM USER u
JOIN ROLE r ON u.role_id = r.role_id
WHERE u.user_id = 3
FOR UPDATE OF u;

-- lock the administrator's row and check the role
SELECT r.role_name,
       u.email_verified,
       u.twofa_enabled,
       u.billing_address,
       u.payment_method_stub,
       u.is_active
FROM USER u
JOIN ROLE r ON u.role_id = r.role_id
WHERE u.user_id = 4
FOR UPDATE OF u;

-- lock the reservation and check it has not started
SELECT r.slot_id,
       (ts.start_time > NOW()) AS is_future
FROM RESERVATION r
JOIN TIME_SLOT ts ON r.slot_id = ts.slot_id
WHERE r.reservation_id = 1
  AND r.user_id = 3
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
WHERE ts.slot_id = 13
FOR UPDATE OF ts;

-- check that the new slot has no confirmed reservation
SELECT 1
FROM RESERVATION
WHERE slot_id = 13
  AND status = 'CONFIRMED'
LIMIT 1;

-- check that nobody else holds the new slot
SELECT 1
FROM SLOT_LOCK
WHERE slot_id = 13
  AND user_id <> 3
  AND expires_at > NOW()
LIMIT 1;

-- move the reservation to the new slot
UPDATE RESERVATION
SET slot_id = 13
WHERE reservation_id = 1;

-- make the old slot available again
UPDATE TIME_SLOT
SET status = 'AVAILABLE'
WHERE slot_id = 1
  AND status = 'RESERVED';

-- remove the owner's hold on the old slot
DELETE FROM SLOT_LOCK
WHERE slot_id = 1
  AND user_id = 3;

-- remove the owner's hold on the new slot
DELETE FROM SLOT_LOCK
WHERE slot_id = 13
  AND user_id = 3;

-- record the action in the system log
INSERT INTO SYSTEM_LOG (user_id, action)
VALUES (4, 'ADMIN_MOVE_RESERVATION');

-- save the move
COMMIT;

-- start cancelling another user's reservation
START TRANSACTION;

-- lock the confirmed reservation
SELECT slot_id, user_id
FROM RESERVATION
WHERE reservation_id = 3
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
WHERE c.event_id = 3
ORDER BY c.created_time ASC, c.comment_id ASC;

-- list the event's participants
SELECT ep.user_id,
       u.email AS user_email,
       ep.status,
       ep.joined_time
FROM EVENT_PARTICIPANT ep
JOIN USER u ON ep.user_id = u.user_id
WHERE ep.event_id = 3
ORDER BY ep.joined_time ASC;

-- delete the event's own images
DELETE FROM IMAGE
WHERE event_id = 3;

-- delete the owner's event
DELETE e
FROM EVENT e
JOIN RESERVATION r ON r.reservation_id = e.reservation_id
WHERE e.event_id = 3 AND r.user_id = 8;

-- mark the reservation cancelled
UPDATE RESERVATION
SET status = 'CANCELLED'
WHERE reservation_id = 3;

-- make the slot available again
UPDATE TIME_SLOT
SET status = 'AVAILABLE'
WHERE slot_id = 4
  AND status = 'RESERVED';

-- remove the owner's hold on the slot
DELETE FROM SLOT_LOCK
WHERE slot_id = 4
  AND user_id = 8;

-- record the action in the system log
INSERT INTO SYSTEM_LOG (user_id, action)
VALUES (4, 'ADMIN_CANCEL_RESERVATION');

-- save the cancellation
COMMIT;

-- list every user with role and activation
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

-- start changing an account
START TRANSACTION;

-- lock the user's row
SELECT r.role_name,
       u.email_verified,
       u.twofa_enabled,
       u.billing_address,
       u.payment_method_stub,
       u.is_active
FROM USER u
JOIN ROLE r ON u.role_id = r.role_id
WHERE u.user_id = 7
FOR UPDATE OF u;

-- change a user's role
UPDATE USER
SET role_id = 1
WHERE user_id = 7;

-- deactivate an account
UPDATE USER
SET is_active = FALSE
WHERE user_id = 7;

-- reactivate an account
UPDATE USER
SET is_active = TRUE
WHERE user_id = 7;

-- change a user's email and require verification again
UPDATE USER
SET email = 'user6.new@example.com',
    email_verified = FALSE
WHERE user_id = 7;

-- change a user's phone number
UPDATE USER
SET phone_num = '408-555-0107'
WHERE user_id = 7;

-- record the action in the system log
INSERT INTO SYSTEM_LOG (user_id, action)
VALUES (4, 'UPDATE_USER_ROLE');

-- save the account changes
COMMIT;

-- list every comment
SELECT c.comment_id, c.body, u.email, e.title
FROM `COMMENT` c
JOIN `USER` u ON u.user_id = c.user_id
JOIN EVENT e ON e.event_id = c.event_id
ORDER BY c.created_time DESC;

-- edit a comment's text
UPDATE `COMMENT`
SET body = 'Edited by an administrator'
WHERE comment_id = 1;

-- delete the images of a comment
DELETE FROM IMAGE
WHERE comment_id = 1;

-- delete a comment
DELETE FROM `COMMENT`
WHERE comment_id = 1;

-- list every event
SELECT e.event_id, e.title, e.description, e.visibility
FROM EVENT e
ORDER BY e.title;

-- edit any event
UPDATE EVENT
SET title = 'Pickleball Tournament', description = 'Round robin, all levels', visibility = 'PUBLIC'
WHERE event_id = 5;

-- start deleting an event while keeping its reservation
START TRANSACTION;

-- list the event's comments
SELECT c.comment_id,
       c.event_id,
       c.user_id,
       u.email AS user_email,
       c.body,
       c.created_time
FROM COMMENT c
JOIN USER u ON c.user_id = u.user_id
WHERE c.event_id = 6
ORDER BY c.created_time ASC, c.comment_id ASC;

-- delete the images of the first comment
DELETE FROM IMAGE
WHERE comment_id = 7;

-- delete the first comment
DELETE FROM `COMMENT`
WHERE comment_id = 7;

-- delete the images of the second comment
DELETE FROM IMAGE
WHERE comment_id = 8;

-- delete the second comment
DELETE FROM `COMMENT`
WHERE comment_id = 8;

-- list the event's participants
SELECT ep.user_id,
       u.email AS user_email,
       ep.status,
       ep.joined_time
FROM EVENT_PARTICIPANT ep
JOIN USER u ON ep.user_id = u.user_id
WHERE ep.event_id = 6
ORDER BY ep.joined_time ASC;

-- remove the first participant
DELETE FROM EVENT_PARTICIPANT
WHERE user_id = 9 AND event_id = 6;

-- remove the second participant
DELETE FROM EVENT_PARTICIPANT
WHERE user_id = 10 AND event_id = 6;

-- delete the event's own images
DELETE FROM IMAGE
WHERE event_id = 6;

-- delete the event
DELETE FROM EVENT
WHERE event_id = 6;

-- save the event removal
COMMIT;

-- read the newest system log entries
SELECT sl.log_id,
       sl.user_id,
       u.email AS user_email,
       sl.action,
       sl.logged_at
FROM SYSTEM_LOG sl
LEFT JOIN USER u ON sl.user_id = u.user_id
WHERE (NULL IS NULL OR sl.action LIKE CONCAT(NULL, '%'))
  AND (NULL IS NULL OR sl.user_id = NULL)
ORDER BY sl.logged_at DESC, sl.log_id DESC
LIMIT 20;
