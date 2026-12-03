# PAY-00: physical specification for approved P1 (paid access)

Date: 2026-12-03. Status: **draft for the owner's review**. P1 placement is approved and not reopened here: five attributes on SPACE replace `access_mode` and `price`.

This file holds no DDL, DML or migration SQL. PAY-01 and PAY-02 (§7) are written by team members from it.

Items marked **[DECIDE]** need the owner's answer before PAY-01 is handed out. Everything else follows from approved decisions (P1, questions 2–5 of `PAYMENT_DEMOTION_PROPOSAL.md` §3, answered by the recommended options in §5 of that file).

## 1. Attributes (on SPACE)

| # | Attribute | MySQL type | Null | Default | Meaning |
|---|---|---|---|---|---|
| 1 | `entry_fee` | DECIMAL(10,2) | NOT NULL | 0.00 | cost to enter or play without a booking; 0 = free |
| 2 | `booking_mode` | VARCHAR(10) | NOT NULL | `'NONE'` | whether slots can be booked |
| 3 | `booking_fee` | DECIMAL(10,2) | NOT NULL | 0.00 | mock cost per booked slot (per slot, not per hour) |
| 4 | `payment_notes` | VARCHAR(255) | NULL | NULL | short plain text, e.g. membership or day-pass terms |
| 5 | `info_url` | VARCHAR(500) | NULL | NULL | informational link to the operator's page; never a booking or payment path |

Notes:

* DECIMAL(10,2) is the same as today's `price`, so the existing values move over without rounding.
* VARCHAR(10) + CHECK follows the course style already used for `access_mode`, `status` and `visibility` (no ENUM in this schema).
* **[DECIDE D-P1] Names.** The names above are proposed. Every dependent statement (§4) uses whatever the owner approves. Alternatives: `admission_fee` for `entry_fee`, `notes` for `payment_notes`, `info_link` for `info_url`.
* **[DECIDE D-P2] Default booking mode for a new space.** Proposed: `'NONE'`, so a space created without the field is walk-in only and never bookable by accident. The alternative `'REQUIRED'` matches today's admin form default (`RESERVATION_ONLY`).

## 2. Constraints

| ID | Rule | Where |
|---|---|---|
| K-1 | `booking_mode` ∈ {`NONE`, `OPTIONAL`, `REQUIRED`} (upper case, like the other status columns) | CHECK |
| K-2 | `entry_fee` ≥ 0 | CHECK |
| K-3 | `booking_fee` ≥ 0 | CHECK |
| K-4 | `booking_mode` = `NONE` implies `booking_fee` = 0 | CHECK (one row, so a table CHECK suffices) |
| K-5 | `info_url`, when present, starts with `http://` or `https://` | Java validation (proposed); a CHECK is optional **[DECIDE D-P3]** |
| K-6 | `payment_notes` and `info_url` are shown as plain text / plain link, HTML-escaped | JSP (`c:out`) |
| K-7 | an upper bound on fees (e.g. ≤ 10000.00) | Java form validation only |

* MySQL 8.0.16+ enforces CHECK. The server is MySQL 8; the local `mysql` client is 5.7, which does not matter because the server enforces the constraint.
* CV-01 gets one demonstration per new CHECK: a negative entry fee, an unknown mode, and mode NONE with a non-zero fee. Each must fail.

## 3. Replacement of `access_mode` and `price`

* **End state:** `access_mode`, its CHECK and `price` are gone. No code or report reads them.
* **Display labels:** the three old labels are no longer categories. Java derives the display label from (entry_fee, booking_mode, booking_fee) as in §6.
* **`TIME_SLOT.status = 'OPEN_PLAY'`** is unrelated and stays: a scheduled drop-in period.

### Migration strategy (expand → switch → contract)

Dropping the old columns in the same step as adding the new ones would break every catalog query at once. That includes FR-1..FR-6, explore, favorites, booking and the admin pages, and none of their replacements are integrated yet.

| Step | Who | What | App state |
|---|---|---|---|
| PAY-01a | human SQL | add the five columns with their defaults and CHECKs; set the values of the 12 seed spaces (§5) | old columns still present; app unchanged and working |
| PAY-02 | human SQL + Java | the dependent statements (§4) read and write the new columns; Java derives labels; the booking gate uses `booking_mode` | both sets present; only the new set is read |
| PAY-01b | human SQL | drop `access_mode`, its CHECK and `price` | P1 end state |
| seed | human SQL | `schema.sql` / `workbench_setup.sql` create SPACE directly in the end state and insert the 12 rows with the new columns (S-03 and the first SPACE insert) | fresh loads match |

