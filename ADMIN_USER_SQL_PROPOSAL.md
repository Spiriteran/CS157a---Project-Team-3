# Admin User SQL Proposal

These queries cover the **Admin** functional requirements against `city_recreation` (`schema.sql`), separated from `schema.sql`, `functional_requirements.sql`, `GENERAL_USER_SQL_PROPOSAL.md`, and `RESERVATION_USER_SQL_PROPOSAL.md`.

```sql
USE city_recreation;

-- 1. Create a facility
INSERT INTO FACILITY (city_id, name, address, latitude, longitude, is_active)
VALUES (?, ?, ?, ?, ?, TRUE);

-- 2. Update a facility
UPDATE FACILITY
SET name = ?,
    address = ?,
    latitude = ?,
    longitude = ?,
    is_active = ?
WHERE facility_id = ?;

-- 3. Create a space
INSERT INTO SPACE (facility_id, name, space_type, access_mode, price, is_active)
VALUES (?, ?, ?, ?, ?, TRUE);

-- 4. Update a space
UPDATE SPACE
SET name = ?,
    space_type = ?,
    access_mode = ?,
    price = ?,
    is_active = ?
WHERE space_id = ?;

-- 5. Overlap check before creating a time slot
SELECT slot_id
FROM TIME_SLOT
WHERE space_id = ?
  AND start_time < ?
  AND end_time > ?;

-- 6. Create a time slot
INSERT INTO TIME_SLOT (space_id, start_time, end_time, status)
VALUES (?, ?, ?, ?);

-- 7. Update time slot status
UPDATE TIME_SLOT
SET status = ?
WHERE slot_id = ?;

-- 8. View all users (admin management)
SELECT u.user_id,
       u.email,
       r.role_name,
       u.email_verified,
       u.twofa_enabled,
       u.phone_num
FROM USER u
JOIN ROLE r ON r.role_id = u.role_id
ORDER BY u.user_id;

-- 9. Update a user's role
UPDATE USER
SET role_id = ?
WHERE user_id = ?;

-- 10. Log an admin action
INSERT INTO SYSTEM_LOG (user_id, action, logged_at)
VALUES (?, ?, NOW());
```
