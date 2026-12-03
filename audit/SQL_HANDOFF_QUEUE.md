# Human SQL handoff queue

> **Superseded by `audit/SQL_REMEDIATION_QUEUE.md`** (statement-level provenance from `audit/tools/sql_provenance.py`). Kept for history; do not work from this file.

The course rule: **SQL must be human-written.** None of the items below contains a SQL
statement. Each describes behavior for a team member to write and review. When a statement lands,
put it in a package-visible constant next to the Java that calls it (the pattern used in
`AdminServlet.UPDATE_USER_ROLE_SQL`, `ReservationServlet.UPDATE_ELIGIBILITY_SQL`), then turn the
matching `BLOCKED_SQL` test in `e2e/` into a real test.

Priority order for the Dec 3 rehearsal: **H-21, H-13, H-1, H-14, H-4**, then the rest.

---

## H-21 — Review agent-written SQL already in the branch (compliance, highest priority)

**Decided (2026-12-02):** the team rewrites these statements in place; they are not reverted, because the revert conflicts with later work and resolving it would mean editing SQL. Work through `audit/H21_SQL_REWRITE_CHECKLIST.md`: 36 Java statements and 5 seed items, each described without SQL.

Local session transcripts show that on Dec 2, AI agent sessions wrote SQL that was committed
under Bradley's Git identity. Git history alone does not establish who wrote any SQL, so treat
everything below as unreviewed until a person reads it, rewrites it if needed, and records that
review:

| Commit | What the agent wrote |
|---|---|
| `2edff67` (fix/sql, merged via `88aa633`) | `schema.sql` seed: PBKDF2 password rows, relative-date `TIME_SLOT` inserts (slots 11–17), three billing `UPDATE` rows, Fremont/Vasona spaces |
| `a9c5cdc` | SQL in `UserServlet`, `AuthServlet`, `EventServlet` (RSVP upsert/delete, comment insert/delete, preferences, favorites) |
| `b9a5ae1`, `d87a824` | servlet SQL for booking eligibility, booking/admin logging, lock and confirm transactions in `ReservationServlet`/`BookingServlet`/`AdminServlet`/`AdminConsoleServlet` |

- **Inputs:** the diff of each commit (`git show <commit> -- '*.java' '*.sql'`).
- **Output:** a short note naming the reviewer and which statements were kept, changed or rewritten.
- **Acceptance:** every SQL literal in `src/main/java` and every statement in `schema.sql` has a human reviewer recorded. The work in this session added **no new SQL text**: `python3 audit/tools/sql_fragment_check.py da2644f` reports 0 SQL-looking literals that were not already present at `da2644f`. The check compares literals one at a time. It does not catch two existing literals glued together at runtime; none were.

## H-13 — Isolated test database and restricted user (environment)

- **Behavior:** a database named for example `city_recreation_test`, loaded with the same schema and seed. Plus a MySQL user that can read and write only that database and cannot open `city_recreation`.
- **Why a person:** `schema.sql` hardcodes `CREATE DATABASE city_recreation` and `USE city_recreation` (lines 9–10). Loading it elsewhere would mean editing SQL or rewriting the database name with an unchecked substitution. Both are forbidden. The person may make a copy of the script that targets the test database, create the user, and grant it rights. Root is used only by that person, never by the harness.
- **Hand back:** `E2E_DB_NAME`, `E2E_DB_USER` and `E2E_DB_PASSWORD`, set in the shell (never committed).
- **Acceptance:** `python3 -m pytest e2e` shows no `BLOCKED_ENVIRONMENT` for that reason. The harness checks that the user can open the test DB, cannot open `city_recreation`, and is not root.

## H-1 — Delete an event's own images (cancellation)

- **Behavior:** remove every IMAGE row attached directly to one event (`event_id` set, `comment_id` null) and return the stored file names, so Java can delete the files after the transaction commits.
- **Relations:** `IMAGE.event_id → EVENT.event_id`. There is no ON DELETE CASCADE, so these rows block deleting the EVENT.
- **Inputs:** `event_id`. **Outputs:** the deleted rows' `file_path` values (a read before the delete is fine).
- **Transaction:** inside `ReservationServlet.deleteEventOf`, before `MyEventsServlet.DELETE_OWN_EVENT_SQL`, in the same connection and transaction as the reservation cancel.
- **Today:** cancelling an event that has event images is refused with 409 and rolled back (`ReservationServlet.java`, `deleteEventOf`). Comment images are already removed with the existing `AdminConsoleServlet.DELETE_COMMENT_IMAGES_SQL`.
- **Acceptance:** `test_cancel_with_event_images` cancels an event with 2 event images and 1 comment image. Afterward the event, comments, participants and image rows are gone, the files are deleted, and the slot is AVAILABLE.

## H-14 — Image rows: insert, list, count, delete