* The middle state, with both sets of columns, lasts only until PAY-02 is integrated. It is a migration step, not P2. During it the admin create/update writes only the new set, so the old values may go stale; nothing reads them by then.
* **The owner's dev DB** (`city_recreation`) gets PAY-01a, then PAY-01b, each after a fresh backup and explicit authorization.
* **A fresh load** uses the rewritten `schema.sql` directly.

**[DECIDE D-P4]** Approve the three-step strategy. The alternative, one step with PAY-02 integrated in the same commit, means a longer window in which nothing can be tested.

## 4. Affected statements (all re-authored by people in PAY-02)

The current text of each is generated or unestablished. Line numbers are from `9f5f52f`.

**Application: catalog and search reads**

| Op / UJ | Location | Today reads | Change |
|---|---|---|---|
| UJ-19..UJ-24 | `FunctionalRequirementServlet` FR-1..FR-6 (lines 42–104) | `access_mode`, `price`, and a CASE label in FR-5 (89–100) | select the five attributes; FR-5 groups by booking mode, with the label derived in Java; V-CITY (inactive cities hidden) is checked in the same pass |
| U-03 | `UserServlet.java:263` (favorites) | `access_mode`, `price` | five attributes |
| UJ-40 | `JdbcGeneralUserService.java:227` (favorites, service path) | `access_mode`, `price` | five attributes; `FavoriteSpace` model fields change (Java) |
| B-04 | `BookingServlet.java:183` | — | city active, `booking_mode` ≠ NONE, outputs `booking_fee` |
| R-03 | `ReservationServlet` `requireBookableSlot` | — | `city_active`, `booking_mode` |

**Application: Java that decides behavior from the old values (agent, no SQL)**

| Location | Today | After |
|---|---|---|
| `BookingServlet.java:173` | OPEN_PLAY → 409 | `booking_mode` = NONE → 409 (from R-03/FR-2 output) |
| `SpaceSearchServlet.java:83` | `reservable = access_mode ≠ OPEN_PLAY` | `reservable = booking_mode ≠ NONE`; adds the entry and booking filters |
| `MockGeneralUserService.java:50–59` | mock catalog with access modes | mock values for the new fields (no SQL) |
| pages `explore`, `favorites`, `availability`, `reservations`, `admin` | show `access_mode` / `price` | derived label, entry and booking fee, notes, link |

**Application: admin writes**

| Op / UJ | Location | Change |
|---|---|---|
| UJ-13 (A-03) | `AdminServlet.java:161`, `AdminConsoleServlet.java:76` (insert space) | write the five attributes instead of `access_mode`, `price` |
| UJ-10 | `AdminConsoleServlet.java:81` (update space) | same |
| UJ-04..UJ-08 | `AdminConsoleServlet.java:38` (admin lists) | the space list shows the five attributes |

**Scripts and report**

| File | Lines | Change |
|---|---|---|
| `schema.sql`, `workbench_setup.sql` | SPACE DDL (50–60), SPACE seed (254, 267) | end-state DDL and seed per §5 |
| `functional_requirements.sql` | FR-1, FR-2 and FR-5 samples | new columns |
| `general_user_functional_requirements.sql` | favorites/search samples | new columns |
| `constraint_tests.sql` | access-mode CHECK demo | replaced by the K-1..K-4 demos |
| `db_model_design.md`, ERD | SPACE entity | five attributes; `access_mode`/`price` removed |
| report | data dictionary, fee-model section | — |

## 5. Seed mapping for the 12 spaces

**Known values** come from the current seed under the approved default mapping (proposal §3): OPEN_PLAY → free walk-in; RESERVATION_ONLY p → free entry, REQUIRED, booking fee p; PAY_TO_PLAY p → entry p, NONE.

That mapping alone covers only C1, C2 and C6. Seven of the ten approved combinations would have no seed row and could not be shown or filtered.

Option B therefore reassigns some spaces. **Every value marked "assumed" is invented for coverage and needs the owner's yes.**

