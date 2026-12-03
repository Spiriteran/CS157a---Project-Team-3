# H-21 — SQL rewrite checklist (team)

> **Superseded by `audit/SQL_REMEDIATION_QUEUE.md`** (statement-level provenance from `audit/tools/sql_provenance.py`). Kept for history; do not work from this file.

**Decision (Bradley, 2026-12-02):** the team rewrites the agent-written statements in place. They are not reverted.

**Why:** AI agent sessions wrote these statements on Dec 2 in commits `a9c5cdc`, `d87a824` and `2edff67`, and the commits went in under Bradley's name. The course rule says SQL must be human-written. A revert is not possible without editing SQL, because later commits changed every affected file.

**How to use this list**
1. Pick a statement, read its description below, and write your own statement from the description. Don't copy the current text.
2. Replace the current string in the file and keep the same bound parameters, in the same order, so the Java around it still works. If you change the order, update the `setInt`/`setString` calls next to it.
3. Tick the box and put your name and the date in the **Rewritten by** column, in the PR description or here. That record is the evidence of human authorship. Git history alone isn't evidence.
4. When a whole file is done, run `mvn -q clean package`, then `python3 -m pytest e2e` (with the H-13 test DB once it exists).

**Scope and limits**
- The list holds 36 Java statements plus 5 seed items. It covers every SQL string literal in `src/main/java` that first appeared in `a9c5cdc` or `d87a824`, grouped into whole statements, plus the seed changes in `2edff67`.
- Statements that already existed before those commits (for example the RESERVATION insert and the cancel update in `ReservationServlet`) are **not** listed. The transcripts didn't show who wrote them, so the team may want to confirm those too.
- Line numbers are from `bradley-dev` @ `813484c`.
- Parameters are listed in bind order. "Lock" means the row must be locked for the rest of the transaction, so a concurrent booking waits.

---

## ReservationServlet.java — booking core (do these first; they protect against double booking)

| ✓ | ID | Line | Where | What it must do | Inputs (bind order) | Output | Notes | Rewritten by |
|---|---|---|---|---|---|---|---|---|
| ☐ | R-01 | 41 | `UPDATE_ELIGIBILITY_SQL` | Set a user's 2FA flag, billing address and payment stub | twofa (bool), billing address, payment stub, user_id | rows changed | Also used by `AccountServlet` (upgrade, billing) | |
| ☐ | R-02 | 61 | `requireEligible` | Read one user's role name, email-verified flag, 2FA flag, billing address and payment stub | user_id | one row: role_name, email_verified, twofa_enabled, billing_address, payment_method_stub | Joins USER to ROLE | |
| ☐ | R-03 | 83 | `requireBookableSlot` | Read one slot's status, whether it starts in the future, and whether its space and its facility are active; **lock the slot row** | slot_id | one row: status, is_future, space_active, facility_active | Runs inside the booking transaction | |
| ☐ | R-04 | 97 | `requireBookableSlot` | Does a CONFIRMED reservation exist for this slot? | slot_id | any row = yes | | |
| ☐ | R-05 | 98 | `requireBookableSlot` | Does an unexpired lock on this slot exist that belongs to **someone else**? | slot_id, user_id | any row = yes | Expired = `expires_at` is not after now | |
| ☐ | R-06 | 105 | `holdSlot` | Remove this slot's lock if it is the user's own **or** already expired | slot_id, user_id | rows removed | Clears the way for a new hold | |
| ☐ | R-07 | 107 | `holdSlot` | Add a lock on the slot for the user, expiring N minutes from now; return the new lock_id | slot_id, user_id, minutes | generated lock_id | `SLOT_LOCK.slot_id` is unique, so a concurrent hold fails here | |
| ☐ | R-08 | 119 | `confirmHeldSlot` | Does the user hold an unexpired lock on this slot? | slot_id, user_id | any row = yes | | |
| ☐ | R-09 | 129 / 137 | `confirmHeldSlot`, `freeSlot` (same text twice; also `BookingServlet` 111) | Remove the user's lock on the slot | slot_id, user_id | rows removed | One rewrite can serve all three if kept identical | |
| ☐ | R-10 | 136 | `freeSlot` | Set a slot back to AVAILABLE, only if it is currently RESERVED | slot_id | rows changed | | |
| ☐ | R-11 | 148 | `cancelAndFree` | Read a CONFIRMED reservation's slot_id and owner user_id; **lock the reservation row** | reservation_id | slot_id, user_id | | |
| ☐ | R-12 | 240 | `doGet` (reservation history) | List one user's reservations, newest slot first, with reservation id, status and created time; the slot's id, start and end; the space's id, name, access mode and price; and the facility and city names | user_id | many rows | Joins RESERVATION → TIME_SLOT → SPACE → FACILITY → CITY | |
| ☐ | R-13 | 440 | `handleCreateEvent` | Create an EVENT for a reservation with title, description and visibility; return the new event_id | reservation_id, title, description, visibility | generated event_id | `EVENT.reservation_id` is unique: one event per reservation | |

