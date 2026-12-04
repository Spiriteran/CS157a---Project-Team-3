# Human SQL assignment packet, round 5

Date: 2026-12-03. Branch `bradley-dev`. This file holds **no SQL**. Each statement below is written by a team member and handed in with an `Author:` comment line above it, as in earlier rounds. The agent copies received text verbatim into `sql/team/received/` and into the generated `com.cityrecreation.sql.*Sql` classes (`audit/tools/gen_team_sql.py`). It never edits a statement.

Sections: §1 statements that do not exist yet (**missing**); §2 statements received but **not integrated**, and why; §3 parked contracts (need a decision first); §4 authorship record for the 50 integrated team statements.

Decisions this packet follows: D-17 rev (demotion preserves reservations), D-18 rev (paid access, `PAY00_SPEC.md`), D-19 (activation separate from role), D-20 (no permanent deletion without approval). All are in `FR_DECISION_REGISTER.md`.

## 1. Missing statements

### PAY-01a: add the paid-access attributes and set the seed spaces
* **FRs:** FR-01, FR-02, FR-05, FR-06, FR-18, FR-22, FR-28 (D-18 rev).
* **Behavior:** SPACE gains `access_fee`, `is_reservable`, `reservation_fee`, `payment_notes`, `info_url` with the defaults and CHECKs K-1, K-2 and K-4 (a non-reservable space has reservation fee 0) of `PAY00_SPEC.md` §1–2. Seed spaces get the values of §5. `access_mode` and `price` stay.
* **Tables:** SPACE only. **Inputs/outputs:** none (DDL plus per-space DML).
* **Transactions/locking:** run once on a fresh load. No application transaction.
* **Acceptance:** DESCRIBE shows five columns; the three CV-01 constraint demos fail as intended; the read-only E2E suite passes unchanged.
* **Dependencies:** D-P1..D-P5 answered (`PAY00_SPEC.md` §7).

### PAY-02: dependent statements that read and write the new attributes
* **FRs:** as PAY-01a, plus FR-13 (favorites list) and FR-29.
* **Behavior:** one revised statement per row of `PAY00_SPEC.md` §4. Note especially:
  * FR-1..FR-6 catalog reads (`FunctionalRequirementServlet`) return the five attributes **and hide spaces whose facility or city is inactive**. This is the change that fixes B-27 and B-NEW-1 (remediation item D). Today these reads check only `SPACE.is_active`.
  * B-04 lists only reservable spaces whose city is active, and outputs `reservation_fee`.
  * R-03 outputs `is_reservable` and `reservation_fee`.
  * U-03 and the admin insert/update/list statements use the five attributes.
* **Tables:** SPACE, FACILITY, CITY, TIME_SLOT, RESERVATION, SLOT_LOCK, USER_FAVORITE.
* **Transactions/locking:** R-03 and B-04 keep their current locking and place in the lock order (USER, then RESERVATION, then TIME_SLOT).
* **Acceptance:** `PAY00_SPEC.md` §6 cases W1, W2, R1–R4, U-bill and U-nobill. Tests `test_pending.py` FR01-f/g, FR02-b, FR03-c, FR05-d/e/f, FR06-e, FR18-c, FR22-c, FR28-d move from PENDING to run. New: a space of a deactivated facility or city disappears from search, map, favorites and booking.
* **Dependencies:** PAY-01a integrated. After this the agent changes Java only: billing gate only when `reservation_fee` > 0 (D-18 rev, D-P9/D-P10), and the reservable gate.

### PAY-01b: remove `access_mode` and `price`
* **Precondition:** PAY-02 integrated and the full regression green. **Acceptance:** full regression; a fresh load of the rewritten `schema.sql` gives the same SPACE shape.

### ACC-01..ACC-05: reversible account deactivation (D-19)
* **FRs:** FR-31 ("manages users"), FR-08/FR-09 (sign-in), FR-18 (eligibility), FR-24/FR-25 (RSVP, comments).
* **Behavior:** An account is active or inactive, independent of role. An inactive account cannot sign in, hold, confirm, RSVP or comment. Its reservations, favorites, preferences, comments and log entries stay. Reactivation restores everything. "No-account user" means an unauthenticated visitor, never a stored state.