| Space | Name | Today | Option A: default mapping (known) | Option B: full coverage | Basis |
|---|---|---|---|---|---|
| 1 | Indoor Court A | RES 15.00 | C6: 0 / REQUIRED / 15.00 | **C6**: 0 / REQUIRED / 15.00 | known |
| 2 | Indoor Court B | RES 15.00 | C6: 0 / REQUIRED / 15.00 | **C10**: entry 5.00 / REQUIRED / 15.00 | entry assumed |
| 3 | Field 1 | RES 25.00 | C6: 0 / REQUIRED / 25.00 | **C6**: 0 / REQUIRED / 25.00 | known |
| 4 | Field 2 | OPEN 0.00 | C1: 0 / NONE / 0 | **C1**: 0 / NONE / 0 | known |
| 5 | Tennis Court 1 | RES 10.00 | C6: 0 / REQUIRED / 10.00 | **C4**: 0 / OPTIONAL / 10.00 | mode assumed |
| 6 | Multi-purpose Room | RES 20.00 | C6: 0 / REQUIRED / 20.00 | **C9**: entry 20.00 / REQUIRED / 0 | 20.00 reread as entry; assumed |
| 7 | Volleyball Sand 1 | OPEN 0.00 | C1: 0 / NONE / 0 | **C1**: 0 / NONE / 0 | known |
| 8 | Pickleball 1 | OPEN 0.00 | C1: 0 / NONE / 0 | **C3**: 0 / OPTIONAL / 0 | mode assumed |
| 9 | Baseball Diamond A | RES 30.00 | C6: 0 / REQUIRED / 30.00 | **C8**: entry 5.00 / OPTIONAL / 30.00 | entry and mode assumed |
| 10 | Lap Pool Lane 1 | PAY 5.00 | C2: 5.00 / NONE / 0 | **C2**: 5.00 / NONE / 0 | known (see D-P6) |
| 11 | Fremont Court 1 | RES 12.00 | C6: 0 / REQUIRED / 12.00 | **C5**: 0 / REQUIRED / 0 | fee dropped; assumed |
| 12 | Vasona Field 1 | OPEN 0.00 | C1: 0 / NONE / 0 | **C7**: entry 4.00 / OPTIONAL / 0 | entry and mode assumed |

* `payment_notes`: NULL everywhere, except an assumed "Day pass at the front desk" on space 10.
* `info_url`: NULL everywhere. No real operator URLs are known, and invented ones would look real.

**Consistency with existing seed rows** (from `schema.sql` 272–315; slot ids by insert order):

| Space | Seed rows | Option A | Option B |
|---|---|---|---|
| 8 | slot 8 has a **CONFIRMED** reservation (user 10) with an event | inconsistent: a booking on a walk-in space | consistent (C3 is bookable) |
| 7 | slot 7 AVAILABLE (a CANCELLED reservation only) | the walk-in space shows an AVAILABLE slot; B-04 hides it, but the seed reads oddly | same |
| 10 | slot 10 AVAILABLE (a CANCELLED reservation only) | same as space 7 | same |
| 12 | slots 16, 17 AVAILABLE | inconsistent (walk-in) | consistent (C7 is bookable) |
| 1 | slots 1, 2, 11–13; the E2E suite books on space 1 | unchanged | unchanged |

* **[DECIDE D-P5] Option A or B.** Recommendation: **B**, because:
  * the acceptance cases need all ten combinations;
  * it fixes the space 8 and space 12 inconsistencies;
  * it leaves space 1, which the tests use, unchanged.
* **[DECIDE D-P6] Lap Pool (space 10):** C2 (paid walk-in, the default), or C8 (paid entry plus optional paid lane booking, e.g. 2.00). Under C8, space 9 would take C2 instead.
* **[DECIDE D-P7] Walk-in slots on spaces 7 and 10:** change their seed status to `OPEN_PLAY` (a drop-in period), or leave them AVAILABLE and rely on B-04 hiding them. Recommendation: OPEN_PLAY. That is part of the S-04/S-05 seed task.
* **[DECIDE D-P8] Amounts:** all assumed fees (5.00, 4.00, 20.00 reread as entry) are placeholders. Any non-negative values work for the tests.

## 6. Acceptance: the ten valid combinations

The setup for each case is a space with the given values, an active facility and city, and one future AVAILABLE slot.

