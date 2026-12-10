# Current SQL for the paid-access statements (2026-12-09)

Exact text the application runs, copied from `src/main/java/com/cityrecreation/sql/`. All eight already include the revisions supplied on 12-08.

## R-02 (now rev 3 = ACC-05): `ReservationSql.READ_LOCK_ELIGIBILITY`

```sql
SELECT r.role_name,
       u.email_verified,
       u.twofa_enabled,
       u.billing_address,
       u.payment_method_stub,
       u.is_active
FROM USER u
JOIN ROLE r ON u.role_id = r.role_id
WHERE u.user_id = ?
FOR UPDATE OF u
```

## R-03 (PAY-02f): `ReservationSql.READ_LOCK_SLOT`

```sql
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
FOR UPDATE OF ts
```

## B-04 (PAY-02e): `ReservationSql.LIST_BOOKABLE_SLOTS`

```sql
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
ORDER BY ts.start_time ASC
```

## U-03 (PAY-02g): `FavoritesSql.LIST_FAVORITES`

```sql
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
ORDER BY uf.created_at DESC
```

## SQL_FR1 (PAY-02d): `SpaceSql.SEARCH_BY_CITY_AND_TYPE`

```sql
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
GROUP BY f.facility_id, f.name, f.address, c.name, s.space_type
```

## SQL_FR2 (PAY-02a): `SpaceSql.FIND_SPACE`

```sql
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
  AND c.is_active = TRUE
```

## SQL_FR5 (PAY-02b): `SpaceSql.LIST_ACTIVE_SPACES`

```sql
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
ORDER BY s.name ASC
```

## SQL_FR6_BASE (PAY-02c): `SpaceSql.MAP_SPACES_BASE`

```sql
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
```
