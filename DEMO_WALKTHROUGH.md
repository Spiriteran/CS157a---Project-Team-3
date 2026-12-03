# Demo walkthrough: City Recreational Spaces Navigator (Team 3)

For rehearsal. Everything here is read from the current code and the demo database as of 2026-12-03 13:30.

* **Code:** `bradley-dev`, last commit `5c8d22a`, plus Rishil's `c1f4a17` map merge, which is staged but not committed.
* **Deployed WAR:** sha256 `0d258e88…` (since 14:21; rollback build `191a04e2…`).

File references are `path:line`.

> **Two facts to keep straight when you talk:**
> 1. **No independently human-written SQL is integrated yet.** The statements in the app were written before or during the agent-assisted work. The provenance tool (`audit/tools/sql_provenance.py`) classifies 52 occurrences as GENERATED and 174 as UNESTABLISHED. The human SQL homework (`audit/HUMAN_SQL_ASSIGNMENT.md`) is still open. Speak only to statements you personally wrote.
> 2. **The architecture is only partly JSP.** Three pages are server-rendered with JSP and form POSTs: `/discussions`, `/events` and `/home`. The others are static HTML pages that call servlets with `fetch` and get JSON back. The instructor's slides say "not allowed to use Spring Boot & REST API". The migration plan is `audit/ROUTE_MIGRATION_PLAN.md`.

---

## A. Project overview

**Problem.** Residents of Santa Clara County cities need one place to:
* find a recreational space (court, field, pool);
* see when it can be used;
* book it without double-booking;
* organize events around a booking.

**Users and the four access levels**

| Level | How you get it | Can do |
|---|---|---|
| Guest | not signed in | search and filter spaces, map, space details, availability, public events and discussions (read only) |
| GENERAL_USER | register + verify e-mail | the above, plus RSVP, comment and delete own comments, favorites, preferences, profile; request an upgrade |
| RESERVATION_USER | upgrade: phone 2FA code + billing placeholder | the above, plus hold, confirm, list, move and cancel reservations; create, edit and delete own events; invite to private events |
| ADMIN | role set by another admin | the above, plus the admin console: facilities, spaces, slots and slot status, cancel any reservation, delete comments, change roles |

The role is re-read from the database on every request (`controller/Authz.java:24` `currentUser`). A demotion therefore takes effect on the user's next click.

## B. Architecture

**Technologies (actual):**
* Java 17+ (the machine runs OpenJDK 22);
* Jakarta Servlet 6.1 on **Tomcat 11.0.29**;
* JSP + Jakarta Tags (JSTL) 3.0;
* MySQL 8 through **MySQL Connector/J 8.4.0** (JDBC);
* Gson 2.10.1 for the JSON routes;
* Maven WAR build (`pom.xml`);
* Leaflet for the map.

```
src/main/java/com/cityrecreation/
  controller/   servlets (one per page area / route) + helpers (Authz, EventAccess, PageSupport, ImageStore)
  service/      GeneralUserService interface, JdbcGeneralUserService (JDBC), ServiceRegistry (wires the JDBC one)
  model/        User, Comment, EventParticipant, FavoriteSpace, Preference
  util/         DatabaseUtil (JDBC connection from env vars), PasswordUtil (PBKDF2 hashing)
src/main/webapp/
  WEB-INF/jsp/  discussions.jsp, events.jsp, home.jsp      (only reachable through their servlet)
  WEB-INF/jspf/ header.jspf, event-card.jsp
  *.html, js/, css/                                         (pages not yet migrated)
schema.sql, workbench_setup.sql                             (DDL + seed), constraint_tests.sql, functional_requirements.sql
e2e/                                                        Playwright + pytest acceptance suite
```

