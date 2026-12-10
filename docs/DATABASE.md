# Database

MySQL 8. `schema.sql` creates the tables and loads sample data; `workbench_setup.sql` is the same script for Workbench. It creates 15 tables, 13 of them with 10 or more sample rows. The last part of the script alters `USER` and `SPACE` for account activation and paid access, so run all of it.

## Important constraints

- One reservation per slot can be `CONFIRMED`: a generated column `active_slot_id` has a unique key. Cancelled rows are unlimited.
- One hold per slot (`SLOT_LOCK.slot_id` unique). A hold expires after 5 minutes.
- One event per reservation (`EVENT.reservation_id` unique).
- A space cannot have two slots with the same start and end, and a slot must end after it starts.
- An image belongs to an event or a comment, never both or neither.
- Fees are not negative, and a non-reservable space has no reservation fee.

`constraint_tests.sql` demonstrates these; the statements that must fail are commented out.

## Transactions

- Booking, moving and cancelling run at READ COMMITTED and lock rows in the order user, reservation, time slot (`SELECT ... FOR UPDATE`), then re-check state before writing.
- Role and account changes lock the acting administrator and the target in ascending user id order.
- Changing a role never cancels reservations or releases holds.
- Image uploads lock the owning row before counting, so concurrent uploads respect the limit.

## Entity relationship diagram

Generated from the foreign keys of a fresh load of `schema.sql`.

```mermaid
erDiagram
    EVENT ||--o{ COMMENT : "event_id"
    USER ||--o{ COMMENT : "user_id"
    RESERVATION ||--o| EVENT : "reservation_id"
    EVENT ||--o{ EVENT_PARTICIPANT : "event_id"
    USER ||--o{ EVENT_PARTICIPANT : "user_id"
    CITY ||--o{ FACILITY : "city_id"
    COMMENT |o--o{ IMAGE : "comment_id"
    EVENT |o--o{ IMAGE : "event_id"
    USER ||--o{ IMAGE : "user_id"
    CITY |o--o{ PREFERENCE : "default_city_id"
    USER ||--o| PREFERENCE : "user_id"
    TIME_SLOT ||--o{ RESERVATION : "slot_id"
    USER ||--o{ RESERVATION : "user_id"
    TIME_SLOT ||--o| SLOT_LOCK : "slot_id"
    USER ||--o{ SLOT_LOCK : "user_id"
    FACILITY ||--o{ SPACE : "facility_id"
    USER |o--o{ SYSTEM_LOG : "user_id"
    SPACE ||--o{ TIME_SLOT : "space_id"
    ROLE ||--o{ USER : "role_id"
    SPACE ||--o{ USER_FAVORITE : "space_id"
    USER ||--o{ USER_FAVORITE : "user_id"
    CITY {
        int city_id PK
        varchar name
        char state
        tinyint is_active
    }
    COMMENT {
        int comment_id PK
        int event_id FK
        int user_id FK
        text body
        datetime created_time
    }
    EVENT {
        int event_id PK
        int reservation_id FK, UK
        varchar title
        text description
        varchar visibility
    }
    EVENT_PARTICIPANT {
        int user_id PK, FK
        int event_id PK, FK
        datetime joined_time
        varchar status
    }
    FACILITY {
        int facility_id PK
        int city_id FK
        varchar name
        varchar address
        decimal latitude
        decimal longitude
        tinyint is_active
    }
    IMAGE {
        int image_id PK
        int user_id FK
        int event_id FK
        int comment_id FK
        varchar file_path
        varchar image_type
        int img_size
    }
    PREFERENCE {
        int user_id PK, FK
        int default_city_id FK
        varchar default_sport
        int map_radius
        varchar notify_pref
        varchar calendar_view
    }
    RESERVATION {
        int reservation_id PK
        int user_id FK
        int slot_id FK
        varchar status
        int active_slot_id UK
        datetime created_at
    }
    ROLE {
        int role_id PK
        varchar role_name UK
    }
    SLOT_LOCK {
        int lock_id PK
        int user_id FK
        int slot_id FK, UK
        datetime created_at
        datetime expires_at
    }
    SPACE {
        int space_id PK
        int facility_id FK
        varchar name
        varchar space_type
        tinyint is_active
        decimal access_fee
        tinyint is_reservable
        decimal reservation_fee
        varchar description
    }
    SYSTEM_LOG {
        int log_id PK
        int user_id FK
        varchar action
        datetime logged_at
    }
    TIME_SLOT {
        int slot_id PK
        int space_id FK
        datetime start_time
        datetime end_time
        varchar status
    }
    USER {
        int user_id PK
        int role_id FK
        varchar email UK
        varchar password_hash
        varchar phone_num
        tinyint email_verified
        tinyint twofa_enabled
        varchar billing_address
        varchar payment_method_stub
        tinyint is_active
    }
    USER_FAVORITE {
        int user_id PK, FK
        int space_id PK, FK
        datetime created_at
    }
```

