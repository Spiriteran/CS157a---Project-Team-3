# SQL assignment, final (2026-12-08)

This replaces `HUMAN_SQL_PACKET_R5.md` as the list of outstanding SQL. It holds no solutions. Everything not listed here either exists already or needs only Java.

## 0. Recovered batches: please confirm

| File (`sql/team/received/`, identical copy in `audit/answers/`) | Saved | SHA-256 (start) | Contract IDs |
|---|---|---|---|
| `SQL_R4_SUPPLIED_20261203.sql` | 2026-12-03 13:42 | `972930e520be2e14` | R-01, R-02 (superseded), R-03..R-11, B-01..B-04, A-07, E-01..E-06, N-04a, N-04b, N-01, A-06, DEM-01 and DEM-02 (rejected by D-17), N-10, N-03, N-05a, N-05b, N-06, N-13, U-01, U-03, N-02, A-01, A-02, A-04, A-05, N-07a..d, N-08a, N-08b, N-09, N-11 |
| `SQL_R4b_SUPPLIED_20261203.sql` | 2026-12-03 14:07 | `fb997fc843d77f5d` | R-02 rev 2, A-08, E-01i, R-08a |

All of it is integrated except the rejected and superseded items. I found nothing newer. **Which file or files did you write yourself?** I will record only those under your name.

## 1. Decisions needed before Package D (A, B and C can start now)

| ID | Question | Recommendation |
|---|---|---|
| D-1 | What marks a reservation as paid? **(A)** `reservation_fee > 0`. **(B)** a separate yes/no column, with the amount optional | **A**: no redundant column, and every paid seed space already has an amount. Choose B if a space can be paid with no listed price |
| D-2 | Column names | `access_fee`, `is_reservable`, `reservation_fee` |
| D-3 | Extra text columns. Your proposal lists "a general description of the space"; the schema has none | Add `description VARCHAR(500) NULL`. Skip the earlier `payment_notes` and `info_url` |
| D-4 | `is_reservable` default for a new space | FALSE; the admin form sends it explicitly |
| D-5 | Seed values. Today: reservation-only with price p becomes paid reservation p; open play becomes free walk-in; Lap Pool becomes paid walk-in 5.00. That leaves three of your six cases with no example | Also set space 8 to free access, free reservation; space 6 to paid access 20.00, free reservation; space 2 to access 5.00 and reservation 15.00 |
| D-6 | Migration: add columns, switch statements, then drop `access_mode` and `price` | Yes |
| D-7 | May an admin change another user's email? (ADM-02) | No. Email is the sign-in identity and is verified. Phone, role and activation are editable |
| D-8 | Does "full CRUD on reservations" need an admin to book **for** another user? | No. View, move and cancel cover it; admins can book for themselves |
| D-9 | Does availability CRUD need deleting or retiming slots? | No. Add, and set to AVAILABLE, OPEN_PLAY or CLOSED |

If you answer D-1 with B, add `reservation_requires_payment` wherever `reservation_fee` appears below.

## 2. How to work and hand in

- **Do not run `schema.sql` as it is.** It names `city_recreation`, which is the database your 8080 demo uses, and it drops every table. Copy the file, change the `CREATE DATABASE` and `USE` lines to `city_recreation_sql`, and run the copy.
- To test a `?` statement in Workbench, replace each `?` with the example value. Wrap writes in `START TRANSACTION;` and `ROLLBACK;`.
- Send one package at a time, in chat or as `sql/team/received/SQL_R7<letter>.sql`. Above each statement put `-- <ID>` and `-- Author: <name>`.
- "Blocks" means the feature cannot work without the statement.

**Order:** A, then B and C (all small), then D.

---

## Package A: account deactivation and restoration (blocks D-19, admin accounts)

Behaviour for the whole package: activation is separate from role. An inactive account cannot sign in, act through an open session, hold or confirm. Nothing is deleted. Reactivating changes only the flag. The acting admin cannot deactivate themselves, so one active admin always remains (Java; no counting statement needed).

