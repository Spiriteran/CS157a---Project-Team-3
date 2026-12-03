# Consolidated human SQL remediation queue

**This file is the single queue.** It supersedes `H21_SQL_REWRITE_CHECKLIST.md` and the H-series in `SQL_HANDOFF_QUEUE.md`; both are kept for history only.
**Source:** `bradley-dev` @ `b6f18f4` (the Java is identical to `9fd82be`). Line numbers refer to that revision.
**Change control:**
- `python3 audit/tools/sql_provenance.py` classifies every SQL statement in the tree. It writes hashes and locations to `audit/sql_provenance.json` and never writes SQL text.
- `--strict` exits non-zero while any GENERATED, GENERATED_REVIEWED or NEW_UNRECORDED statement remains.
- It is change-control evidence. **It does not prove who wrote anything.**

**Rules for the team**
- Write each statement from the behavior described below. Do not edit the generated text into shape: a cosmetic rewrite of AI output is still AI output.
- Record every replacement in `audit/sql_authorship.json` with: `checklist_id`, `path`, the new `statement_sha256` from `sql_provenance.py`, `author`, `replacement_commit`, `date`, and `kind`.
  - `kind: "independent_rewrite"`: a person wrote it from the description. Only this counts as human-authored.
  - `kind: "reviewed_unchanged"`: a person reviewed the generated statement and kept it. It is reported as GENERATED_REVIEWED, which is **not compliant**.
- Keep the bind order shown, or change the Java `set…` calls beside the statement in the same commit.

## Current counts (`sql_provenance.py` on `b6f18f4`)

| Class | Statements | Meaning |
|---|---|---|
| GENERATED | 56 occurrences: 35 Java + 21 in `.sql` files. That is 32 distinct Java operations, and 12 distinct script statements forming 9 operations | Introduced by the Dec 2 agent commits `a9c5cdc`, `2edff67`, `d87a824`. **Not approved**, including where they already existed at `da2644f` |
| UNESTABLISHED | 175 | In the tree before the agent sessions (`2392e99`) or merged from teammates' `main` (`000e250`). Authorship is not established by any record |
| NEW_UNRECORDED | 0 | No SQL was added after the agent commits, including by this session's work |
| HUMAN_REPLACEMENT | 0 | The ledger is empty |

Correction to the earlier checklist: A-03 (space insert), U-02 (preferences save) and U-04 (favorite add) are text-identical to statements that existed at `2392e99`. The agent moved them but did not write them, so they are UNESTABLISHED and listed in section D.

---

## A. Generated Java statements: rewrite independently (32 operations)

Legend:
- **Auth** = the Java check that already runs before the statement.
- **Tx** = must run inside the caller's transaction (`conn` passed in, auto-commit off).
- **Lock** = the read must lock the row until commit.
- **Tests:** `I:` = `e2e/test_isolated.py`, `J:` = `e2e/test_journeys.py`.

### A1. Booking core (`ReservationServlet.java`, `BookingServlet.java`). Do these first; they guard against double booking.