## Relational schemas

Generated from a fresh load of `schema.sql` (15 tables). Underlined keys are written as PK, FK and UQ.

### Summary

- **CITY**(city_id [PK], name, state, is_active)
- **COMMENT**(comment_id [PK], event_id [FK→EVENT], user_id [FK→USER], body, created_time)
- **EVENT**(event_id [PK], reservation_id [FK→RESERVATION], title, description, visibility)
- **EVENT_PARTICIPANT**(user_id [PK] [FK→USER], event_id [PK] [FK→EVENT], joined_time, status)
- **FACILITY**(facility_id [PK], city_id [FK→CITY], name, address, latitude, longitude, is_active)
- **IMAGE**(image_id [PK], user_id [FK→USER], event_id [FK→EVENT], comment_id [FK→COMMENT], file_path, image_type, img_size)
- **PREFERENCE**(user_id [PK] [FK→USER], default_city_id [FK→CITY], default_sport, map_radius, notify_pref, calendar_view)
- **RESERVATION**(reservation_id [PK], user_id [FK→USER], slot_id [FK→TIME_SLOT], status, active_slot_id, created_at)
- **ROLE**(role_id [PK], role_name)
- **SLOT_LOCK**(lock_id [PK], user_id [FK→USER], slot_id [FK→TIME_SLOT], created_at, expires_at)
- **SPACE**(space_id [PK], facility_id [FK→FACILITY], name, space_type, is_active, access_fee, is_reservable, reservation_fee, description)
- **SYSTEM_LOG**(log_id [PK], user_id [FK→USER], action, logged_at)
- **TIME_SLOT**(slot_id [PK], space_id [FK→SPACE], start_time, end_time, status)
- **USER**(user_id [PK], role_id [FK→ROLE], email, password_hash, phone_num, email_verified, twofa_enabled, billing_address, payment_method_stub, is_active)
- **USER_FAVORITE**(user_id [PK] [FK→USER], space_id [PK] [FK→SPACE], created_at)

### CITY (10 seeded rows)

| Column | Type | Null | Key | Default |
|---|---|---|---|---|
| city_id | int | no | PK |  |
| name | varchar(100) | no |  |  |
| state | char(2) | no |  |  |
| is_active | tinyint(1) | no |  | 1 |

### COMMENT (10 seeded rows)

| Column | Type | Null | Key | Default |
|---|---|---|---|---|
| comment_id | int | no | PK |  |
| event_id | int | no | FK → EVENT.event_id |  |
| user_id | int | no | FK → USER.user_id |  |
| body | text | no |  |  |
| created_time | datetime | no |  | CURRENT_TIMESTAMP |

### EVENT (10 seeded rows)

| Column | Type | Null | Key | Default |
|---|---|---|---|---|
| event_id | int | no | PK |  |
| reservation_id | int | no | FK → RESERVATION.reservation_id |  |
| title | varchar(150) | no |  |  |
| description | text | yes |  |  |
| visibility | varchar(20) | no |  | PUBLIC |

Unique: (reservation_id)

Check `chk_event_visibility`: `(`visibility` in ('PUBLIC','PRIVATE'))`

### EVENT_PARTICIPANT (10 seeded rows)

| Column | Type | Null | Key | Default |
|---|---|---|---|---|
| user_id | int | no | PK, FK → USER.user_id |  |
| event_id | int | no | PK, FK → EVENT.event_id |  |
| joined_time | datetime | yes |  |  |
| status | varchar(30) | no |  | GOING |

Check `chk_participant_status`: `(`status` in ('GOING','MAYBE','DECLINED','INVITED'))`

### FACILITY (10 seeded rows)

| Column | Type | Null | Key | Default |
|---|---|---|---|---|
| facility_id | int | no | PK |  |
| city_id | int | no | FK → CITY.city_id |  |
| name | varchar(150) | no |  |  |
| address | varchar(255) | yes |  |  |
| latitude | decimal(9,6) | yes |  |  |
| longitude | decimal(9,6) | yes |  |  |
| is_active | tinyint(1) | no |  | 1 |

### IMAGE (10 seeded rows)

| Column | Type | Null | Key | Default |
|---|---|---|---|---|
| image_id | int | no | PK |  |
| user_id | int | no | FK → USER.user_id |  |
| event_id | int | yes | FK → EVENT.event_id |  |
| comment_id | int | yes | FK → COMMENT.comment_id |  |
| file_path | varchar(500) | no |  |  |
| image_type | varchar(50) | yes |  |  |
| img_size | int | yes |  |  |