### ACC-01: add the activation flag
- **FR:** FR-31, FR-08, FR-09. **Kind:** new (DDL).
- **Existing:** none. **Consumer:** `schema.sql`, `workbench_setup.sql`.
- **Table/columns:** `USER`: a new `is_active`, same style as `CITY.is_active`.
- **Behaviour:** every existing and newly registered user is active unless changed.
- **Inputs/output:** none. Register INSERT stays as it is, so the column needs a default.
- **Concepts:** `ALTER TABLE ... ADD`, `NOT NULL`, `DEFAULT`.
- **Transaction:** none.
- **Example and check:** `DESCRIBE USER` shows the column; all 10 seed rows are true.
- **Depends on:** nothing. **Blocks:** yes (ACC-02..06).

### ACC-02: set one user's activation
- **FR:** FR-31. **Kind:** new.
- **Consumer:** `AdminServlet`, new `/api/admin/users/active` handler; constant in `AdminSql`.
- **Table/columns:** `USER.is_active`, `USER.user_id`.
- **Behaviour:** set the flag for exactly one user.
- **Parameters:** 1 `BOOLEAN` flag, 2 `INT` user_id.
- **Result:** 1 row matched; 0 means no such user (404).
- **Concepts:** `UPDATE ... SET ... WHERE`.
- **Transaction:** runs after both USER rows (admin and target) are locked with ACC-05 in ascending id order, like the role change.
- **Example:** `(FALSE, 2)` deactivates user2; then `(TRUE, 2)` restores.
- **Check:** `SELECT` the row; role and billing are unchanged.
- **Depends on:** ACC-01. **Blocks:** yes.

### ACC-03: sign-in lookup by email
- **FR:** FR-08, FR-09. **Kind:** revision.
- **Existing:** `SELECT_USER_BASE` + `WHERE u.email = ?` in `JdbcGeneralUserService`.
- **Consumer:** `JdbcGeneralUserService.findByEmail` and `authenticate`.
- **Tables:** `USER u` joined to `ROLE r` on `role_id`.
- **Behaviour:** return the account including its flag; Java refuses inactive ones with a clear message.
- **Parameters:** 1 `VARCHAR` email.
- **Output columns:** `user_id, role_id, role_name, email, password_hash, phone_num, email_verified, twofa_enabled, billing_address, payment_method_stub, is_active`. 0 or 1 row.
- **Concepts:** inner join, equality filter.
- **Transaction:** none.
- **Example:** `'user2@example.com'` returns one row, `is_active` = 1.
- **Check:** column labels match exactly.
- **Depends on:** ACC-01. **Blocks:** yes.

### ACC-04: reload by user id
- **FR:** FR-09, FR-31. **Kind:** revision.
- **Existing:** `SELECT_USER_BASE` + `WHERE u.user_id = ?`.
- **Consumer:** `JdbcGeneralUserService.findById`, used by `Authz.currentUser` on every request.
- **Tables, output, concepts:** as ACC-03.
- **Parameters:** 1 `INT` user_id.
- **Behaviour:** an open session of a deactivated user stops on its next request.
- **Transaction:** none.
- **Example:** `2` returns user2.
- **Depends on:** ACC-01. **Blocks:** yes.

### ACC-05: eligibility read with lock (R-02 rev 3)
- **FR:** FR-18, FR-24, FR-30, FR-31. **Kind:** revision.
- **Existing:** `ReservationSql.READ_LOCK_ELIGIBILITY` (R-02 rev 2).
- **Consumer:** `ReservationServlet.requireEligible`, `AdminServlet.handleUpdateUserRole`, the new activation and admin-move handlers.
- **Tables:** `USER u`, `ROLE r`.
- **Behaviour:** rev 2 plus the flag, still locking only the USER row.
- **Parameters:** 1 `INT` user_id.
- **Output:** `role_name, email_verified, twofa_enabled, billing_address, payment_method_stub, is_active`.
- **Concepts:** join, `FOR UPDATE OF`.
- **Transaction:** first lock of every booking transaction (order USER, RESERVATION, TIME_SLOT).
- **Example:** `4` returns the admin row.
- **Check:** in two Workbench tabs, a locked row makes the second `SELECT ... FOR UPDATE` wait.
- **Depends on:** ACC-01. **Blocks:** yes.