## BookingServlet.java

| ✓ | ID | Line | Where | What it must do | Inputs | Output | Notes | Rewritten by |
|---|---|---|---|---|---|---|---|---|
| ☐ | B-01 | 83 | `confirm` | Find the slot_id of this lock, only if it belongs to the user and has not expired | lock_id, user_id | slot_id | | |
| ☐ | B-02 | 100 | `update` | Read the slot_id of the user's CONFIRMED reservation and whether that slot starts in the future; **lock the reservation row** | reservation_id, user_id | slot_id, is_future | Joins RESERVATION → TIME_SLOT | |
| ☐ | B-03 | 109 | `update` | Point a reservation at a different slot | new slot_id, reservation_id | rows changed | | |
| ☐ | B-04 | 183 | `querySlots` | List a space's bookable slots: status AVAILABLE, starts in the future, space and facility active, no CONFIRMED reservation, no unexpired lock; order by start time | space_id | slot_id, start_time, end_time, status | Feeds the reservations page and the edit picker | |

## EventServlet.java

| ✓ | ID | Line | Where | What it must do | Inputs | Output | Notes | Rewritten by |
|---|---|---|---|---|---|---|---|---|
| ☐ | E-01 | 47–49 | `UPSERT_RSVP_SQL` | Record a user's status on an event. If they already have a row, replace its status and reset joined time to now; otherwise add one | user_id, event_id, status | rows changed | Used for RSVP and invitations (INVITED) | |
| ☐ | E-02 | 50 | `INSERT_COMMENT_SQL` | Add a comment with created time = now | event_id, user_id, body | rows added | | |
| ☐ | E-03 | 140 | `doDelete` | Remove images attached to a comment, only if that comment belongs to the user | comment_id, user_id | rows removed | Must run before E-04 (no cascade) | |
| ☐ | E-04 | 148 | `doDelete` | Remove a comment, only if it belongs to the user | comment_id, user_id | rows removed; 0 means not yours | | |
| ☐ | E-05 | 171 | `handleGetParticipants` | List an event's participants, oldest join first: user_id, the user's email, status, joined time | event_id | many rows | Java decides which columns each viewer sees | |
| ☐ | E-06 | 208 | `handleGetComments` | List an event's comments, oldest first: comment id, event id, user id, author email, body, created time | event_id | many rows | | |

## UserServlet.java