| ID | Location (origin) | Behavior | Params → result | Relations | Tx / auth | FR · tests |
|---|---|---|---|---|---|---|
| R-02 | RS:61 (`d87a824`) | Read a user's role name, email-verified, 2FA, billing address, payment stub | user_id → 1 row | USER, ROLE | Tx · signed in | FR-18 · I:test_general_user_cannot_hold_or_book, J10 |
| R-03 | RS:83 (`d87a824`) | Read a slot's status, whether it starts after now, and whether its space and facility are active | slot_id → 1 row | TIME_SLOT, SPACE, FACILITY | Tx, **Lock** the slot · reservation role | FR-20/22 · I:test_hold_confirm_and_list |
| R-04 | RS:97 (`d87a824`) | Does a CONFIRMED reservation exist for the slot? | slot_id → exists | RESERVATION | Tx | FR-21 · J03 |
| R-05 | RS:98 (`d87a824`) | Does another user hold an unexpired lock on the slot? | slot_id, user_id → exists | SLOT_LOCK | Tx | FR-21 · I:test_second_user_cannot_take_held_slot |
| R-06 | RS:105 (`d87a824`) | Remove the slot's lock if it is the user's own or has expired | slot_id, user_id → count | SLOT_LOCK | Tx | FR-20 |
| R-07 | RS:107 (`d87a824`) | Add a lock for the user expiring N minutes from now; return lock_id | slot_id, user_id, minutes → generated key | SLOT_LOCK (unique slot_id) | Tx | FR-20/21 · J03 |
| R-08 | RS:119 (`d87a824`) | Does the user hold an unexpired lock on the slot? | slot_id, user_id → exists | SLOT_LOCK | Tx | FR-22 |
| R-09 | RS:129, RS:137, BS:111 (`a9c5cdc`) — **one operation, three call sites** | Remove the user's lock on the slot | slot_id, user_id → count | SLOT_LOCK | Tx | FR-20/22/24 |
| R-10 | RS:136 (`d87a824`) | Set the slot back to AVAILABLE, only if it is RESERVED | slot_id → count | TIME_SLOT | Tx | FR-25 · I:test_cancel_deletes_event_and_restores_slot |
| R-11 | RS:148 (`d87a824`) | Read a CONFIRMED reservation's slot and owner | reservation_id → slot_id, user_id | RESERVATION | Tx, **Lock** · Java checks owner or admin | FR-25/30 · J06, J11 |
| B-01 | BS:83 (`d87a824`) | Find a lock's slot, only for this user and not expired | lock_id, user_id → slot_id | SLOT_LOCK | Tx | FR-22 · I:test_second_user_cannot_take_held_slot |
| B-02 | BS:100 (`d87a824`) | Read the user's CONFIRMED reservation's slot and whether it is in the future | reservation_id, user_id → slot_id, is_future | RESERVATION, TIME_SLOT | Tx, **Lock** | FR-24 · I:test_cannot_move_someone_elses_reservation |
| B-03 | BS:109 (`d87a824`) | Point a reservation at another slot | slot_id, reservation_id → count | RESERVATION (unique active slot) | Tx | FR-24 · I:test_edit_reservation_by_space_date_time, J07 |
| B-04 | BS:183 (`d87a824`) | List a space's bookable slots: status AVAILABLE, in the future, active space and facility, no confirmed reservation, no unexpired lock; earliest first | space_id → rows (slot_id, start, end, status) | TIME_SLOT, RESERVATION, SLOT_LOCK, SPACE, FACILITY | read only | FR-03/24 · J07 |
| R-01 | RS:41 (`a9c5cdc`) | Set a user's 2FA flag, billing address, payment stub | twofa, billing, stub, user_id → count | USER | Tx in the upgrade · signed in, self only | FR-10/19 · I:test_upgrade_…, test_billing_validation |
| R-12 | RS:240 (`a9c5cdc`) | A user's reservations with slot, space, facility, city; newest slot first | user_id → rows | RESERVATION, TIME_SLOT, SPACE, FACILITY, CITY | read · self | FR-23 · I:test_hold_confirm_and_list |
| R-13 | RS:440 (`a9c5cdc`) | Create the event for a reservation; return event_id | reservation_id, title, description, visibility → key | EVENT (unique reservation_id) | · owner of the reservation | FR-26 · J04, J05 |

### A2. Events (`EventServlet.java`)

| ID | Location | Behavior | Params → result | Relations | Tx / auth | FR · tests |
|---|---|---|---|---|---|---|
| E-01 | ES:47 (`a9c5cdc`) | Set a user's status on an event; replace it and reset joined time if a row exists | user_id, event_id, status → count | EVENT_PARTICIPANT (PK user+event) | Tx · `EventAccess` level ≥ PARTICIPANT, or HOST/ADMIN for invites | FR-14/26 · I:test_private_event_invite_flow, J05 |
| E-02 | ES:50 (`a9c5cdc`) | Add a comment stamped now | event_id, user_id, body → count | COMMENT | · level ≥ PUBLIC and signed in | FR-15 · I:test_rsvp_comment_and_delete_own_only |
| E-03 | ES:140 (`a9c5cdc`) | Remove a comment's images, only if the comment is the user's | comment_id, user_id → count | IMAGE, COMMENT | Tx with E-04 | FR-16/27 |
| E-04 | ES:148 (`a9c5cdc`) | Remove a comment, only if it is the user's | comment_id, user_id → count (0 = not theirs) | COMMENT | Tx | FR-16 |
| E-05 | ES:171 (`a9c5cdc`) | List an event's participants with email, status, joined time; oldest first | event_id → rows | EVENT_PARTICIPANT, USER | · Java hides emails below HOST/ADMIN | FR-07/14 · readonly:test_public_participants_hide_emails_from_guests |
| E-06 | ES:206 (`a9c5cdc`) | List an event's comments with author email; oldest first | event_id → rows | COMMENT, USER | · as E-05 | FR-15 · J12 |

