-- "Guest View" functional reqs
-- no account required
--
-- run against the schema in schema.sql:
--   mysql -u root city_recreation < functional_requirements.sql

USE city_recreation;

-- search active facilities by city name and space type
SELECT f.facility_id,
       f.name AS facility_name,
       f.address,
       c.name AS city_name,
       s.space_type
FROM FACILITY f
JOIN CITY c ON f.city_id = c.city_id
JOIN SPACE s ON s.facility_id = f.facility_id
WHERE c.name = 'San Jose'
  AND s.space_type = 'Basketball Court'
  AND s.is_active = TRUE
  AND f.is_active = TRUE
  AND c.is_active = TRUE
GROUP BY f.facility_id, f.name, f.address, c.name, s.space_type;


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
WHERE s.space_id = 3
  AND s.is_active = TRUE
  AND f.is_active = TRUE
  AND c.is_active = TRUE;

-- view space details (... open, occupied, closed, and reservable and for what times).
--   a slot is OCCUPIED if a CONFIRMED reservation exists for it
--   otw falls back to its scheduled status.
-- check upcoming time slot availability for space 1 within a two-day future window
SELECT ts.slot_id,
       ts.start_time,
       ts.end_time,
       CASE
           WHEN EXISTS (
               SELECT 1
               FROM RESERVATION r
               WHERE r.slot_id = ts.slot_id
                 AND r.status = 'CONFIRMED'
           ) OR EXISTS (
               SELECT 1
               FROM SLOT_LOCK sl
               WHERE sl.slot_id = ts.slot_id
                 AND sl.expires_at > NOW()
           ) THEN 'OCCUPIED'
           ELSE ts.status
       END AS availability
FROM TIME_SLOT ts
WHERE ts.space_id = 1
  AND ts.start_time >= DATE_ADD(CURDATE(), INTERVAL 7 DAY)
  AND ts.start_time < DATE_ADD(CURDATE(), INTERVAL 9 DAY)
ORDER BY ts.start_time ASC;


-- view public events
-- should never be able to view private events
SELECT  e.event_id,
        e.title,
        e.description,
        f.name        AS facility_name,
        sp.name       AS space_name,
        ts.start_time,
        ts.end_time
FROM        EVENT       e
JOIN        RESERVATION r  ON r.reservation_id = e.reservation_id
JOIN        TIME_SLOT   ts ON ts.slot_id       = r.slot_id
JOIN        SPACE       sp ON sp.space_id      = ts.space_id
JOIN        FACILITY    f  ON f.facility_id    = sp.facility_id
WHERE   e.visibility = 'PUBLIC'
  AND   r.status     = 'CONFIRMED'
ORDER BY ts.start_time;

-- list all active spaces with derived access labels
SELECT s.space_id,
       s.name AS space_name,
       s.space_type,
       s.access_fee,
       s.is_reservable,
       s.reservation_fee,
       CASE
           WHEN s.access_fee > 0 OR s.reservation_fee > 0 THEN 'Pay to play'
           WHEN s.is_reservable = TRUE THEN 'Free to reserve'
           ELSE 'Open play'
       END AS access_category,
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

-- list active spaces with coordinates in a city for the map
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
  AND c.name = 'San Jose'
ORDER BY s.name ASC;
