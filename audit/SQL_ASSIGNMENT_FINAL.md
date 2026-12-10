# SQL assignment, final (updated 2026-12-09)

This replaces the 2026-12-08 version (see git history). It holds no solutions.

## 1. Status of every contract

Validated = covered by the clean browser run of 12-08 (140 passed, 1 skipped).

| Contract | Where | Written | Integrated | Validated |
|---|---|---|---|---|
| ACC-01 | `USER.is_active (schema)` | yes (R7) | yes | yes |
| ACC-02 | `AdminSql.SET_USER_ACTIVE` | yes (R7) | yes | yes |
| ACC-03 | `AccountSql.FIND_BY_EMAIL` | yes (R7) | yes | yes |
| ACC-04 | `AccountSql.FIND_BY_ID` | yes (R7) | yes | yes |
| ACC-05 | `ReservationSql.READ_LOCK_ELIGIBILITY` | yes (R7) | yes | yes |
| ACC-06 | `AdminSql.LIST_USERS` | yes (R7) | yes | yes |
| CLK-01 | `AdminSql.DB_NOW` | yes (R7) | yes | yes |
| ADM-01 | `AdminSql.UPDATE_COMMENT_BODY` | yes (R7) | yes | yes |
| ADM-02 | `AdminSql.CHANGE_EMAIL` | yes (R7) | yes | yes |
| PAY-01a | `schema columns, checks, backfill` | yes (R7) | yes | yes |
| PAY-02a | `SpaceSql.FIND_SPACE` | yes (R7) | yes | yes |
| PAY-02b | `SpaceSql.LIST_ACTIVE_SPACES` | yes (R7) | yes | yes |
| PAY-02c | `SpaceSql.MAP_SPACES_BASE` | yes (R7) | yes | yes |
| PAY-02d | `SpaceSql.SEARCH_BY_CITY_AND_TYPE` | yes (R7) | yes | yes |
| PAY-02e | `ReservationSql.LIST_BOOKABLE_SLOTS` | yes (R7) | yes | yes |
| PAY-02f | `ReservationSql.READ_LOCK_SLOT` | yes (R7) | yes | yes |
| PAY-02g | `FavoritesSql.LIST_FAVORITES` | yes (R7) | yes | yes |
| PAY-02h | `SpaceSql.ADD_SPACE` | yes (R7) | yes | yes |
| PAY-02i | `SpaceSql.UPDATE_SPACE` | yes (R7) | yes | yes |
| PAY-02j | `SpaceSql.LIST_ALL_SPACES` | yes (R7) | yes | yes |
| PAY-01b | `drop access_mode and price (schema)` | yes (R7) | yes | yes |
| R-, B-, A-, E-, N-, U- (R4, R4b) | `sql/` classes | yes | yes, except DEM-01/02 (D-17) | yes |
| 12-09 seed, constraint and availability revisions | scripts | yes | applied, uncommitted | scripts run; account flags restored (SEED-02) |
| CT-02, SEED-01 to SEED-04 | section 2 | yes | applied | scripts run; browser run pending |

Current text of the paid-access statements: [SQL_REFERENCE.md](SQL_REFERENCE.md).

No intermediate schema is needed for PAY-01b: no Java, JSP or script refers to `access_mode` or `price` any more.

### What the 12-09 revisions change

| File | Revised | New | Notes |
|---|---|---|---|
| `schema.sql`, `workbench_setup.sql` | 8 seed statements (users, 3 billing updates, 2 spaces, 3 time-slot inserts) | none | both files carry identical seed data |
| `constraint_tests.sql` | 3 reservation inserts, 1 event insert | none | event now follows the slot 13 reservation |
| `functional_requirements.sql` | availability query (`EXISTS` instead of joins) | none | |

No Java statement changed. Edits made while applying them: the original e-mail addresses were kept (sign-in shortcuts and tests use them) and the existing seed hashes were reused, so no new hashes were generated. All 10 verify with `PasswordUtil.passwordMatches`.

Authorship: the author states these revisions are personally written, with assistance only for the demonstration hashes. `sql_authorship.json` is filled in by the team.

## 2. Seed and constraint contracts: all written (12-09)

| Contract | Result | Checked on a fresh load |
|---|---|---|
| CT-02 | second event on one reservation, commented out in `constraint_tests.sql` | run alone it fails with error 1062 |
| SEED-01 | slot 13 is `AVAILABLE` | yes, future slot on space 1 |
| SEED-02 | account roles and flags | users 1, 3, 5, 6, 7, 8, 10 match the required values |
| SEED-03 | user 4 stores `MASTERCARD-5555` | yes |
| SEED-04 | reservation 3 is `CANCELLED` | no confirmed reservation on a non-reservable space; event 3 kept |

No SQL contract is outstanding.

## 3. Decisions

D-1 is approved as option A (12-09): a paid reservation has a positive simulated fee, zero means free, no real payment. D-2 to D-7 were settled by the supplied SQL (fee above 0 means paid; `access_fee`, `is_reservable`, `reservation_fee`, `description`; old columns dropped; e-mail editable). Correct this if any of them was not intended.

ADM-02 is kept (12-09).

## 4. Seeded images

The 10 seeded `IMAGE` rows name paths such as `/images/events/bball1.jpg`. No such files exist, and the application serves only files uploaded through it, so each answers 404 "The image file is missing". For the demo, upload images through the application; removing or keeping the seed rows is your choice.

## Validation procedure

Copy `schema.sql`, change `CREATE DATABASE` and `USE` to `city_recreation_sql`, run the copy, then run the script being checked. Never run it against `city_recreation`.
