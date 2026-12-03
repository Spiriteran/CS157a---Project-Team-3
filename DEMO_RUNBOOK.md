# Demo runbook: 12 minutes + 2 minutes Q&A (2026-12-03, 3 PM)

Companion to `DEMO_WALKTHROUGH.md`. Accounts are in the private file `~/cs157a-evidence/DEMO_ACCOUNTS_PRIVATE.md`, outside the repo.

## 0. Status going in

17 FRs fully PASS, 14 PARTIAL, FR-27 images not implemented, 0 FAIL. Details in §7.

## 1. Start, stop, URLs

```bash
~/cs157a-tomcat-dev/run.sh start
```

```bash
~/cs157a-tomcat-dev/run.sh stop
```

```bash
curl -s http://localhost:8080/spaces-navigator/api/health/db
```

* The health check must show `"catalog":"city_recreation"`.
* App: **http://localhost:8080/spaces-navigator/** (index). Explore: `explore.html`. Events: `events`. Admin: `admin.html`.
* Tomcat 11 is under `/opt/homebrew/opt/tomcat/libexec`. The plain `catalina` command is Tomcat 9; do not use it.
* Rebuild only if code changes:

  ```bash
  mvn -q -DskipTests package
  ```

  ```bash
  cp target/spaces-navigator.war ~/cs157a-tomcat-dev/webapps/
  ```

**Workbench:** connection `localhost:3306`, schema `city_recreation`. The DB user and password are in `~/cs157a-tomcat-dev/bin/setenv.sh`; never show that file on screen.

**Independent users:** use one normal Chrome window plus one Incognito window, or two Chrome profiles. Each has its own session cookie, so you can be admin in one and user2 in the other.

**Simulated codes:** e-mail verification and 2FA codes are shown on the page ("Demo code …") and pre-filled. Nothing is sent.

## 2. Demo data you can rely on (clean seed, verified 13:29)

**Bookable now** (future, AVAILABLE, no booking, no live hold), for user2 or manager1:

| Space | Slot id | Time |
|---|---|---|
| Fremont Court 1 (space 11) | 14 | Dec 9 10:00 |
| Fremont Court 1 (space 11) | 15 | Dec 10 10:00 |
| Indoor Court A (space 1) | 2 | Dec 9 09:00 |
| Indoor Court A (space 1) | 13 | Dec 11 14:00 |
| Tennis Court 1 (space 5) | 5 | Dec 10 15:00 |
| Lap Pool Lane 1 (space 10) | 10 | Dec 11 06:00 |

The seed slots are fixed to Dec 9–11 and expire after Dec 11.

**Not bookable, for negative examples:**

| Example | Why |
|---|---|
| Indoor Court A slot 11 (Nov 25) | in the past |
| Indoor Court A slot 12 (Dec 10 12:00) | CLOSED |
| Field 2, Volleyball Sand 1, Pickleball 1, Vasona Field 1 | OPEN_PLAY: walk-in only, booking refused |

**Events:**

| Event | Id | Booking | Details |
|---|---|---|---|
| Morning 5v5 Basketball | 1 | reservation 1 | 3 RSVPs, 3 comments |
| Youth Soccer Scrimmage | 2 | | public |
| Pickleball Tournament | 5 | | public |
| Little League Match | 6 | | public |
| Corporate Retreat | 3 | host mod1 | **private** |
| Dance Rehearsal | 4 | host **manager1** | **private**; use it for the invitation demo |

* Events 7–10 sit on CANCELLED reservations and are correctly not shown.
* Public events 1, 2, 5 and 6 have image rows, so **cancelling their reservations is refused** (known limitation H-1). Cancel only a reservation you create during the demo.

**Empty map city:** Campbell (or Santa Clara for the search filter).

## 3. Timed script (12:00)

Handoffs follow real coding history (`DEMO_WALKTHROUGH.md` §G). Each person explains only code they wrote. Adjust the names if the team splits differently.