| ✓ | ID | Line | Where | What it must do | Inputs | Output | Notes | Rewritten by |
|---|---|---|---|---|---|---|---|---|
| ☐ | U-01 | 230 | `handleGetMe` | Read one user's profile and preferences: id, email, role name, phone, verified flag, 2FA flag, billing, payment stub, default city id and name, sport, map radius, notification preference, calendar view. A user without a preference row still comes back | user_id | one row | Optional joins to PREFERENCE and CITY | |
| ☐ | U-02 | 311 | `handleUpdatePreferences` | Save a user's preferences. Add the row if missing, otherwise overwrite all five fields | user_id, default_city_id (nullable), default_sport (nullable), map_radius, notify_pref, calendar_view | rows changed | Java validates values first | |
| ☐ | U-03 | 338 | `handleGetFavorites` | List a user's favorite spaces, newest first: space id, name, type, access mode, price, facility name, city name, favorited time | user_id | many rows | | |
| ☐ | U-04 | 380 | `handleAddFavorite` | Add a favorite with created time = now; if it already exists, do nothing without error | user_id, space_id | 1 = added, 0 = already there | The page shows "added" from this count | |
| ☐ | U-05 | 167 | `handleRegister` (**unreachable**) | Old sign-up insert | — | — | The route returns 410. The team may simply **delete** this handler instead of rewriting | |
| ☐ | U-06 | 199 | `handleLogin` (**unreachable**) | Old sign-in lookup by email | — | — | Same as U-05 | |

## AdminServlet.java

| ✓ | ID | Line | Where | What it must do | Inputs | Output | Notes | Rewritten by |
|---|---|---|---|---|---|---|---|---|
| ☐ | A-01 | 51 | `doGet /users` | List all users by id: id, email, role name, verified flag, 2FA flag, phone | — | many rows | | |
| ☐ | A-02 | 131 | `handleCreateFacility` | Add an active facility with city, name, address, latitude and longitude (both nullable); return the id | city_id, name, address, latitude, longitude | generated facility_id | | |
| ☐ | A-03 | 161 | `handleCreateSpace` | Add an active space; return the id | facility_id, name, space_type, access_mode, price | generated space_id | | |
| ☐ | A-04 | 222 | `handleCreateSlot` | Find any slot in the same space that overlaps a proposed time range (starts before the new end **and** ends after the new start) | space_id, new end, new start (that order) | slot_id of a clash | Note the end-then-start bind order | |
| ☐ | A-05 | 235 | `handleCreateSlot` | Add a slot; return the id | space_id, start, end, status | generated slot_id | | |
| ☐ | A-06 | 268 | `UPDATE_USER_ROLE_SQL` | Change a user's role | role_id, user_id | rows changed | Also used by the 2FA upgrade in `AccountServlet` | |
| ☐ | A-07 | 285 | `logAction` | Add a system-log entry with time = now | user_id, action text | rows added | Every booking, login and admin change goes through this | |

## Seed data — `schema.sql` and `workbench_setup.sql` (commit `2edff67`)

| ✓ | ID | Where | What it must do | Rewritten by |
|---|---|---|---|---|
| ☐ | D-01 | USER rows | Ten users with PBKDF2 password hashes. The hashes themselves are generated by `PasswordUtil`, not SQL. A person should regenerate or confirm them and write the rows | |
| ☐ | D-02 | three billing rows after USER | Give users 2, 4 and 9 a billing address and payment stub (consider `VISA-4242`-style stubs; see H-11) | |
| ☐ | D-03 | TIME_SLOT rows | Slots dated relative to the load day (7–9 days ahead) so a fresh database always has future slots. One past slot, one closed slot and one open slot on space 1 exist for tests | |
| ☐ | D-04 | SPACE/FACILITY rows | The Fremont and Vasona additions (spaces 11–12) and their slots 14–17 | |
| ☐ | D-05 | `constraint_tests.sql`, `functional_requirements.sql` | The small edits made to match the new seed ids | |

---

**After everything is ticked:**
- `python3 audit/tools/sql_fragment_check.py 813484c` should list only the team's new statements.
- Record the reviewers in the PR description.
- Then `bradley-dev` can become a PR candidate (`audit/PR_CANDIDATES.md`).
