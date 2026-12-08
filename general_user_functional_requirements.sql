USE city_recreation;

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
WHERE u.email = 'user2@example.com';

-- create an account (general user)
INSERT INTO USER (role_id, email, password_hash, phone_num, email_verified, twofa_enabled)
VALUES (1, 'newuser@example.com', 'hashedpwd', '555-0199', TRUE, FALSE);

-- view profile and preferences
SELECT p.user_id,
       p.default_city_id,
       c.name AS default_city_name,
       p.default_sport,
       p.map_radius,
       p.notify_pref,
       p.calendar_view
FROM PREFERENCE p
LEFT JOIN CITY c ON c.city_id = p.default_city_id
WHERE p.user_id = 1;

-- edit preferences (update or insert if already exists)
INSERT INTO PREFERENCE (user_id, default_city_id, default_sport, map_radius, notify_pref, calendar_view)
VALUES (1, 1, 'Soccer', 10, 'EMAIL', 'MONTH')
ON DUPLICATE KEY UPDATE
    default_city_id = VALUES(default_city_id),
    default_sport = VALUES(default_sport),
    map_radius = VALUES(map_radius),
    notify_pref = VALUES(notify_pref),
    calendar_view = VALUES(calendar_view);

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
WHERE uf.user_id = 1
ORDER BY uf.created_at DESC;

-- favorite a space
INSERT IGNORE INTO USER_FAVORITE (user_id, space_id, created_at)
VALUES (1, 2, NOW());

-- unfavorite a space
DELETE FROM USER_FAVORITE
WHERE user_id = 1 AND space_id = 2;

-- view public event attendees / rsvp status
SELECT ep.user_id,
       u.email AS user_email,
       ep.status,
       ep.joined_time
FROM EVENT_PARTICIPANT ep
JOIN USER u ON u.user_id = ep.user_id
WHERE ep.event_id = 1
ORDER BY ep.joined_time;

-- join public event (rsvp going / maybe / declined)
INSERT INTO EVENT_PARTICIPANT (user_id, event_id, status, joined_time)
VALUES (1, 1, 'GOING', NOW())
ON DUPLICATE KEY UPDATE
    status = VALUES(status),
    joined_time = NOW();

-- view comments on an event
SELECT c.comment_id,
       c.event_id,
       c.user_id,
       u.email AS user_email,
       c.body,
       c.created_time
FROM COMMENT c
JOIN USER u ON u.user_id = c.user_id
WHERE c.event_id = 1
ORDER BY c.created_time;

-- post comment on an event
INSERT INTO COMMENT (event_id, user_id, body, created_time)
VALUES (1, 1, 'Looking forward to this game!', NOW());

-- remove attached images on owned comment first so the IMAGE foreign key does not block deletion
DELETE i FROM IMAGE i
JOIN COMMENT c ON c.comment_id = i.comment_id
WHERE c.comment_id = 1 AND c.user_id = 1;

DELETE FROM COMMENT
WHERE comment_id = 1 AND user_id = 1;