| Time | Who | Action (exact clicks) | Expected result | Workbench / source on screen |
|---|---|---|---|---|
| 0:00–1:00 | Bradley | Title, problem, four roles. Show the ERD next to Workbench's 15 tables | — | ERD image; Workbench navigator |
| 1:00–2:30 | Bradley | Guest: Explore → type "court" → Search; click "Indoor Court A" (details modal); "Check availability" | 3 courts; details; future slots only | `SpaceSearchServlet.java`, `FunctionalRequirementServlet.java` FR-2/FR-3 |
| 2:30–4:00 | **Rishil** | Explore map: All locations → markers with counts → click the Central Park Gym marker → popup shows "2 open times" and event links → choose Fremont → choose Campbell | popups; Fremont shows 1 space; Campbell says "No mapped spaces" | `explore.html` map code (his commits), FR-6 query |
| 4:00–5:00 | **Andrew** | Register a new account (demo code pre-filled) → sign out → sign in | new user is GENERAL_USER | Workbench USER: new row, `role_id` 1, `email_verified` 1. His sign-in and create-account pages (`7e780b3`) and e-mail verification (`e51b9ed`); the backend `AuthServlet` was integrated by Bradley (`9c1fc77`) |
| 5:00–5:45 | Andrew | Discussions page (read), then Events: user1 posts a comment, then deletes it | comment appears, then disappears | Workbench COMMENT before/after |
| 5:45–8:15 | Bradley | Incognito: sign in **user2** → Reservations → Fremont Court 1, Dec 9 10:00 → **Hold** → show Workbench SLOT_LOCK → **Confirm** → show RESERVATION + SLOT_LOCK → **Move** to Dec 10 10:00 → **Cancel** | hold row, then CONFIRMED row, slot_id changes, status CANCELLED (row kept) | `ReservationServlet.java` `requireBookableSlot` (FOR UPDATE), `confirmHeldSlot`, `cancelAndFree` |
| 8:15–9:15 | Bradley | Two windows try to Hold the same slot: one wins, the other gets "no longer available" | concurrency shown | explain the row lock + UNIQUE `active_slot_id` |
| 9:15–10:30 | **Andrew** (admin servlet is his origin) | admin1 → Admin: add a slot to Indoor Court A (tomorrow, 1 h) → change slot 13 to CLOSED → change user1's role in Users | new TIME_SLOT row; status update; USER.role_id change | Workbench TIME_SLOT, USER, SYSTEM_LOG (newest rows). `AdminServlet` |
| 10:30–11:30 | Bradley | manager1 → My Events → Dance Rehearsal → invite user1 by e-mail → user1's window: Events shows "Private events you are invited to" → RSVP Going | EVENT_PARTICIPANT row INVITED → GOING | Workbench EVENT_PARTICIPANT |
| 11:30–12:00 | all | Wrap up: what is still open (human SQL rewrite, images, demotion cleanup, JSP migration) | — | — |

**Before you start:**
* Tomcat running, health check OK.
* Workbench connected, with tabs open for USER, TIME_SLOT, SLOT_LOCK, RESERVATION, COMMENT, EVENT_PARTICIPANT and SYSTEM_LOG.
* Two browser windows.

## 4. Fallbacks

| If… | Do |
|---|---|
| The map tiles don't load (no internet) | The page falls back to a built-in static map automatically. Say so, and use the space directory under it |
| Hold says "no longer available" | Another hold is live (5 min). Pick another slot from §2 |
| Cancel says the event has images | You picked a seed reservation; cancel the one you just created |
| Login asks for a 2FA code | It is shown and pre-filled; click Verify |
| The app is down | `~/cs157a-tomcat-dev/run.sh stop`, then `~/cs157a-tomcat-dev/run.sh start`, wait 10 s, then the health check |
| Data got messy during rehearsal | Ask before restoring. Restore procedure: `audit/handoff/RESTORE_PROCEDURE.md`, using the clean backup `~/cs157a-backups/city_recreation_20261203_132951_pre_demo_e2e.sql` |

## 5. Q&A preparation (2 minutes)

* **How do you stop two people booking the same slot?** `SELECT … FOR UPDATE` on the TIME_SLOT row inside a READ COMMITTED transaction (`ReservationServlet.java:82`). The second booker waits, then sees the first one's CONFIRMED row. Two schema backstops: UNIQUE `SLOT_LOCK.slot_id`, and UNIQUE on the generated column `active_slot_id`.
* **Why keep cancelled reservations?** History and auditing. The generated `active_slot_id` is NULL for CANCELLED rows, so a slot can have many cancelled rows and at most one confirmed.
* **Is it BCNF?** Every non-trivial FD has a candidate key on the left: surrogate keys, plus `email`, `slot_id` in SLOT_LOCK, `reservation_id` in EVENT and the slot triple.
* **Where's the 3-tier split?**
  * the browser renders;
  * servlets and the service class decide and validate;
  * MySQL stores, reached only by JDBC PreparedStatements.
  * The JSP pages (Events, Home, Discussions) are rendered on the server.