| # | entry_fee | booking_mode | booking_fee | Label (Java) | Search: entry filter | Search: booking filter | Availability page | Hold / confirm | Confirm screen |
|---|---|---|---|---|---|---|---|---|---|
| C1 | 0 | NONE | 0 | Free · walk-in | free | not bookable | "walk-in only", no times | 409 | — |
| C2 | >0 | NONE | 0 | $x entry · walk-in | paid | not bookable | as C1, plus notes and link | 409 | — |
| C3 | 0 | OPTIONAL | 0 | Free · booking optional | free | free booking | times listed | allowed for eligible users | $0.00, nothing charged |
| C4 | 0 | OPTIONAL | >0 | Free entry · $y to book | free | paid booking | times + fee | allowed | $y, card stub shown, nothing charged |
| C5 | 0 | REQUIRED | 0 | Free · booking required | free | free booking | times | allowed | $0.00 |
| C6 | 0 | REQUIRED | >0 | $y per slot | free | paid booking | times + fee | allowed | $y |
| C7 | >0 | OPTIONAL | 0 | $x entry · free booking optional | paid | free booking | times | allowed | $0.00 booking (entry paid on site) |
| C8 | >0 | OPTIONAL | >0 | $x entry · $y to book | paid | paid booking | times + fee | allowed | $y |
| C9 | >0 | REQUIRED | 0 | $x entry · booking required (free) | paid | free booking | times | allowed | $0.00 |
| C10 | >0 | REQUIRED | >0 | $x entry · $y per slot | paid | paid booking | times + fee | allowed | $y |

**Negative cases (all modes):**

* a GENERAL_USER, or a reservation user without billing, is refused exactly as today;
* the entry fee never changes the booking outcome;
* NONE with booking_fee > 0 cannot be stored (K-4);
* the admin form refuses negative fees and unknown modes with 400 before the database.

**Filters:**

* entry = any / free / paid, AND booking = any / not bookable / free booking / paid booking;
* each of the 12 filter pairs returns exactly the seed spaces of the matching combinations (Option B gives each combination at least one space).

**Subfeatures to add as PENDING in `e2e/subfeatures.py`:**

* FR01-f/g;
* FR02-b;
* FR03-c;
* FR05-d/e/f;
* FR06-e;
* FR22-c;
* FR28-d.

These were already named in the proposal §4 and are mapped to C1–C10 here.

## 7. Homework contracts

### PAY-01a — add the P1 attributes and set the seed spaces (DDL + DML; human)

* **Input:** this spec with D-P1..D-P8 answered.
* **Statement 1 (DDL):** add the five columns of §1 to SPACE with the types, nullability, defaults and CHECKs K-1..K-4 (and K-5 if D-P3 says CHECK). Existing rows take the defaults.
* **Statement 2+ (DML):** give each of the 12 spaces its §5 values (by `space_id`). A space not listed keeps the defaults.
* **Must not:** drop or change `access_mode` or `price` (that is PAY-01b), touch other tables, or depend on the order of rows.
* **Observed result in Workbench:**
  * a DESCRIBE of SPACE showing the five columns;
  * a listing of the 12 rows;
  * the three K-demos from CV-01 each failing with a check-constraint error.
* **Acceptance:**
  * the app still runs unchanged (read-only E2E suite: same PASS count as before PAY-01a);
  * CV-01 demos fail as expected.

### PAY-01b — remove the old attributes (DDL; human)

* **Precondition:** PAY-02 integrated and its tests green. `sql_provenance.py` and a source search find no remaining read of `access_mode` or `price` on SPACE.
* **Statement:** remove the `access_mode` CHECK, then `access_mode` and `price`.
* **Acceptance:** full regression (with authorization); a fresh load of the rewritten `schema.sql` gives the same SPACE shape as the migrated dev DB.

### PAY-02 — dependent statements (SELECT/INSERT/UPDATE; human)

One answer slot per statement in §4, each keeping its current inputs and output labels, except:

* `access_mode` and `price` are replaced by the five labels of §1 (exact names per D-P1);
* catalog reads (UJ-19..UJ-24, U-03, UJ-40) and B-04 return only spaces whose facility **and city** are active (V-CITY);
* B-04 and R-03 follow their rev 2 contracts;
* admin space insert/update (UJ-13, UJ-10) take the five attributes as parameters, in the order given in the answer;
* FR-5 no longer computes a label in SQL. It returns the attributes, and Java derives the label (§6).

**Acceptance:** §6 (C1–C10, filters, negatives), plus the existing FR-01..FR-06, FR-13, FR-18..FR-22, FR-28 and FR-29 tests.