**The three tiers (matches the 3-Tier slides' "Web client → web server → database server"):**
1. **Presentation:**
   * the browser;
   * JSP pages, which render HTML on the server with `c:out` escaping and no scriptlets;
   * the not-yet-migrated HTML/JS pages.
2. **Logic:** servlets on Tomcat (`controller/*`) and the service layer (`service/JdbcGeneralUserService.java`). They:
   * check the session and role;
   * validate input;
   * run transactions.
3. **Data:** MySQL `city_recreation`, reached only through JDBC `PreparedStatement`s with `?` parameters (`util/DatabaseUtil.java:43` `getConnection`).

**A GET, server-rendered (e.g. `/events`):**

```
browser GET /events
  → EventPageServlet.doGet (controller/EventPageServlet.java:42)
  → FR-4 query via FunctionalRequirementServlet.runQuery (:196)
    + EventServlet.participants / comments (JDBC)
  → request attributes
  → PageSupport.render (controller/PageSupport.java:33)
  → forward to WEB-INF/jsp/events.jsp
  → HTML
```

**A POST, server-rendered (e.g. RSVP):**

```
<form method=post action=events> with hidden csrfToken
  → EventPageServlet.doPost (:110)
  → signed in?
  → PageSupport.csrfValid (:68)
  → EventAccess.of (may this user see the event?)
  → EventServlet.rsvp
  → PageSupport.redirect (Post/Redirect/Get, flash message)
  → browser GETs /events again
```

**A JSON route (not yet migrated, e.g. booking):**

```
reservations.html JS fetch POST api/booking {action:"lock"}
  → BookingServlet.doPost (controller/BookingServlet.java:44)
  → inTransaction (:137)
  → ReservationServlet rules
  → JSON reply
```

**Sessions:**
* `AuthServlet.establishSession` (`controller/AuthServlet.java:339`) calls `req.changeSessionId()` at every sign-in, which prevents session fixation.
* It stores `userId`, `email` and `role`.
* Sign-out invalidates the session (`:301`).

**Passwords:** PBKDF2 with a random salt (`util/PasswordUtil.java:30` `hashPassword`, `:46` `passwordMatches`).

**CSRF:**
* The JSP forms carry a per-session token, checked in constant time (`PageSupport.java:57-74`).
* The JSON routes have **no CSRF token**. They take JSON bodies only, which is a weaker protection. Say so if asked.

**Authorization:**
* `Authz.isAdmin` / `hasReservationRole` (`controller/Authz.java:37`, `:42`);
* private events through `EventAccess.of` (`controller/EventAccess.java:23`). An event you may not see answers 404, not 403, so its existence is not revealed.

**Validation:**
* server-side in each servlet (phone, billing, preferences, slot times, comment length 1–2000);
* the database CHECK, UNIQUE and FK constraints are the last line.

**Against the instructor's restriction:**
* **Satisfies:** a 3-tier split, JSP views without scriptlets, JDBC, no Spring Boot.
* **Does not yet satisfy:** 12 HTML pages still use `fetch` + JSON (a REST-style API). Be upfront: "We are migrating page by page. Discussions, Events and Home are done."

## C. Database design (15 relations, `schema.sql`)

Every FK has no ON DELETE clause, so it is **RESTRICT**: children must be deleted first. The design document says CASCADE in places; the DDL does not.

| Relation | PK | FKs | Key constraints |
|---|---|---|---|
| CITY(city_id, name, state, is_active) | city_id | — | |
| FACILITY(facility_id, city_id, name, address, latitude, longitude, is_active) | facility_id | city_id→CITY | |
| SPACE(space_id, facility_id, name, space_type, access_mode, price, is_active) | space_id | facility_id→FACILITY | CHECK access_mode ∈ {OPEN_PLAY, PAY_TO_PLAY, RESERVATION_ONLY} |
| TIME_SLOT(slot_id, space_id, start_time, end_time, status) | slot_id | space_id→SPACE | CHECK end>start; CHECK status ∈ {AVAILABLE, RESERVED, OPEN_PLAY, CLOSED}; UNIQUE(space_id,start_time,end_time) |
| ROLE(role_id, role_name) | role_id | — | UNIQUE, CHECK on the 3 names |
| USER(user_id, role_id, email, password_hash, phone_num, email_verified, twofa_enabled, billing_address, payment_method_stub) | user_id | role_id→ROLE | UNIQUE email |
| PREFERENCE(user_id, default_city_id, default_sport, map_radius, notify_pref, calendar_view) | user_id (= FK) | user_id→USER, default_city_id→CITY | 1:0..1 with USER |
| SLOT_LOCK(lock_id, user_id, slot_id, created_at, expires_at) | lock_id | user_id, slot_id | **UNIQUE slot_id**: at most one hold row per slot |
| RESERVATION(reservation_id, user_id, slot_id, status, active_slot_id, created_at) | reservation_id | user_id, slot_id | CHECK status ∈ {CONFIRMED, CANCELLED}; **active_slot_id** stored generated column (= slot_id when CONFIRMED, else NULL) with **UNIQUE**, so at most one CONFIRMED per slot while CANCELLED history is unlimited |
| EVENT(event_id, reservation_id, title, description, visibility) | event_id | reservation_id→RESERVATION | **UNIQUE reservation_id** (1 event per booking); CHECK visibility ∈ {PUBLIC, PRIVATE} |
| EVENT_PARTICIPANT(user_id, event_id, joined_time, status) | (user_id, event_id) | both | CHECK status ∈ {GOING, MAYBE, DECLINED, INVITED} (M:N) |
| COMMENT(comment_id, event_id, user_id, body, created_time) | comment_id | event_id, user_id | |
| IMAGE(image_id, user_id, event_id, comment_id, file_path, image_type, img_size) | image_id | user_id, event_id, comment_id | CHECK **exactly one** of event_id / comment_id |
| SYSTEM_LOG(log_id, user_id, action, logged_at) | log_id | user_id (nullable) | |
| USER_FAVORITE(user_id, space_id, created_at) | (user_id, space_id) | both | M:N, no duplicates |

**Cardinalities:**
* City 1:N Facility 1:N Space 1:N TimeSlot.
* Role 1:N User.
* User 1:0..1 Preference.
* Slot 1:0..1 SlotLock.
* Slot 1:N Reservation, with ≤1 CONFIRMED.
* Reservation 1:0..1 Event.
* Event 1:N Comment.
* Event / Comment 1:N Image.
* User M:N Event (participants).
* User M:N Space (favorites).

**FDs and BCNF:**
* In every table the only non-trivial FDs are key → all attributes. Examples: `space_id → facility_id, name, …`; `(user_id, event_id) → status, joined_time`.
* The other determinants are candidate keys: `email` in USER, `slot_id` in SLOT_LOCK, `reservation_id` in EVENT, `(space_id, start_time, end_time)` in TIME_SLOT.
* So every determinant is a superkey, which is BCNF.
* `active_slot_id` is derived from `(slot_id, status)` of the same row. It is a generated column used only to enforce the rule, not stored independently.

**Booking concurrency.** This is the most likely deep question; the code is `controller/ReservationServlet.java`.

* `beginBooking` (`:54`): auto-commit off, READ COMMITTED.
* `requireBookableSlot` (`:82`) does `SELECT … FOR UPDATE` on the TIME_SLOT row, so a second booker of the same slot **waits** until the first commits. It then checks:
  * the slot is in the future, AVAILABLE, in an active space and facility;
  * there is no CONFIRMED reservation on it;
  * there is no other user's live hold.
* `holdSlot` (`:107`): deletes the caller's own or an expired hold, then inserts a SLOT_LOCK expiring in `HOLD_MINUTES = 5` (`:105`).
* `confirmHeldSlot` (`:119`):
  1. re-checks eligibility and the slot;
  2. requires the caller's live hold;
  3. inserts the RESERVATION as CONFIRMED;
  4. deletes the hold;
  5. logs to SYSTEM_LOG;
  6. then one commit.
* Two safety nets in the schema: UNIQUE `SLOT_LOCK.slot_id` and UNIQUE `active_slot_id`.

**Cancellation keeps history:**
* `cancelAndFree` (`:147`) locks the reservation (`FOR UPDATE`);
* deletes its event's comments, their images and the RSVPs, then the event (`deleteEventOf`, `:176`);
* sets the reservation **CANCELLED** (it is never deleted) and frees the slot.
* Everything is one transaction.

**Fees, now and planned:**
* Today there is one `price` and one `access_mode`. OPEN_PLAY is walk-in only, so booking is refused (`BookingServlet.java:173`).
* Approved P1 replaces them with independent entry fee, booking mode, booking fee, notes and link (`audit/PAY00_SPEC.md`). **Not implemented**: it is waiting for the team's PAY-01 SQL.

**Differences between the written ERD and the actual schema** (fix in the final report):
* the RESTRICT FKs (not CASCADE);
* `payment_method_stub` and `billing_address` on USER;
* `expires_at` on SLOT_LOCK;
* `state` on CITY;
* `active_slot_id`;
* the IMAGE XOR check;
* no description, hours or rules columns on SPACE.

## D. Feature-to-code map (FR-01 … FR-32)

"Statements" are the operation IDs from `audit/HUMAN_SQL_ASSIGNMENT.md`. All of them are currently GENERATED or UNESTABLISHED text; none is a verified human rewrite. Tests are in `e2e/`. The final status per FR is in `DEMO_RUNBOOK.md` §0.

| FR | User action | Page | Servlet · method | Statements / tables | Tests |
|---|---|---|---|---|---|
| 01 Search | name/city/type/date/"has open slots" | explore.html | `SpaceSearchServlet.doGet` (`SpaceSearchServlet.java:40`); open slots from `BookingServlet.querySlots` (`:182`) | FR-5 (UJ-23), FR-2 (UJ-20), B-04 · SPACE, FACILITY, CITY, TIME_SLOT, RESERVATION, SLOT_LOCK | test_readonly search tests |
| 02 Details | click a space | explore.html modal | `FunctionalRequirementServlet` fr=2 | UJ-20 · SPACE, FACILITY, CITY | FR02-a |
| 03 Availability | "Check availability" | availability.html | `/api/fr?fr=3` + booking slot list | UJ-21, B-04 · TIME_SLOT, RESERVATION | test_availability_page_hides_past_slots |
| 04 Public events | Events tab | **/events (JSP)** | `EventPageServlet.doGet` (`EventPageServlet.java:42`) | FR-4 (UJ-22) · EVENT, RESERVATION, TIME_SLOT, SPACE, FACILITY | test_public_events_listed |
| 05 Access modes | space tiles | explore.html | fr=5 | UJ-23 · SPACE | FR05-a..c |
| 06 Map | city dropdown, markers, popups | explore.html (map by Rishil) | fr=6 (`FunctionalRequirementServlet.java:162`), search route for open counts | UJ-24 · FACILITY, SPACE, CITY | test_map_* |
| 07 Privacy | private event as guest/stranger | /events, `/api/events/*` | `EventAccess.of` (`EventAccess.java:23`) | UJ-03, UJ-22, UJ-29, UJ-43 | test_guest_cannot_read_private_event_data |
| 08 Register | register.html | `AuthServlet.handleRegister` (`AuthServlet.java:170`) → `JdbcGeneralUserService.register` | UJ-37 · USER (always GENERAL_USER) | FR08-a/b |
| 09 Login/logout | login.html | `handleLogin` (`:116`), `handleVerifyTwoFactor` (`:272`), `handleLogout` (`:301`) | UJ-36, A-07 · USER, SYSTEM_LOG | FR09-* |
| 10 Upgrade | profile.html "Upgrade" | `AccountServlet.start` (`AccountServlet.java:98`), `verify` | A-06 + R-01 + A-07 in **one transaction** · USER, SYSTEM_LOG | FR10-* |
| 11 Profile/phone | profile.html | `UserServlet` /me; phone change **blocked** (`AccountServlet.java:106-111` answers 409) | U-01; N-02 missing | FR11-b BLOCKED |
| 12 Preferences | profile.html | `UserServlet.doPost` /preferences; `preferenceProblem` (`UserServlet.java:209`) | UJ-34 · PREFERENCE | FR12-* |
| 13 Favorites | ☆ on Explore, favorites.html | `UserServlet` /favorites | U-03, UJ-33, UJ-35 · USER_FAVORITE | FR13-* |
| 14 RSVP | Going/Maybe/Not going | **/events form** | `EventServlet.rsvp` | E-01, UJ-18 · EVENT_PARTICIPANT | test_rsvp_* |
| 15 Comment | Post | **/events form** | `EventServlet.postComment` | E-02 · COMMENT | FR15-* |
| 16 Delete comment | Delete (own) | **/events form** | `EventServlet.deleteComment` | E-03, E-04 · IMAGE, COMMENT | FR16-* |
| 17–18 Booking gate | booking as general / ineligible user | reservations.html | `ReservationServlet.requireEligible` (`ReservationServlet.java:60`) | R-02 · USER, ROLE | FR17/18 |
| 19 Billing | profile billing form | `AccountServlet.billing` (`:200`), `billingProblem` (`:57`) | R-01 · USER | FR19 |
| 20 Hold | "Hold" | reservations.html | `BookingServlet.lock` (`:70`) → `holdSlot` | R-03..R-07 · SLOT_LOCK | FR20 |
| 21 No double booking | two users, one slot | — | `requireBookableSlot` FOR UPDATE | R-03..R-05 | test_j03_two_users_race_one_slot |
| 22 Confirm | "Confirm" | reservations.html | `BookingServlet.confirm` (`:80`) → `confirmHeldSlot` | B-01, R-08, UJ-30, R-09, A-07 · RESERVATION, SLOT_LOCK, SYSTEM_LOG | FR22 |
| 23 History | My reservations | reservations.html | `BookingServlet` GET → `queryReservations` (`:187`) | UJ-15 | FR23 |
| 24 Reschedule | Move (space/date/time) | reservations.html | `BookingServlet.update` (`:96`) | B-02, B-03, R-09 · RESERVATION | FR24 (c BLOCKED: no started-reservation seed) |
| 25 Cancel | Cancel | reservations.html | `BookingServlet.cancel` (`:117`) → `cancelAndFree` | R-11, UJ-31, R-10 · RESERVATION, EVENT, COMMENT, EVENT_PARTICIPANT | FR25 (images handled since 0d258e88) |
| 26 Events/invites | my-events.html | `MyEventsServlet.create/update/delete` (`MyEventsServlet.java:53-64`); invite `EventServlet.handleInvite` | UJ-26..28, E-01 · EVENT, EVENT_PARTICIPANT | FR26 |
| 27 Images | — | `ImageServlet` answers **501** | N-03..N-06, N-13 missing | **BLOCKED** |
| 28 Admin catalog | admin.html | `AdminConsoleServlet.apply` create_facility/create_space/update_space/deactivate_space (`AdminConsoleServlet.java:66-88`) | A-02, UJ-09..13 · FACILITY, SPACE | FR28 (cities, facility edit, reactivate BLOCKED) |
| 29 Slots | admin.html | `AdminServlet` /slots (overlap check), update_slot | A-04, A-05, UJ-14 · TIME_SLOT | FR29 |
| 30 Admin cancel | admin.html | `AdminConsoleServlet` cancel_reservation → `cancelAndFree` | R-11, UJ-31 | FR30 |
| 31 Roles | admin.html | `AdminServlet.handleUpdateUserRole` (`AdminServlet.java:101`) | A-01, A-06 · USER | FR31 (demotion cleanup BLOCKED) |
| 32 Moderation/log | admin.html | delete_comment; logs via `AdminServlet.logAction` (`:279`) | UJ-02, A-07 · COMMENT, SYSTEM_LOG | FR32 (log viewer, admin event delete BLOCKED) |

## E. Workflows (plain language first)

**Registration** (`register.html` → `AuthServlet.handleRegister`, `AuthServlet.java:170`):
* You type an e-mail, password and phone.
* The server normalizes the e-mail, validates the input, hashes the password, and inserts a USER as **GENERAL_USER**. The role the client sends is ignored (line ~190).
* It then issues a demo e-mail code. The page shows it and pre-fills it.
* `handleVerifyEmail` (`:217`) sets `email_verified`.
* **DB result:** a new USER row with `email_verified` = 1.

**Login** (`handleLogin`, `:116`):
* The password is checked with PBKDF2.
* If the e-mail is unverified, you are asked for the code.
* If `twofa_enabled`, the server keeps a pending 2FA code in the session and the page shows it. `handleVerifyTwoFactor` (`:272`) then finishes the sign-in.
* `establishSession` renews the session id.
* A SYSTEM_LOG row `LOGIN` is written.

**Search** (`SpaceSearchServlet.doGet`):
* It loads all active spaces (FR-5) and filters in Java by name substring, city and type.
* "Open slots" count only slots the booking page would offer: future, AVAILABLE, not confirmed, not held.
* Walk-in spaces show "Walk-in".

**Booking** (`reservations.html` → `/api/booking`):
1. "Hold" runs `lock`: eligibility check, slot row lock, a 5-minute SLOT_LOCK, commit.
2. "Confirm" runs `confirm`: it finds the slot of your hold, re-checks everything under the lock, inserts a CONFIRMED RESERVATION, deletes the hold and logs.
3. **DB result:** a new RESERVATION (CONFIRMED) and a SLOT_LOCK row gone.

**Rescheduling** (`BookingServlet.update`, `:96`):
* It locks your reservation (it must be yours and not started), checks the new slot like a booking, and points the reservation at the new slot id.
* The old slot becomes bookable because nothing references it as CONFIRMED any more.

**Cancellation** (`cancelAndFree`, `ReservationServlet.java:147`):
* One transaction removes the event's comments (and their images), the RSVPs and the event, then sets the reservation CANCELLED and frees the slot.
* **Fixed in WAR 0d258e88 (N-04a/b, N-01):** event-level images are now deleted in the same transaction, and their files are removed only after commit. Cancelling a seed event's reservation works; still prefer cancelling a reservation you just made, so the seed events stay for later segments.

**Event creation and private invitations:**
* `MyEventsServlet.create` inserts an EVENT only through `INSERT … SELECT … WHERE r.user_id = ? AND r.status = 'CONFIRMED'`. You can only attach an event to your own confirmed booking, and UNIQUE reservation_id allows only one.
* An invitation (`EventServlet.handleInvite`):
  * looks up the invitee by exact e-mail;
  * refuses yourself, and someone already on the list (409);
  * upserts an INVITED participant row.
* The invitee then sees the event under "Private events you are invited to" on `/events`. Anyone else gets 404.

**Images:**
* File checks exist in `controller/ImageStore.java`: JPEG/PNG only, ≤ 5 MB, fully decoded, ≤ 40 MP, random file names.
* The metadata statements (N-03..N-06, N-13) are missing, so **`/api/images` answers 501**.
* Do not claim images work.

**Administration (`admin.html`):**
* Every `AdminConsoleServlet`/`AdminServlet` call first checks `Authz.isAdmin` with the role read from the database.
* Create a space, add a slot (overlap check with touching ends allowed), change slot status, cancel any reservation, delete a comment, change a role. Each writes a SYSTEM_LOG row.

**Demotion:**
* An admin sets a user to GENERAL_USER (`AdminServlet.java:101`). An admin cannot demote themself (409).
* The user's next booking attempt is refused because the role is re-read.
* **Not implemented:** cancelling the demoted user's existing bookings (approved rule D-17; needs DEM-01/DEM-02 SQL).

## F. MySQL Workbench: what to inspect

Use Workbench's table viewer (right-click the table → *Select Rows*) on `city_recreation`, or your own team queries from `functional_requirements.sql`. Refresh after each action.

| CRUD | Action in the app | Inspect before/after |
|---|---|---|
| **Create** | user2 holds, then confirms a slot (space 11 "Fremont Court 1", Dec 9 10:00) | SLOT_LOCK (row appears after Hold, disappears after Confirm); RESERVATION (new CONFIRMED row); SYSTEM_LOG (BOOKING rows) |
| **Read** | guest search "court" / map | SPACE, FACILITY, CITY (compare the rows shown) |
| **Update** | admin changes slot 13 status to CLOSED, or user2 moves the new reservation | TIME_SLOT.status, or RESERVATION.slot_id |
| **Update** | user1 saves preferences | PREFERENCE row for user_id 1 |
| **Delete** | user1 deletes their own new comment on an event | COMMENT row gone |
| **Delete (soft)** | user2 cancels the reservation just made | RESERVATION.status → CANCELLED (row kept), EVENT row gone if one was made |

Show all 15 tables in the Workbench navigator next to the ERD.

## G. Contribution evidence (from git; not authorship proof)

Commit counts across all branches (`git shortlog -sne --all`):

| Identity | Commits |
|---|---|
| StanchPillow55 (Bradley) | 31 |
| Andrew Song + Spiriteran/spiriteran (same e-mail; very likely Andrew, to be confirmed) | 11 |
| RishilPatel05 / Rishil Patel | 6 |

**Bradley:**
* First schema and Explore page (`f7d1c0f`, 2026-09-22).
* Constraint-enforcing schema and the five FR queries with the first Tomcat app (`c9f5a38`, 10-15).
* Front-end rewrite (`553dd94`).
* General-user tier: models, service and servlets (`728f392`, 10-27).
* Auth, verification and 2FA integration (`9c1fc77`, 11-10).
* **Agent-assisted** under the same identity: `a9c5cdc`, `b9a5ae1`, `2edff67`, `d87a824` (their SQL is classified GENERATED), and everything from 2026-12-02 on (audit, tests, JSP migration).

**Andrew:**
* Sign-in and create-account pages (`7e780b3`).
* AdminServlet, CommunityServlet, e-mail verification and discussions (`1bdc9d0`, `9f99332`, `6e5ae72`, `e51b9ed`).
* His branch reached `main` as the squashed copy `000e250` "changed ui + completed features" (spiriteran). CommunityServlet was later dropped; Admin, Discussion, Auth and Reservation servlets survive but were heavily rewritten.

**Rishil:**
* The interactive map: `48d8850`, `3d6665f`, `ce60d40`.
* The map rework `c1f4a17`: All locations, count markers, availability popups, space directory. It is being merged today, unchanged in the FR-6 servlet; the page was reconciled with the existing test hooks, event links and favorites.

**Independently human-authored SQL integrated:** **none yet.** The ledger `audit/sql_authorship.json` is empty. Say exactly this if asked, and explain only the statements you wrote yourself.

## H. Round-4 team SQL in the candidate build (added 2026-12-03, about 14:05)

**What is in this build:**

* **Source:** branch `candidate-sql-r4` (worktree `~/cs157a-candidate`), local commits `ddc2556` and `40e8c4d` (A-08, E-01i). It is not pushed and not merged into `bradley-dev`.
* **Base:** that branch was cut from `5c8d22a`, with the staged c1f4a17 reconciliation applied as a patch. When the team approves the merge, Rishil's commit must still enter `bradley-dev` as a real `--no-ff` merge, and the integration is then re-applied on top. Do not merge `candidate-sql-r4` as it is.
* **SQL:** 15 statements (13 plus A-08 and E-01i from `SQL_R4b_SUPPLIED_20261203.sql`) from the team's answer file (`audit/answers/SQL_R4_SUPPLIED_20261203.sql`). A script copied them verbatim into `controller/HumanSql.java`. The only change is that the final `;` was dropped. Java changes only bindings, transactions and labels.
* **Authorship:** pending per statement. Nothing has been added to `audit/sql_authorship.json`. `sql_provenance.py` lists these 13 as NEW_UNRECORDED, and they are the only new statements (13 at the time of the full run; A-08 and E-01i make 15).

| Feature | Code to explain | Database operation |
|---|---|---|
| Log viewer (FR-32) | `AdminLocationsServlet.showLog` (`AdminLocationsServlet.java:58`). N-11 has five `?` for three inputs, because each optional filter is passed twice: once to test whether it is NULL, once to compare. `setNull` switches a filter off. The limit is clamped to 1–500 in Java | `SELECT … FROM SYSTEM_LOG LEFT JOIN USER … WHERE (? IS NULL OR action LIKE CONCAT(?, '%')) AND (? IS NULL OR user_id = ?) ORDER BY logged_at DESC, log_id DESC LIMIT ?`. The LEFT JOIN keeps rows whose user is NULL |
| Cities, facilities, spaces (FR-28) | `AdminLocationsServlet.apply` (`:131`), `setActive` (`:196`), `admin` (`:244`). Each change and its SYSTEM_LOG row run in one transaction; 0 matched rows → "not found" and rollback | `INSERT INTO CITY`; `UPDATE CITY / FACILITY / SPACE SET … WHERE id = ?`. Deactivating is a soft delete (`is_active`), so history and foreign keys stay intact |
| Phone change (FR-11) | `AccountServlet.phoneStart` / `phoneVerify` (`AccountServlet.java:203`, `:225`). The code goes to the **new** number; 5 attempts, 5-minute limit | `UPDATE USER SET phone_num = ? WHERE user_id = ?` (the session user only) |
| Cancel with images (FR-25) | `ReservationServlet.deleteEventOf` (`ReservationServlet.java:176`). File names are collected first (N-04a/b), the rows deleted (N-01), and the files removed only **after commit** (`filesAfterCommit`, `:244`). A rollback leaves every file in place | IMAGE has no ON DELETE CASCADE. Children are deleted in order: comment images → comments → RSVPs → event images → event, then the reservation is set CANCELLED (the row is kept) |
| Admin deletes an event (FR-32) | `ReservationServlet.adminDeleteEvent` (`:212`); `AdminConsoleServlet` action `delete_event` | Same child order, then `DELETE FROM EVENT WHERE event_id = ?` (N-10). RESERVATION is not touched, so it stays CONFIRMED |
| Slot creation under concurrency (FR-29) | `AdminServlet.handleCreateSlot` (`AdminServlet.java:226`): auto-commit off; A-08 runs first, then A-04 overlap check → A-05 insert → log → commit. Overlap or error → rollback | `SELECT space_id FROM SPACE WHERE space_id = ? FOR UPDATE`. The second admin waits on the space row, so their overlap check sees the first admin's committed slot |
| Invite without overwriting (FR-26) | `EventServlet.handleInvite` (`EventServlet.java:371`) | `INSERT IGNORE … 'INVITED'`: 0 rows when the pair already exists, so a GOING answer stays GOING. The user and the event are checked first, because IGNORE would also hide a foreign-key error |

**Honest answers if asked:**

* **Concurrency protection?** For slot creation, yes: A-08, with a passing 5-round race test (evidence, not proof). For demotion, not yet: R-02 rev 2 arrived but isn't integrated, and neither is R-08a.
* **Does R-02 lock the user?** The deployed build still uses the old, non-locking read. The revised R-02 (`FOR UPDATE OF u`) is accepted but waits for its race tests.
* Do images work? **No upload yet.** Only the cleanup of existing image rows works.
* Is the image cap race-safe? **Not claimed.** N-05a/b are pending verification.