* **Is it REST?** Partly, still. Twelve HTML pages call JSON servlets. Three pages are migrated to JSP + forms, and the rest is planned. Be honest.
* **How are passwords stored?** PBKDF2 with a salt (`util/PasswordUtil.java`).
* **How do you stop SQL injection?** Every query uses `?` placeholders through PreparedStatement.
* **How is a private event protected?** `EventAccess.of`: host, admin or an invited participant only. Everyone else gets 404.
* **Who wrote the SQL?** Answer only for yourself. The team's human rewrite of the agent-assisted statements is assigned (`audit/HUMAN_SQL_ASSIGNMENT.md`) and not yet integrated.

## 6. Known limitations (say them if asked; don't demo them)

* **Images (FR-27):** the upload/list/delete metadata statements are missing; the route answers 501.
* **Phone change after registration (FR-11b):** blocked on statement N-02.
* **Demotion cleanup (FR-31 d–h):** cancelling a demoted user's bookings needs DEM-01/02 and the locking R-02.
* **Admin:** city management, facility edit/reactivate, space reactivate, admin event delete and the log viewer need N-07..N-11.
* **Paid-access model P1:** approved but not built (PAY-01/02).
* **Cancelling a reservation whose event has images:** refused (N-01).
* **Seed coordinates:** several facilities outside San Jose have San Jose coordinates (SD-11).
* **Two admins demoting each other at the same instant** could leave no admin. There is no transaction guard yet; it needs R-02 locking.
* **JSON routes** have no CSRF token.

## 7. FR status (full headed run)

Run: `e2e/results/runs/20261203_133002_5c8d22a_191a04e256f9.json`.

* **Build:** `-m full`, headed Chrome, against the deployed WAR sha256 `191a04e256f92d0b…` (git `5c8d22a` plus the staged c1f4a17 merge).
* **Database:** `city_recreation`, after a verified backup.
* **Result:** **100 PASS, 0 FAIL, 32 BLOCKED/PENDING.** The database was then restored; a post-restore dump is identical to the backup, and the read-only suite passes 47/47.

| FR | Status | Not done (why) |
|---|---|---|
| 01 Search | PARTIAL | entry-fee and booking filters (P1 not built: PAY-01/02) |
| 02 Details | PARTIAL | fee details (P1) |
| 03 Availability | PARTIAL | walk-in label under P1 |
| 04 Public events | PASS | |
| 05 Access modes | PARTIAL | P1 combinations |
| 06 Map | PARTIAL | map fee filters (P1) |
| 07 Privacy | PARTIAL | private-event images (images missing) |
| 08 Register | PASS | |
| 09 Login/logout | PASS | |
| 10 Upgrade | PASS | |
| 11 Profile | PARTIAL | phone change (N-02) |
| 12 Preferences | PASS | |
| 13 Favorites | PASS | |
| 14 RSVP | PASS | |
| 15 Comments | PASS | |
| 16 Delete comment | PASS | |
| 17 Booking gate | PASS | |
| 18 Eligibility | PASS | |
| 19 Billing | PASS | |
| 20 Hold | PASS | |
| 21 No double booking | PASS | |
| 22 Confirm | PARTIAL | confirm shows booking fee (P1) |
| 23 History | PASS | |
| 24 Reschedule | PARTIAL | "started reservation cannot move": no started-reservation seed row (FX-01), so BLOCKED_ENVIRONMENT |
| 25 Cancel | PARTIAL | cancel when the event has images (N-01) |
| 26 Events/invites | PASS | |
| 27 Images | **not implemented** | upload, list, retrieve and delete need N-03..N-06/N-13. The passing 27-a and 27-c only prove the route is gated and file checks work; **they are not the feature** |
| 28 Admin catalog | PARTIAL | cities, facility edit, space reactivate, fee fields (N-07..N-09, P1) |
| 29 Slots | PARTIAL | concurrent overlapping creates (A-08) |
| 30 Admin cancel | PASS | |
| 31 Roles | PARTIAL | demotion cleanup and race (DEM-01/02, R-02 rev 2) |
| 32 Moderation/log | PARTIAL | log viewer, admin event delete, log check (N-10, N-11) |

Totals: 17 PASS, 14 PARTIAL, FR-27 not implemented (shown as PARTIAL in `audit/TEST_MANIFEST.md`).