### ACC-06: admin user list (A-01 rev)
- **FR:** FR-31. **Kind:** revision.
- **Existing:** `AdminSql.LIST_USERS`.
- **Consumer:** `AdminServlet` `GET /api/admin/users`.
- **Tables:** `USER`, `ROLE`.
- **Behaviour:** same list, plus the flag, so the page can show Deactivate or Restore.
- **Parameters:** none.
- **Output:** `user_id, email, role_name, email_verified, twofa_enabled, phone_num, is_active`, ordered by `user_id`. Never `password_hash`.
- **Concepts:** join, `ORDER BY`. **Transaction:** none.
- **Example and check:** 10 seed rows.
- **Depends on:** ACC-01. **Blocks:** yes (admin page).

## Package B: database clock

### CLK-01: read the database's current time
- **FR:** FR-03, FR-28, FR-29. **Kind:** new.
- **Existing:** `AdminServlet.slotTimeProblem` uses the Java clock; B-04 and R-03 use the database clock.
- **Consumer:** `AdminServlet.slotTimeProblem`; constant in `AdminSql`.
- **Tables:** none.
- **Behaviour:** one row with the same "now" that booking statements compare against.
- **Parameters:** none. **Output:** one column, `db_now`, type DATETIME.
- **Concepts:** current-timestamp function, column alias. **Transaction:** none.
- **Example and check:** matches the Workbench clock for the server's time zone.
- **Depends on:** nothing. **Blocks:** only consistency; slot creation works today.

## Package C: admin moderation

### ADM-01: admin edits a comment
- **FR:** FR-31/FR-32 ("moderate comments/events (delete/edit)"). **Kind:** new.
- **Existing:** admins can delete comments and edit events, but not edit comments.
- **Consumer:** `AdminConsoleServlet`, new `update_comment` action; constant in `AdminSql`.
- **Table/columns:** `COMMENT.body`, `COMMENT.comment_id`.
- **Behaviour:** replace the text only. Author, event and `created_time` do not change.
- **Parameters:** 1 `TEXT` body, 2 `INT` comment_id.
- **Result:** 1 row; 0 means 404.
- **Concepts:** `UPDATE`; the table name `COMMENT` is a keyword, so quote it as `schema.sql` does.
- **Transaction:** same transaction as the log entry (A-07).
- **Example:** `('edited by admin', 1)`.
- **Check:** `SELECT` that row; only `body` differs.
- **Depends on:** nothing. **Blocks:** yes (comment editing).

### ADM-02: only if D-7 is yes
- Change one user's email and reset `email_verified` to false.
- **Parameters:** 1 `VARCHAR` email, 2 `INT` user_id. **Result:** 1 row; a duplicate email must fail on the unique key.
- **Consumer:** `AdminServlet`; constant in `AdminSql`. **Concepts:** multi-column `UPDATE`. **FR:** FR-31.

---

## Package D: paid access (after section 1)

Rules: access fee, reservability and reservation fee are independent. A non-reservable space cannot have a reservation fee. Pay-to-play means either fee is above 0. Only a paid reservation needs billing address and payment stub. Access fees are paid on site. Names below assume the recommendations; `description` applies only if D-3 is yes.

"**The four attributes**" means `access_fee, is_reservable, reservation_fee, description`.

Unless a statement says otherwise: no transaction; it blocks fee display and filters.