| ID | Kind | Statement | Inputs → outputs | Locking |
|---|---|---|---|---|
| ACC-01 | DDL | USER gains an activation attribute (name, type, default "active"). Seed rows stay active | none | fresh load |
| ACC-02 | write | set one user's activation flag | flag, user id → rows affected (0 = 404) | runs after the two USER rows are locked with R-02 rev 2 in ascending id order, like role change (M-ADM-2) |
| ACC-03 | read | sign-in lookup by email returns the flag, so an inactive account is refused (replaces the reads behind `JdbcGeneralUserService.authenticate` / `findByEmail`) | email → user row + flag | none |
| ACC-04 | read | per-request user reload returns the flag, so an existing session stops on the next request (replaces the read behind `findById`, used by `Authz.currentUser`) | user id → user row + flag | none |
| ACC-05 | read+lock | **R-02 rev 3:** R-02 rev 2 plus the flag, so confirm refuses an inactive user under the same row lock (D-17 rev serialization) | user id → role, 2FA, billing, payment, flag | `FOR UPDATE` on the USER row, first in the lock order |

* **Acceptance:**
  * An admin deactivates a user. That user's open session gets 401 on the next request, and sign-in is refused with a clear message.
  * Reservations and favorites are unchanged (row counts).
  * After reactivation, sign-in works and the reservations are visible.
  * A confirm racing a deactivation keeps the reservation if it commits first, and is refused if it commits second.
  * An admin cannot deactivate themselves, and the last active admin cannot be deactivated.
* **Dependencies:** a decision on the attribute (D-19, D-10). The agent then adds the admin control and log entries (A-07). No deletion (D-20).

### CLK-01: read the database clock
* **FRs:** FR-28/FR-29 (admin creates slots that must not start in the past), FR-03.
* **Behavior:** return the database's current timestamp, so the admin past-slot check uses the same clock as B-04 and R-03. Today `AdminServlet.slotTimeProblem` uses the JVM clock. Remediation item C removed the same mix from the explore search (B-21).
* **Inputs/outputs:** none → one timestamp. **Locking:** none.
* **Acceptance:** with the JVM clock offset from MySQL's, a slot that starts one minute in the database's past is refused, and one a minute in its future is accepted.

### S-04 / CT-01: seed slots relative to the load day, and row-count check
Unchanged from `HUMAN_SQL_ASSIGNMENT.md` (S-04 at line 860, CT-01 at line 873). Still missing. Needed so a fresh load has future slots without manual dates.

### H-20 / N-12 (optional): availability that tells HELD from RESERVED (FR-03)
Unchanged from `SQL_HANDOFF_QUEUE.md` H-20. Optional; FR-03 stays PARTIAL without it.

## 2. Received but not integrated

| ID | Where received | Disposition | Reason |
|---|---|---|---|
| DEM-01 | R4:203 | **Rejected** | It cancels a demoted user's outstanding bookings. D-17 rev says demotion preserves reservations |
| DEM-02 | R4:212 | **Rejected** | It releases all holds at demotion. D-17 rev says holds expire normally and are neither released nor extended |
| R-02 (first version) | R4:7 | **Superseded** by R-02 rev 2 (R4b:5) | rev 2 adds `FOR UPDATE OF u`, which D-17 rev needs |

The text of all three is kept verbatim in `sql/team/received/`. No team statement was edited. Statements in `JdbcGeneralUserService` and other servlets that predate team authorship are tracked by `audit/sql_provenance.json` (UNESTABLISHED / GENERATED / NEW_UNRECORDED). They are not "received", so they are not in this table.

## 3. Parked: need a team decision first
* **D-SPACE (delete a space), D-USER (remove an account):** contracts in `SQL_CONTRACTS_DELETE_SPACE_USER.md`. Under D-20 they are not written unless the team explicitly approves permanent deletion. FR-28's "(deactivate)" and FR-31's "manages users" do not require it. Deactivation (N-07c, N-08b, N-09, and ACC-02 above) covers the behavior.

## 4. Authorship record for the integrated statements

The received files have no `Author:` lines (`SQL_INTAKE_R4.md` §1). Twelve of these texts are identical to earlier agent-generated text; `sql_provenance.py` keeps classifying those as GENERATED until a named author confirms them in writing (R3 §1). The agent does not fill in this column.

