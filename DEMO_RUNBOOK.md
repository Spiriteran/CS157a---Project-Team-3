# Demo runbook: 12 minutes + 2 minutes Q&A (2026-12-03, 3 PM)

Companion to `DEMO_WALKTHROUGH.md`. Accounts are in the private file `~/cs157a-evidence/DEMO_ACCOUNTS_PRIVATE.md`, outside the repo.

## 0. Status going in (updated 14:21)

21 FRs fully PASS, 10 PARTIAL, FR-27 image upload not implemented, 0 app failures. Details in §7; the new features are in §0a.

## 0a. Candidate build with team SQL (round 4)

**What changed.** The deployed WAR `0d258e88 (branch `candidate-sql-r4`, commit `40e8c4d`)` adds 15 team-supplied statements (13 from round 4 plus A-08 and E-01i), copied verbatim from `audit/answers/SQL_R4_SUPPLIED_20261203.sql`. Authorship confirmation is still pending for each one (see §5, "Who wrote the SQL?").

| Feature | FR | Team statements | Where |
|---|---|---|---|
| System log viewer: filter by action prefix, user and limit | FR32-c/d | N-11 | Admin → "System log" (`admin/log`) |
| Cities: add, rename, deactivate, reactivate | FR28-b | N-07a, N-07b, N-07c, N-07d | Admin → "Cities, facilities & spaces" (`admin/locations`) |
| Facility edit, deactivate, reactivate | FR28-e | N-08a, N-08b | same page |
| Space reactivate | FR28-f | N-09 | same page |
| Phone change with a code sent to the new number | FR11-b | N-02 | Profile → "Change phone number" |
| Cancelling a reservation whose event has images | FR25-c | N-04a, N-04b, N-01 | Reservations → Cancel; Admin → Cancel |
| Admin deletes an event; the reservation stays CONFIRMED | FR32-e | N-10 (+ N-04a/b, N-01) | Admin → Events → "Delete event" |
| Admin slot creation locks the space, so overlapping creates at the same moment don't both get in | FR29-d | A-08 | Admin → "Add time slot" |
| Inviting someone who already answered keeps their answer | FR26 / FR14 | E-01i | My Events → Invite |

**Limits (say them if asked):**

* **Deactivating a city** changes only the city's flag; guest pages don't yet hide that city's spaces. That needs B-04 rev 2 / R-03 rev 2 (PAY-00).
* **Deactivating a facility** hides it from the map and stops all booking there. The search list still shows its spaces, with "No open times": the FR-5 statement doesn't check the facility flag (bug B-27; a person must revise that statement).
* **Image upload (FR-27)** is still not built (the route answers 501), and the cap check N-05a/b is pending verification.
* **R-02 rev 2 and R-08a** arrived at 14:06 and are accepted, but **not integrated**. They change the lock order of every booking, and their race tests (M-ADM-2, M-HOLD-1/2) can't be run before the demo. So the two-admin demotion race and the replaced-hold case are **still open**, and so is demotion cleanup (DEM-01/02).
* **A-08 race test:** M-SLOT-1 passed 5 rounds. That is evidence, not proof: an unprotected race can also pass by timing.

**Deployment and rollback:** see §1a.

## 1a. Which build is running, and rollback

* **Demo URL:** http://localhost:8080/spaces-navigator/ (database `city_recreation`), running **WAR `0d258e88` (with the team SQL) since 14:21**.
* **Candidate test copy:** http://localhost:8081/spaces-navigator/ (disposable database `city_recreation_cand`). It's for rehearsal only and holds test data. Stop it with:

  ```bash
  CATALINA_BASE=~/cs157a-tomcat-cand /opt/homebrew/opt/tomcat/libexec/bin/catalina.sh stop
  ```

* **Rollback to the 13:30 demo build** (WAR `191a04e2`, no team SQL). The database is not touched:

  ```bash
  ~/cs157a-tomcat-dev/run.sh stop
  ```

  ```bash
  rm -rf ~/cs157a-tomcat-dev/webapps/spaces-navigator && cp ~/cs157a-evidence/wars/spaces-navigator_191a04e2.war ~/cs157a-tomcat-dev/webapps/spaces-navigator.war
  ```

  ```bash
  ~/cs157a-tomcat-dev/run.sh start
  ```

  Then run the health check. Both builds use the same schema, so rolling back needs no database change. Rows created with the new features (cities, log entries, phone numbers) simply stay in the database.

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
* Public events 1, 2, 5 and 6 have image rows. Since WAR 0d258e88 cancelling their reservations works (images removed with the event), but cancel only a reservation you create during the demo so the seed events stay intact.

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
| Admin "Delete event" or cancel on a seed event | Works now (images are removed too), but it permanently removes a seed event. Prefer one you created live |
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

* **Images (FR-27):** the statements have arrived, but upload/list/view are not built yet (the route answers 501). Deleting the images of a cancelled or deleted event does work.
* **Demotion cleanup (FR-31 d–h):** cancelling a demoted user's bookings needs DEM-01/02 and the locking R-02.
* **City deactivation** doesn't yet hide that city's spaces from guests. **Facility deactivation** hides it from the map and from booking, but not from the search list (B-27).
* **Paid-access model P1:** approved but not built (PAY-01/02).
* **Seed coordinates:** several facilities outside San Jose have San Jose coordinates (SD-11).
* **Two admins demoting each other at the same instant** could leave no admin. There is no transaction guard yet; it needs R-02 locking.
* **JSON routes** have no CSRF token.

## 7. FR status (full headed run; updated 14:21 for the deployed WAR 0d258e88)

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
| 11 Profile | PASS | phone change with a code (N-02) added 14:00 |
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
| 25 Cancel | PASS | cancel with images (N-04a/b, N-01) added 14:02 |
| 26 Events/invites | PASS | |
| 27 Images | **not implemented** | the statements arrived at 13:40, but upload, list and view are not built yet. Removing an event's images on cancel or delete works. The passing 27-a and 27-c only prove the route is gated and file checks work; **they are not the feature** |
| 28 Admin catalog | PARTIAL | cities, facility edit, space reactivate now pass (N-07..N-09); fee fields (28-d) wait for PAY-01 |
| 29 Slots | PASS | concurrent overlapping creates: M-SLOT-1 passes with A-08 (evidence, not proof) |
| 30 Admin cancel | PASS | |
| 31 Roles | PARTIAL | demotion cleanup and race (DEM-01/02, R-02 rev 2) |
| 32 Moderation/log | PASS | log viewer (N-11), logging check, admin event delete (N-10) added 13:58–14:03 |

Totals at 13:30 (WAR 191a04e2): 17 PASS, 14 PARTIAL.

**14:21 candidate (deployed):**

* **Full headed run** on the disposable copy: `~/cs157a-candidate/e2e/results/runs/20261203_140351_ddc2556_b62358aa6ce3.json` (WAR b62358aa) → **106 passed, 1 failed, 24 skipped**. The failure, `test_fremont_map_marker`, was caused by the new facility-edit test moving the Fremont facility. The test was fixed and the Fremont check rerun.
* **Targeted run on the deployed WAR 0d258e88** → **11 passed**: admin tests, M-SLOT-1, invite, Fremont map, cancel with images, phone change.
* **Read-only suite on 8080** → 47 passed.
* **Totals:** FR 11, 25, 29 and 32 move to PASS: **21 PASS, 10 PARTIAL**, FR-27 not implemented. FR-28 is still PARTIAL (fees).