### PAY-01a: add columns and set seed values
- **FR:** FR-01, 02, 05, 06, 18, 22, 28. **Kind:** new (DDL and DML).
- **Existing:** `SPACE.access_mode`, `SPACE.price`. Leave both in place for now.
- **Consumer:** `schema.sql`, `workbench_setup.sql`.
- **Columns:** `access_fee` and `reservation_fee` `DECIMAL(10,2) NOT NULL DEFAULT 0.00`; `is_reservable BOOLEAN NOT NULL`, default per D-4; `description VARCHAR(500) NULL`.
- **Constraints:** each fee 0 or more; not reservable implies reservation fee 0.
- **Seed:** per D-5, by `space_id`.
- **Concepts:** `ALTER TABLE`, `CHECK`, `UPDATE`, `CASE`.
- **Check:** `DESCRIBE SPACE`; three inserts that break a CHECK each fail; every seed space matches D-5.
- **Depends on:** D-1..D-5. **Blocks:** yes, all of Package D.

### PAY-02a: space details (FR-02)
- **Kind:** revision. **Existing / consumer:** `FunctionalRequirementServlet.SQL_FR2` (also used by search and the booking check).
- **Tables:** `SPACE s`, `FACILITY f`, `CITY c`.
- **Behaviour:** details of one space; no row if the space, its facility or its city is inactive.
- **Parameters:** 1 `INT` space_id.
- **Output:** `space_id, space_name, space_type`, the four attributes, `facility_name, address, city_name, state`.
- **Concepts:** joins, `AND` on three `is_active` flags.
- **Example:** `1` returns Indoor Court A. After deactivating city 1 in a rolled-back test, no row.

### PAY-02b: active space catalog (FR-05, search)
- **Kind:** revision. **Existing / consumer:** `SQL_FR5`; `SpaceSearchServlet`.
- **Tables:** as PAY-02a.
- **Behaviour:** every space whose space, facility and city are active. No label column; Java builds labels.
- **Parameters:** none.
- **Output:** `space_id, space_name, space_type`, the four attributes, `facility_name, address, city_name, state`. Order by name.
- **Concepts:** joins, filter, `ORDER BY`. Fee filtering is done in Java on these columns.
- **Example:** 12 rows on a fresh seed.

### PAY-02c: map spaces (FR-06)
- **Kind:** revision. **Existing / consumer:** `SQL_FR6_BASE`.
- **Behaviour:** active space, facility and city, with coordinates.
- **Parameters:** none in your text. Java appends ` AND c.name = ?` and the `ORDER BY`, so **end with the `WHERE` conditions and no `ORDER BY` or semicolon**.
- **Output:** `space_id, space_name, space_type`, the four attributes, `facility_id, facility_name, address, city_name, state, latitude, longitude`.
- **Concepts:** joins, `IS NOT NULL`.
- **Example:** with ` AND c.name = 'San Jose'`, only San Jose spaces.

### PAY-02d: city and type search (FR-01)
- **Kind:** revision. **Existing / consumer:** `SQL_FR1`.
- **Behaviour:** as today, also requiring an active city.
- **Parameters:** 1 `VARCHAR` city name, 2 `VARCHAR` space type.
- **Output:** unchanged (`facility_id, facility_name, address, city_name, space_type`).
- **Concepts:** joins, `GROUP BY`.
- **Example:** `('San Jose','Basketball Court')` returns Central Park Gym.
- Lower priority: the search page uses PAY-02b.

### PAY-02e: bookable slots (B-04 rev)
- **FR:** FR-03, FR-19. **Kind:** revision. **Existing:** `ReservationSql.LIST_BOOKABLE_SLOTS`. **Consumer:** `BookingServlet.querySlots`.
- **Tables:** `TIME_SLOT, SPACE, FACILITY, CITY, RESERVATION, SLOT_LOCK`.
- **Behaviour:** B-04 plus: space is reservable and city is active.
- **Parameters:** 1 `INT` space_id.
- **Output:** `slot_id, start_time, end_time, status, reservation_fee`.
- **Concepts:** `NOT EXISTS`, joins.
- **Example:** `1` lists future slots; `4` (walk-in) lists none.