Check `chk_image_association`: `(((`event_id` is not null) and (`comment_id` is null)) or ((`event_id` is null) and (`comment_id` is not null)))`

### PREFERENCE (10 seeded rows)

| Column | Type | Null | Key | Default |
|---|---|---|---|---|
| user_id | int | no | PK, FK → USER.user_id |  |
| default_city_id | int | yes | FK → CITY.city_id |  |
| default_sport | varchar(100) | yes |  |  |
| map_radius | int | no |  | 10 |
| notify_pref | varchar(30) | no |  | EMAIL |
| calendar_view | varchar(20) | no |  | MONTH |

### RESERVATION (10 seeded rows)

| Column | Type | Null | Key | Default |
|---|---|---|---|---|
| reservation_id | int | no | PK |  |
| user_id | int | no | FK → USER.user_id |  |
| slot_id | int | no | FK → TIME_SLOT.slot_id |  |
| status | varchar(30) | no |  | CONFIRMED |
| active_slot_id | int | yes |  | generated column |
| created_at | datetime | no |  | CURRENT_TIMESTAMP |

Unique: (active_slot_id)

Check `chk_reservation_status`: `(`status` in ('CONFIRMED','CANCELLED'))`

### ROLE (3 seeded rows)

| Column | Type | Null | Key | Default |
|---|---|---|---|---|
| role_id | int | no | PK |  |
| role_name | varchar(50) | no |  |  |

Unique: (role_name)

Check `chk_role_name`: `(`role_name` in ('GENERAL_USER','RESERVATION_USER','ADMIN'))`

### SLOT_LOCK (4 seeded rows)

| Column | Type | Null | Key | Default |
|---|---|---|---|---|
| lock_id | int | no | PK |  |
| user_id | int | no | FK → USER.user_id |  |
| slot_id | int | no | FK → TIME_SLOT.slot_id |  |
| created_at | datetime | no |  | CURRENT_TIMESTAMP |
| expires_at | datetime | no |  |  |

Unique: (slot_id)

### SPACE (12 seeded rows)

| Column | Type | Null | Key | Default |
|---|---|---|---|---|
| space_id | int | no | PK |  |
| facility_id | int | no | FK → FACILITY.facility_id |  |
| name | varchar(150) | no |  |  |
| space_type | varchar(100) | yes |  |  |
| is_active | tinyint(1) | no |  | 1 |
| access_fee | decimal(10,2) | no |  | 0.00 |
| is_reservable | tinyint(1) | no |  | 0 |
| reservation_fee | decimal(10,2) | no |  | 0.00 |
| description | varchar(500) | yes |  |  |

Check `chk_space_access_fee`: `(`access_fee` >= 0.00)`

Check `chk_space_reservable_fee`: `((`is_reservable` = true) or (`reservation_fee` = 0.00))`

Check `chk_space_reservation_fee`: `(`reservation_fee` >= 0.00)`

### SYSTEM_LOG (10 seeded rows)

| Column | Type | Null | Key | Default |
|---|---|---|---|---|
| log_id | int | no | PK |  |
| user_id | int | yes | FK → USER.user_id |  |
| action | varchar(255) | no |  |  |
| logged_at | datetime | no |  | CURRENT_TIMESTAMP |

### TIME_SLOT (17 seeded rows)

| Column | Type | Null | Key | Default |
|---|---|---|---|---|
| slot_id | int | no | PK |  |
| space_id | int | no | FK → SPACE.space_id |  |
| start_time | datetime | no |  |  |
| end_time | datetime | no |  |  |
| status | varchar(30) | no |  | AVAILABLE |

Unique: (space_id, start_time, end_time)

Check `chk_timeslot_status`: `(`status` in ('AVAILABLE','RESERVED','OPEN_PLAY','CLOSED'))`

Check `chk_timeslot_time`: `(`end_time` > `start_time`)`

### USER (10 seeded rows)

| Column | Type | Null | Key | Default |
|---|---|---|---|---|
| user_id | int | no | PK |  |
| role_id | int | no | FK → ROLE.role_id |  |
| email | varchar(255) | no |  |  |
| password_hash | varchar(255) | no |  |  |
| phone_num | varchar(30) | yes |  |  |
| email_verified | tinyint(1) | no |  | 0 |
| twofa_enabled | tinyint(1) | no |  | 0 |
| billing_address | varchar(255) | yes |  |  |
| payment_method_stub | varchar(100) | yes |  |  |
| is_active | tinyint(1) | no |  | 1 |

Unique: (email)

### USER_FAVORITE (11 seeded rows)

| Column | Type | Null | Key | Default |
|---|---|---|---|---|
| user_id | int | no | PK, FK → USER.user_id |  |
| space_id | int | no | PK, FK → SPACE.space_id |  |
| created_at | datetime | no |  | CURRENT_TIMESTAMP |
