# Entity relationship diagram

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