| Contract | Class.constant | Received at | Author (to be filled by the team) |
|---|---|---|---|
| R-01 | `AccountSql.SAVE_ELIGIBILITY` | R4:124 | |
| N-02 | `AccountSql.SAVE_PHONE` | R4:302 | |
| U-01 | `ProfileSql.READ_PROFILE` | R4:265 | |
| U-03 | `FavoritesSql.LIST_FAVORITES` | R4:286 | |
| R-02 rev 2 | `ReservationSql.READ_LOCK_ELIGIBILITY` | R4b:5 | |
| R-03 | `ReservationSql.READ_LOCK_SLOT` | R4:17 | |
| R-04 | `ReservationSql.SLOT_IS_RESERVED` | R4:28 | |
| R-05 | `ReservationSql.OTHER_LIVE_HOLD` | R4:35 | |
| R-06 | `ReservationSql.CLEAR_OWN_OR_EXPIRED_HOLD` | R4:43 | |
| R-07 | `ReservationSql.CREATE_HOLD` | R4:48 | |
| R-08 | `ReservationSql.OWN_LIVE_HOLD` | R4:52 | |
| R-08a | `ReservationSql.THIS_HOLD_IS_LIVE` | R4b:26 | |
| R-09 | `ReservationSql.REMOVE_OWN_HOLD` | R4:60 | |
| R-10 | `ReservationSql.SLOT_BACK_TO_AVAILABLE` | R4:65 | |
| R-11 | `ReservationSql.READ_LOCK_RESERVATION_FOR_CANCEL` | R4:71 | |
| B-01 | `ReservationSql.RESOLVE_HOLD` | R4:78 | |
| B-02 | `ReservationSql.READ_LOCK_RESERVATION_FOR_MOVE` | R4:85 | |
| B-03 | `ReservationSql.MOVE_RESERVATION` | R4:95 | |
| B-04 | `ReservationSql.LIST_BOOKABLE_SLOTS` | R4:100 | |
| A-01 | `AdminSql.LIST_USERS` | R4:307 | |
| A-02 | `AdminSql.ADD_FACILITY` | R4:318 | |
| A-04 | `AdminSql.FIND_OVERLAPPING_SLOT` | R4:322 | |
| A-05 | `AdminSql.ADD_SLOT` | R4:329 | |
| A-06 | `AdminSql.CHANGE_ROLE` | R4:198 | |
| A-07 | `AdminSql.WRITE_LOG` | R4:131 | |
| A-08 | `AdminSql.LOCK_SPACE` | R4b:16 | |
| N-07a | `AdminSql.CREATE_CITY` | R4:333 | |
| N-07b | `AdminSql.UPDATE_CITY` | R4:337 | |
| N-07c | `AdminSql.SET_CITY_ACTIVE` | R4:343 | |
| N-07d | `AdminSql.LIST_CITIES` | R4:348 | |
| N-08a | `AdminSql.UPDATE_FACILITY` | R4:353 | |
| N-08b | `AdminSql.SET_FACILITY_ACTIVE` | R4:362 | |
| N-09 | `AdminSql.SET_SPACE_ACTIVE` | R4:367 | |
| N-10 | `AdminSql.DELETE_EVENT` | R4:216 | |
| N-11 | `AdminSql.READ_SYSTEM_LOG` | R4:372 | |
| E-01 | `EventSql.SET_RSVP` | R4:137 | |
| E-01i | `EventSql.INVITE` | R4b:22 | |
| E-02 | `EventSql.ADD_COMMENT` | R4:144 | |
| E-03 | `EventSql.DELETE_OWN_COMMENT_IMAGES` | R4:148 | |
| E-04 | `EventSql.DELETE_OWN_COMMENT` | R4:155 | |
| E-05 | `EventSql.LIST_PARTICIPANTS` | R4:160 | |
| E-06 | `EventSql.LIST_COMMENTS` | R4:170 | |
| N-03 | `ImageSql.ADD_IMAGE` | R4:222 | |
| N-04a | `ImageSql.EVENT_IMAGES` | R4:182 | |
| N-04b | `ImageSql.COMMENT_IMAGES` | R4:188 | |
| N-01 | `ImageSql.DELETE_EVENT_IMAGES` | R4:194 | |
| N-05a | `ImageSql.LOCK_COUNT_EVENT_IMAGES` | R4:226 | |
| N-05b | `ImageSql.LOCK_COUNT_COMMENT_IMAGES` | R4:236 | |
| N-06 | `ImageSql.DELETE_IMAGE` | R4:246 | |
| N-13 | `ImageSql.READ_IMAGE` | R4:250 | |

50 statements.