### A3. Accounts and admin (`UserServlet.java`, `AdminServlet.java`)

| ID | Location | Behavior | Params → result | Relations | Tx / auth | FR · tests |
|---|---|---|---|---|---|---|
| U-01 | US:230 (`a9c5cdc`) | One user's profile plus preferences and default city name; works with no preference row | user_id → 1 row | USER, ROLE, PREFERENCE, CITY | · self | FR-11/12 · I:test_preferences_save_validate_and_persist |
| U-05 | US:167 (`a9c5cdc`) | **Unreachable** (route returns 410) | — | USER | — | FR-09 · readonly:test_insecure_legacy_auth_routes_disabled |
| U-06 | US:197 (`a9c5cdc`) | **Unreachable** (same) | — | USER, ROLE | — | same |
| A-01 | AS:51 (`a9c5cdc`) | All users with role, verified, 2FA, phone; by id | — → rows | USER, ROLE | · admin (DB role) | FR-31 · I:test_admin_role_change… |
| A-02 | AS:131 (`a9c5cdc`) | Add an active facility (lat/long nullable); return id | city_id, name, address, lat, long → key | FACILITY | Tx · admin | FR-28 · I:test_admin_creates_facility…, J08 |
| A-04 | AS:222 (`a9c5cdc`) | Find a slot in the space overlapping a proposed range | space_id, **end, start** → slot_id | TIME_SLOT | Tx before A-05 · admin | FR-29 · I:test_admin_slot_creation… |
| A-05 | AS:235 (`a9c5cdc`) | Add a slot; return id | space_id, start, end, status → key | TIME_SLOT | Tx · admin | FR-29 · J08 |
| A-06 | AS:268 (`a9c5cdc`) | Change a user's role | role_id, user_id → count | USER | Tx · admin, or self-upgrade after 2FA (`AccountServlet`) | FR-10/31 · J09, J10 |
| A-07 | AS:285 (`a9c5cdc`) | Add a system log entry stamped now | user_id, text → count | SYSTEM_LOG | Tx of the caller | FR-32 |

**Dead code:** U-05 and U-06 may simply be **deleted** with their handlers. Deleting a generated statement needs no new SQL. That is a Java change, but it removes SQL text, so it waits for the team's OK.

## B. Generated seed and script statements (`2edff67`): 9 operations, each written once and pasted into both setup files

`schema.sql` and `workbench_setup.sql` carry identical copies. **Write each once, and use the same text in both files.**

| ID | Location | Behavior | Depends on | Blocks |
|---|---|---|---|---|
| S-01 | schema/workbench :213 | Ten USER rows with PBKDF2 hashes made by `PasswordUtil.hash` (a Java helper; a person runs it to make the hash values) | ROLE rows | every sign-in test; the harness seed accounts |
| S-02 | :226–228 (three statements, one operation) | Billing address and payment stub for users 2, 4, 9. Use the `VISA-4242` form so they pass the new billing check | S-01 | booking with seed accounts |
| S-03 | :267 | Spaces 11–12 (Fremont, Vasona) | FACILITY rows | map/search demo data |
| S-04 | :271 | Ten future slots dated relative to load day (+7 to +9 days) | SPACE rows | all booking tests on a fresh load |
| S-05 | :284 | Test slots on space 1: one past, one closed, one open | S-04 | readonly:test_availability_page_hides_past_slots |
| S-06 | :290 | Slots for spaces 11–12 | S-03 | search "available" |
| C-01 | constraint_tests.sql:26–28 | Two CANCELLED and one CONFIRMED reservation on one slot (proves the active-slot unique key) | S-05 | constraint demo |
| C-02 | constraint_tests.sql:35 | An event for the reservation just inserted | C-01 | constraint demo |
| F-01 | functional_requirements.sql:44 | FR-3 sample query window moved from a fixed date to a relative one | S-04 | report screenshots |