- **Insert:** one IMAGE row for either an event or a comment (never both; this is the schema's `chk_image_association` XOR). Fields: uploader `user_id`, `file_path` (the random name from `ImageStore.save`), `image_type` (`image/jpeg`, `image/png` or `image/webp`) and `img_size` in bytes. Return the new `image_id`.
- **List:** the images of one event, or of one comment: image_id, file_path, image_type, img_size, user_id.
- **Count:** the number of images on one event, and on one comment (Java enforces 5 per event, 3 per comment).
- **Delete:** one image by `image_id`. The uploader may delete their own; admins may delete any (moderation).
- **Transaction:** count, then insert, in one transaction, so two uploads cannot both pass the limit. If the insert fails, Java deletes the file (`ImageStore.delete`).
- **Where:** `ImageServlet` (currently answers 501 BLOCKED_SQL after its sign-in, role and visibility checks).
- **Acceptance:** upload JPEG/PNG/WebP up to 5 MB. A 6th event image or a 4th comment image is refused. A renamed .exe is refused (415). A private event's images are 404 for strangers. An admin can delete any image.

## H-4 — Store or change a user's phone after registration

- **Behavior:** update `USER.phone_num` for the signed-in user.
- **Why:** reservation onboarding needs a phone on file. Accounts registered without one currently get 409 from `/api/account/upgrade/start` (`AccountServlet`). Seeded phones such as `555-0001` are not valid U.S. numbers, so seeded general users cannot upgrade either.
- **Inputs:** user_id and phone (Java already validates the U.S. format with `AccountServlet.isUsPhone`). **Output:** rows updated.
- **Acceptance:** a user registered without a phone adds one on Profile, then completes the upgrade.

## H-15 — Cities: create, rename, deactivate (FR-28)
- Insert a CITY (name, state); update its name/state; mark it inactive if the team adds an active flag (that is a **schema change and needs team approval**; otherwise rename only).
- Acceptance: the admin console lists the city after reload; FR-1/FR-6 city filters include it.

## H-16 — Facility update and deactivate (FR-28)
- Update a FACILITY's name, address, latitude and longitude; set `is_active` false (and true again).
- Acceptance: deactivated facilities disappear from FR-5, search and the map, and come back when reactivated.

## H-17 — Space reactivate (FR-28)
- Set `SPACE.is_active` back to true. Deactivate already exists as `AdminConsoleServlet` `deactivate_space`.

## H-18 — Admin deletes an event (FR-32)
- Same cleanup as H-1 plus comments and participants. The Java order is already in `ReservationServlet.deleteEventOf`; the admin version would skip the reservation cancel.

## H-19 — Read the system log (FR-32 viewer; lower priority)
- List `SYSTEM_LOG` rows, newest first, with optional filters by action and user. Columns: log_id, user_id, action, details, created_at.
- Acceptance: LOGIN, LOGIN_FAILED, LOGIN_2FA, BOOKING_*, ROLE_UPGRADE, EVENT_INVITE and admin changes are visible to admins only.

## H-20 — Tell "held" from "reserved" in availability (FR-3)
- FR-3 (`FunctionalRequirementServlet.SQL_FR3`) reports OCCUPIED both when a confirmed reservation exists and when an unexpired `SLOT_LOCK` exists. Otherwise it reports `TIME_SLOT.status`, which can be AVAILABLE, RESERVED, OPEN_PLAY or CLOSED. So users cannot tell a five-minute hold from a booking. It also returns past slots, which the pages and the search endpoint now hide in Java.
- Behavior wanted (optional, from the DB design's slot states): HELD for an unexpired lock with no confirmed reservation, and RESERVED for a confirmed reservation.
- Acceptance: while user A holds slot S, user B sees S as HELD. After A confirms, B sees RESERVED. Neither state shows a Reserve button.

## H-11 — Seed data corrections (fresh-init quality)
Not new features. These are human corrections to rows the H-21 review will touch anyway:
- `SLOT_LOCK` seed rows expired on 2026-09-30, so they never block anything. They are valid rows but show nothing in a demo.
- The `IMAGE` seed rows point to `/images/events/*` and `/images/comments/*`, files that do not exist. Rows by users 1, 5 and 10 (general users) contradict "reservation users upload". Events 1, 2, 5 and 6 have event-level images, so cancelling their reservations is refused until H-1.
- The billing stubs `visa-4242`, `mc-5555` and `amex-3782` are lowercase. The new billing form expects `VISA-4242`. Existing rows still pass eligibility, which only checks the value is non-empty.
- `ROLE` (3 rows) and `SLOT_LOCK` (4 rows) have fewer than 10 rows. That is expected for a lookup table and a transient table. The other 13 of 15 tables have 10 or more seeded rows, so "at least 10 tables with at least 10 tuples" holds. **No invented rows were added.**

## Decisions needed (not SQL)
| ID | Question | Current behavior |
|---|---|---|
| Q-2 | Can PAY_TO_PLAY spaces be reserved? | Unchanged: they are bookable like RESERVATION_ONLY. OPEN_PLAY is refused. |
| Q-6 | Can admins book? | Yes (an admin passes `hasReservationRole`); eligibility rules still apply |
| Q-7 | What happens to future reservations when a user is demoted? | They stay; the user cannot make or move bookings |
| Q-8 | "Comments when enabled": per-event flag? | Needs a new column (schema change) plus human SQL; not built |