### PAY-02f: read and lock a slot (R-03 rev)
- **FR:** FR-18, FR-20, FR-24, FR-30. **Kind:** revision. **Existing:** `ReservationSql.READ_LOCK_SLOT`. **Consumer:** `ReservationServlet.requireBookableSlot`.
- **Tables:** `TIME_SLOT, SPACE, FACILITY, CITY`.
- **Behaviour:** R-03 plus the facts Java needs to decide whether billing is required.
- **Parameters:** 1 `INT` slot_id.
- **Output:** `status, is_future, space_active, facility_active, city_active, is_reservable, reservation_fee`.
- **Concepts:** joins, boolean expression aliases, `FOR UPDATE OF ts`.
- **Transaction:** locks the slot only; last in the lock order.
- **Example:** `1` returns one row.
- **Blocks:** yes (free reservations without billing).

### PAY-02g: favorites list (U-03 rev)
- **FR:** FR-13. **Kind:** revision. **Existing:** `FavoritesSql.LIST_FAVORITES`. **Consumer:** `UserServlet` favorites, `favorites.jsp`.
- **Parameters:** 1 `INT` user_id.
- **Output:** `space_id, space_name, space_type`, the four attributes, `facility_name, city_name, favorited_at, is_available` (true only if space, facility and city are all active). Newest first. Keep inactive favorites so nothing disappears.
- **Concepts:** joins, boolean expression alias.
- **Example:** `1`.

### PAY-02h: admin adds a space
- **FR:** FR-28. **Kind:** revision. **Existing:** inline INSERT in `AdminServlet.handleCreateSpace` and `AdminConsoleServlet` `create_space`; both will use yours.
- **Parameters, in order:** `facility_id, name, space_type, access_fee, is_reservable, reservation_fee, description`. The new space is active.
- **Result:** 1 row, generated key.
- **Concepts:** `INSERT`. **Transaction:** with the log entry.
- **Example:** `(1,'Court C','Basketball Court',0,TRUE,0,NULL)`.
- **Blocks:** yes (after PAY-01b the old INSERT fails).

### PAY-02i: admin updates a space
- **FR:** FR-28. **Kind:** revision. **Existing:** inline UPDATE, `AdminConsoleServlet` `update_space`.
- **Parameters, in order:** `name, space_type, access_fee, is_reservable, reservation_fee, description, space_id`.
- **Result:** 1 row; 0 means 404.
- **Concepts:** `UPDATE`. **Transaction:** with the log entry. **Example:** `('Court A','Basketball Court',0,TRUE,15,NULL,1)`.
- **Blocks:** yes.

### PAY-02j: admin space list
- **FR:** FR-28. **Kind:** revision. **Existing:** `AdminConsoleServlet.SPACES_SQL`.
- **Parameters:** none.
- **Output:** `space_id, space_name, facility_name, space_type`, the four attributes, `is_active`. Order by facility then space. Includes inactive spaces.
- **Concepts:** join, `ORDER BY`. **Blocks:** yes.

### PAY-01b: remove the old columns (only after I report PAY-02 green)
- **Kind:** DDL. **Table:** `SPACE`: drop `access_mode`, its CHECK `chk_space_access_mode`, and `price`.
- **Consumer:** `schema.sql`, `workbench_setup.sql` (their `SPACE` definition and inserts in final form); update `functional_requirements.sql` and `constraint_tests.sql` where they name the old columns.
- **Concepts:** `ALTER TABLE ... DROP`. **Check:** a fresh load succeeds; `DESCRIBE SPACE` shows no old column.
- **Depends on:** PAY-02a..j integrated. **Blocks:** the final export.

---

## Not assigned (no SQL needed)
- **Admin moves another user's reservation (FR-30):** existing R-11, R-02, B-02, R-03, B-03.
- **Images:** implemented with your statements; the 8080 build is simply older.
- **Logging and log viewer:** existing A-07 and N-11.
- **Admin edits another user's phone:** existing N-02.
- **Admin image removal, event edit and delete, city and facility management:** exist.
- **HELD versus RESERVED display (H-20):** optional; not in the proposal's wording.