## C. Operations with no SQL yet (new, human-written)

| ID | Behavior (inputs → output) | Relations | Tx / auth | Depends on | FR · tests |
|---|---|---|---|---|---|
| N-01 (was H-1) | Delete an event's own images (event_id → count). The file names come from N-04 first | IMAGE | inside the cancel Tx (`ReservationServlet.deleteEventOf`) | N-04 | FR-25 · I:test_cancel_with_event_images |
| N-02 (H-4) | Set the signed-in user's phone (user_id, phone → count) | USER | self | — | FR-10/11 · I:test_phone_change_after_registration_blocked |
| N-03 (H-14) | Add one image row for an event **or** a comment (uploader, event_id or comment_id, file name, mime type, bytes → key) | IMAGE (XOR check) | Tx with N-05 · uploader is RESERVATION_USER/ADMIN and has access to the event | — | FR-27 · I:test_image_upload |
| N-04 (H-14) | List images of one event, or of one comment (id → rows: image_id, file, type, size, uploader) | IMAGE | read · `EventAccess` ≠ NONE | — | FR-27 |
| N-05 (H-14) | Count images of one event, or of one comment (id → count) | IMAGE | **Lock** or serializable with N-03, so two uploads can't both pass the limit | — | FR-27 |
| N-06 (H-14) | Delete one image by id; uploader or admin (image_id → count, plus its file name for cleanup) | IMAGE | Tx · Java checks uploader or admin | N-04 | FR-27/32 |
| N-07 (H-15) | City: add, rename (city fields → key/count). Deactivate **only if the team approves a schema change** | CITY | admin | — | FR-28 · I:test_admin_city_management |
| N-08 (H-16) | Facility: update name, address, coordinates; set active on/off | FACILITY | admin | — | FR-28 |
| N-09 (H-17) | Space: set active back on | SPACE | admin | — | FR-28 |
| N-10 (H-18) | Admin deletes an event: same cleanup as cancel, without cancelling the reservation | EVENT, COMMENT, EVENT_PARTICIPANT, IMAGE | Tx · admin | N-01, E-03-style comment-image delete (an admin variant exists: `AdminConsoleServlet.DELETE_COMMENT_IMAGES_SQL`, UNESTABLISHED) | FR-32 |
| N-11 (H-19) | Read the system log, newest first, filter by action/user | SYSTEM_LOG | admin | — | FR-32 · I:test_log_viewer |
| N-12 (H-20, optional) | Availability that tells HELD from RESERVED | TIME_SLOT, RESERVATION, SLOT_LOCK | read | — | FR-03 |

## D. UNESTABLISHED statements (175): review recommended, not blocking under the current rule

- These were in the tree before the agent sessions, or came from teammates' `main`. No record shows who wrote them. A person should confirm authorship before submission.
- Most relevant to the running app:
  - `JdbcGeneralUserService` (19)
  - `AdminConsoleServlet` (14)
  - `FunctionalRequirementServlet` FR-1..FR-6
  - `MyEventsServlet`
  - the three moved statements: A-03 (`AdminServlet` space insert), U-02 (`UserServlet` preferences save), U-04 (`UserServlet` favorite add)
  - the bulk of `schema.sql` and `workbench_setup.sql`
- The full list with hashes is in `audit/sql_provenance.json` (class `UNESTABLISHED`).

## E. Dependency order

1. **H-13 test database** (environment; see `H13_PROVISIONING.md`). The person may load the current seed for **testing only**; that does not make it compliant.
2. **S-01, S-02** (sign-in and booking with seed accounts), then **S-03..S-06**.
3. **A1 booking core**: R-02..R-11, B-01..B-04, R-01, R-12, R-13.
4. **A2 events**: E-01..E-06. **A3**: U-01, A-01, A-02, A-04..A-07. Delete U-05 and U-06.
5. **N-04 → N-01** (cancellation with images). **N-03, N-05, N-06** (upload).
6. **N-02**, then **N-07..N-11**, then N-12.
7. Re-run `sql_provenance.py --strict` and the full e2e suite on the isolated database. Attach both outputs to the PR.

## F. Ledger status

| ID | Human author | Replacement commit | Kind |
|---|---|---|---|
| (none yet) | | | |
