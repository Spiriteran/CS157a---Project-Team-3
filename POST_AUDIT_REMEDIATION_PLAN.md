# Post-audit remediation plan

City Recreational Spaces Navigator, Team 3. Written 2026-12-02, after `audit/AUDIT_BUNDLE.md`.

This is a plan only. No code, SQL, database or Git changes were made to produce it. Every item below waits for approval.

> ## Status update — 2026-12-02 late (implementation pass on `bradley-dev` @ `9fd82be`)
>
> **New decisions (from Bradley):** images and private invitations are **required**, not reach. All accounts start GENERAL_USER and upgrade through phone + simulated 2FA. The DB decides roles. The test statuses are PASS, FAIL, PARTIAL, BLOCKED_SQL, BLOCKED_DECISION, BLOCKED_ENVIRONMENT and NOT_RUN.
>
> **Corrections to section 1:**
> - The map work is already in `main`. Only `ce60d40` was new, and it is now merged into `bradley-dev` (`1cdf97d`).
> - Tomcat 9 is stopped. The demo now runs on Tomcat 11 (`~/cs157a-tomcat-dev`).
>
> **Provenance finding (new, high priority):** agent sessions wrote SQL in `2edff67`, `a9c5cdc`, `b9a5ae1` and `d87a824` under Bradley's Git identity. See `audit/SQL_HANDOFF_QUEUE.md` H-21. Git history cannot establish human authorship; a person must review those statements.
>
> **What happened to each handoff in section 7.** No new SQL was written. The work reused existing statements from Java (`audit/tools/sql_fragment_check.py da2644f` → 0 new literals).
>
> | Old item | Outcome |
> |---|---|
> | H-1 cancel + remove event | Done in Java with existing deletes, **except event-level images**, which are still H-1 |
> | H-2 visibility | Done in Java (`EventAccess`), no SQL needed |
> | H-3 unsafe register/login | Routes disabled (410), SQL text untouched |
> | H-4 upgrade | Done by reusing the existing role and eligibility UPDATEs. **Storing a new phone** is still H-4 |
> | H-5 search, H-6 future slots | Done in Java over FR-2/3/5 |
> | H-7 admin management | Slots and roles have UI now. Cities, facility edit and space reactivate become H-15/H-16/H-17; admin event delete is H-18 |
> | H-8 users/roles | Done (existing UPDATE moved to a constant) |
> | H-9 login logging | Done through the existing `logAction`. The viewer is H-19 |
> | H-10 preference CHECKs | Replaced by Java validation; no schema change |
> | H-11 seed | Still open (see queue) |
> | H-12 invitations | Done by reusing the existing RSVP upsert with INVITED |
> | H-13 test DB | **Open. Blocks 37 tests** |
> | H-14 images | Java file side done. **IMAGE statements open** |
>
> The current queue is `audit/SQL_HANDOFF_QUEUE.md`. Results and registers are in `audit/FR_DECISION_REGISTER.md`, `TEST_MANIFEST.md`, `BUG_REGISTER.md`, `VALIDATION_REPORT.md`, `PR_CANDIDATES.md` and `REHEARSAL_READINESS.md`.

**Rules this plan follows**

- The human-written DB Model and Design Document decides database intent. Where the original ERD disagrees, the design document wins. Professor instructions decide course compliance.
- The agent may write application code (Java, HTML, CSS, JavaScript, tests that do not contain SQL).
- The agent must not write SQL in any form. That includes SQL strings inside Java, schema changes, seed data, migrations, triggers, procedures, GRANT statements and SQL-based tests. Every SQL change goes to a human through the handoff queue in section 7.
- Recommendations are labelled **Proposed**. Only items marked **Decided** come from you.

---

## 1. Live state (verified 2026-12-02)

| Item | Value |
|---|---|
| Local branch | `Bradley` at `da2644f` (same as `origin/Bradley`) |
| Uncommitted | `MAIN_AUDIT_AND_E2E_PLAN.md`, `audit/` (both untracked) |
| Extra worktree | `/Users/bradleyharaguchi/CS157a-fix-sql` on `fix/sql` at `2edff67`, already merged into `Bradley` |
| `origin/main` | `000e250`. 15 commits behind `Bradley`, 0 ahead |
| `origin/feature/interactive-map` | `ce60d40`. 1 commit ahead of `main` (`3d6665f` "Add interactive map with space availability"). Not in `Bradley` |
| `origin/Andrew` | `e51b9ed` |
| Dry-run merge `Bradley` + map | Conflicts in `src/main/webapp/explore.html` and `src/main/webapp/css/app.css` only |
| Server on port 8080 | **Tomcat 9.0.123**, PID 1216, running since Nov 25 |
| WAR it serves | Deployed Dec 2 00:46. Built from `a9c5cdc` (javax, before `main`'s UI merge). Has 8 servlets and 10 pages. No reservations, admin or my-events pages. No map branch |
| Current build target | Tomcat 11.0.29 at `/opt/homebrew/opt/tomcat/libexec` (Jakarta). The current `Bradley` WAR **cannot run on Tomcat 9** |
| JDBC target (both builds) | `jdbc:mysql://localhost:3306/city_recreation`, user `root`, empty password (defaults in `DatabaseUtil`, overridable by `DB_URL`, `DB_USER`, `DB_PASSWORD`) |
| MySQL | Homebrew server, `SELECT VERSION()` = 26.7.0. Binary logging on (ROW) |
| Databases | `city_recreation` = current `schema.sql` seed (your "keep current seed" choice). `city_recreation_recovery_check` = pre-incident copy, still present. Audit and e2e copies dropped |
| Browser pane | Not open. No URL to report |

### Why the app on 8080 differs from what was audited

The audit ran the current `Bradley` code on a private Tomcat 11. Port 8080 is a different, older program: Tomcat 9 still serves a WAR built from `a9c5cdc`. That WAR is older than Andrew's UI merge (`000e250`), older than the Jakarta switch and older than every fix since. Anyone who opens `localhost:8080` today sees an app with no reservation, admin or my-events pages. That is not the code in `Bradley`.

**Fix (application-only, task P0-6):** stop Tomcat 9, deploy the `Bradley` WAR to Tomcat 11 on 8080, and write the run steps into the README. This needs your go-ahead because it stops a running server.

### Incident X0: backup and recovery decision

- What happened: during the audit, a BSD `sed` rename failed and `schema.sql` was loaded into the live `city_recreation`, replacing its data.
- What was checked: the binlog shows no writes to `city_recreation` after that load (19:24:35). Every later row event carries that timestamp, so nobody lost later work.
- **Decided:** keep the current `schema.sql` seed. No restore.
- Restore file kept at `audit/recovery/restore_city_recreation.sql` (not applied). Pre-incident copy kept in `city_recreation_recovery_check`.
- **Proposed:**
  1. Keep `city_recreation_recovery_check` and the restore file until December 10, then delete both (needs your OK; it is a permanent deletion).
  2. Before each demo and before December 10, take a `mysqldump` of `city_recreation` into a dated file outside the repo. `mysqldump` is a tool you run; it does not need hand-written SQL.
  3. All tests use a separate database and a restricted user (H-13 in section 7), so a test can never touch `city_recreation` again.

---

## 2. Decisions register

### 2a. Decided by you

| # | Decision | What it changes |
|---|---|---|
| D1 | 2FA is required only to become a reservation user | General users sign in with email and password only |
| D2 | 2FA is simulated: the code is shown on screen | No SMS provider. Document this in the report |
| D3 | The design document is the truth for images. General users cannot upload. No image feature exists today | Image upload is reservation-user only, and still unbuilt (see D3 note below) |
| D4 | Store notification preferences; send nothing | Validation only. Seed emails are fake |
| D5 | Hosts cannot turn comments off | **Differs from the proposal**, which says comments are "enabled" at the reserver's choice. Record this change in the report |
| D6 | Private invitations are optional. A private event shows its slot as occupied and nothing else. Invitees can see it, comment, use its discussion and RSVP going/maybe/no | The schema already allows `INVITED` in `EVENT_PARTICIPANT.status`. A way to look users up (by email) is not in the ERD and needs a decision (Q-4) |
| D7 | Cancelling a reservation deletes its event, by the user or an admin | Event, its participants, comments and images go. The reservation row stays as `CANCELLED` |
| D8 | Cancelling restores the slot to `AVAILABLE` | The design document's "cancel inside a time window becomes open play" is listed as a **reach** item. Not required |
| D9 | `OPEN_PLAY` spaces cannot be reserved. `PAY_TO_PLAY` is undecided | See Q-2 |
| D10 | General users become reservation users by turning on 2FA, from the profile and/or sign-up. UX to be decided | See Q-1 |
| D11 | Scope is San Jose. The map can show search by city, but spaces and rows stay in San Jose | Seed changes (H-11) |
| D12 | 10 tables need 10 rows. The other 5 can have fewer | `ROLE` (3) and `SLOT_LOCK` (4) may stay short |
| D13 | Team split for docs and work is unsure; document and implement anyway | Ownership is proposed in section 8 |
| D14 | First come, first served. Rishil mostly map; Andrew mostly reservations, admin, favorites. You may implement everything | Ownership in section 8 |
| D15 | AI may write application code. SQL must be written by people | Section 7 handoff queue |
| D16 | Local app with mock data. Map need not be exact; it must show our spaces and filter by city | Map scope |
| D17 | Keep logging even though the design document does not require more than the table | `SYSTEM_LOG` writes stay |
| D18 | Keep the current seed. No restore | Section 1 |

**D3 note:** the design document's access-control list says the paid (reservation) user can "Upload approved images" and the general user list does not. The proposal also calls image support a "Reach". So the rule is: reservation users upload, general users view only. Whether to build upload at all before December 10 is Q-3.

### 2b. Still open (your answer is needed)

| # | Question | Options | Why it matters |
|---|---|---|---|
| Q-1 | Registration UX | (a) Everyone signs up as general; upgrade later in the profile by adding phone, 2FA, billing and payment stub. (b) Sign-up offers "General" or "Reservation"; choosing Reservation runs the 2FA step at once. (c) Both | Today `register.html` already has an "Account type" select with General and Reservation. The broken part is the second, unprotected `/api/user/register` route. Please say what you saw when you could not pick a role (Q-14) |
| Q-2 | Can `PAY_TO_PLAY` spaces be reserved? | Yes, like `RESERVATION_ONLY`; or no, walk-in only | Changes booking eligibility and seed data |
| Q-3 | Build image upload before Dec 10? | Build for reservation users on events (and comments?); or document as not built | `IMAGE` has 10 seed rows but no code uses it. The design document's own type list includes `.svg` and `.pdf`, which are not raster images. Pick the allowed types |
| Q-4 | How do hosts find people to invite? | By exact email; by search; or skip invites | Needs a user lookup not in the ERD |
| Q-5 | User deactivation | Add an account status column (schema change, design doc update); or treat "deactivate" as role revoke only; or leave out | The design doc says admins "assign/revoke roles". It never names account suspension. `USER` has no status column |
| Q-6 | May admins book? | Yes, when eligible; or never | `BookingServlet` allows `ADMIN`. The design says admin has "practically unfettered access" |
| Q-7 | Role downgrades | When an admin moves a reservation user to general: keep or cancel their future reservations? | Affects data integrity |
| Q-8 | Slot status meaning | Is `RESERVED` written to `TIME_SLOT` on confirm (design document's "Availability status is reserved"), or is it derived from `RESERVATION`? | Today both happen in different code paths, which caused the "slot stays RESERVED after admin cancel" bug |
| Q-9 | `OPEN_PLAY` slot status vs `OPEN_PLAY` access mode | Is a slot status of `OPEN_PLAY` ever used, or only the space's access mode? | Seed and FR-3 display |
| Q-10 | Who owns what (confirm section 8) | Accept or change | Contribution grading |
| Q-11 | Decision 15 wording | You wrote "we just can use the agent to write SQL (SQL must be human written)". This plan reads it as "we **can't**". Confirm | Governs section 7 |
| Q-12 | Is deleting Java code that contains SQL "modifying SQL"? | (a) Yes: a human removes it. (b) No: the agent may delete whole methods, but never edit or add SQL | Decides who removes the unsafe `UserServlet` routes (P0-1) |
| Q-13 | Meeting minutes | Do minutes exist? Where? | The syllabus requires minutes in GitHub |
| Q-14 | "Can't specify what user you want to become" | Which page and steps? | Could not reproduce on `Bradley`, `main` or the 8080 WAR; all have the select. Possibly the demo logins on the login page |

### 2c. Questions for the instructor

| # | Question | Risk if unanswered |
|---|---|---|
| I-1 | The architecture slides say "not allowed to use Spring Boot & REST API". The app uses servlets that return JSON to static HTML pages. No Spring, no JAX-RS. Does that pass, or must pages be JSP? | **High.** A JSP rewrite is the contingency (section 9). Ask before Dec 3 |
| I-2 | The proposal says Java/JSP. Is a servlet + HTML/JS app acceptable if documented? | Same as I-1 |
| I-3 | The repo name must be "CS157A-team#". Ours is `CS157a---Project-Team-3`. Rename? | Low to medium. Renaming changes the remote URL for all three members |
| I-4 | Is AI-assisted application code acceptable if disclosed, with all SQL written by hand? How do we disclose it? | Medium. The syllabus has an AI rule for homework |
| I-5 | Is "10 tables with 10 rows, the rest fewer" acceptable? | Low |
| I-6 | The proposal names MySQL 8.4 LTS. The machine runs MySQL 26.7. Does the version matter? | Low |
| I-7 | Must the ERD be redrawn to match the design document (payment_info → payment_method_stub, billing_add → billing_address, expire_at → expires_at)? | Medium. Normalization and design are graded |

---

## 3. Backlog, ranked

Ranking: first by what must work at the December 3 rehearsal, then by required functional requirements, then by grading risk.

Status key: **Confirmed** = reproduced on a running app during the audit. **Code** = read in code, not run. **Repro** = needs reproduction before work starts.

### P0: blocks rehearsal or is a security hole

| ID | Problem | Status | Evidence | Needs SQL? |
|---|---|---|---|---|
| P0-1 | `POST /api/user/register` accepts a client-chosen `role_id` (admin = 3), stores the password in plain text and marks the email verified. `POST /api/user/login` compares plain strings. Together: anyone can create an admin | **Confirmed** (probe P2) | `UserServlet.java:155-216` | Removal only (Q-12). No new SQL if the routes are deleted |
| P0-2 | Plain-text password path | **Confirmed** | same; the AuthServlet fallback was already removed in `da2644f` | Same as P0-1 |
| P0-3 | Private event content shown to anyone: participant emails readable by guests | **Confirmed** (probe P3) | `EventServlet.java:137` | **Yes** H-2 |
| P0-4 | Any signed-in user can comment on and RSVP to a private event | **Confirmed** (probe P3) | `EventServlet.java:165-238` | **Yes** H-2 |
| P0-5 | Comments accepted on an event whose reservation was cancelled | **Confirmed** (probe P7) | `EventServlet` comment post | **Yes** H-1/H-2 |
| P0-6 | Port 8080 runs an old Tomcat 9 build | **Confirmed** | section 1 | No |
| P0-7 | Branches diverge: `main` lacks 15 `Bradley` commits; the map branch is in neither | **Confirmed** | section 1 | No |
| P0-8 | Attribution: commits made by the agent under your name; merges of teammates' work must keep their authorship | Process | `audit/evidence/blame.txt` | No |
| P0-9 | Stored script injection on the admin page (event title ran script when Edit was clicked) | **Confirmed** on `main`; `admin.html` came into `Bradley` unchanged | `MAIN_AUDIT_AND_E2E_PLAN.md` | No |
| P0-10 | `reservations.html` uses `BookingServlet`, which may skip the eligibility check that `/api/reservations` enforces | **Repro** (audit probe P5 got 403 on `/api/booking` for user3 after `d87a824`; re-check on the merged branch) | `BookingServlet.java` | No |

### P1: required features that are broken or missing

| ID | Problem | Status | Needs SQL? |
|---|---|---|---|
| P1-1 | Sign-up as general, upgrade to reservation by simulated 2FA (D1, D2, D10, Q-1) | Code | **Yes** H-4 |
| P1-2 | Profile page sends camelCase names; server reads snake_case, so preferences save wrong or not at all. No validation (`notify_pref=BOGUS`, `map_radius=-5` saved) | **Confirmed** (probe P10, e2e A7 xfail) | Mapping fix: no. Validation in Java: no. Optional CHECK constraints: H-10 |
| P1-3 | Cancel does not touch the event. Must delete event and its participants, comments and images, keep the `CANCELLED` reservation (D7) | **Confirmed** (probe P7) | **Yes** H-1 |
| P1-4 | Slot status after cancel: admin cancel leaves `RESERVED` (D8, Q-8) | **Confirmed** on `main` | **Yes** H-1 |
| P1-5 | Map: filter by city, link each event or space pin to its page (D11, D16). Map code lives only in `feature/interactive-map` | Code | No (uses existing `/api/fr`) unless pins need event data not already returned (H-6) |
| P1-6 | Favorites: add works; no remove in the UI | Code | No (DELETE endpoint exists) |
| P1-7 | Reservations persist in the UI (list, edit, cancel shown after reload) | **Repro** on merged branch | No |
| P1-8 | Admin slot status toggle does not survive reload | **Repro** | Maybe H-7 |
| P1-9 | Admin management: cities (create, update, deactivate), facility update, space update and reactivate, slot create and delete, reservation override, user role assign and revoke, event delete, log view | Code | **Yes** H-7, H-8 |
| P1-10 | Rename "Find facilities" to "Search by Space" (`explore.html:44`) | Code | No |
| P1-11 | Space search: partial name match and an availability filter (FR-1) | Code | **Yes** H-5 |
| P1-12 | Edit a reservation by picking date and time, not typing a slot ID | Code | No if the slot list endpoint already returns times; else H-5 |
| P1-13 | FR-3 shows past slots and a past slot can be booked | **Confirmed** on `main` | **Yes** H-6 |
| P1-14 | Logging of logins (D17). Bookings and admin changes already log after `d87a824` | Code | Login logging reuses the existing log insert; if a new insert is needed, H-9 |
| P1-15 | Private event shows "occupied" with no details (D6) | Code | Covered by H-2 |
| P1-16 | Home page forum preview is hard-coded (`index.html:100-109`) | Code | No (use existing `/api/home`) |
| P1-17 | Session ID not renewed at login; `next=` redirect accepts any URL | Code | No |

### P2: reach items and polish (only if time allows)

- Invitations (D6, Q-4): H-12.
- Image upload (Q-3): H-14.
- Comment edit and delete of own comment in the UI; RSVP change to maybe/declined.
- Participation history for general users.
- Space description, hours and rules (no columns exist; design document does not have them either, so document as out of scope).
- Cancel-to-open-play window (design document reach item).

---

## 4. Confirmed vs. needs reproduction

**Confirmed on a running app** (audit evidence in `audit/evidence/probe_results.txt`, `e2e_run.txt`): P0-1 to P0-5, P0-9 (on `main`), P1-2, P1-3, P1-4 (on `main`), P1-13 (on `main`).

**Confirmed correct**: slot locking (5 of 5 races, one winner each), lock ownership, eligibility 403s on `/api/booking` after `d87a824`, overlap check on `/api/admin/slots`, favorite duplicate handling.

**Needs reproduction before work starts**:

| Item | How to reproduce | Who |
|---|---|---|
| P0-10 | Ineligible reservation user tries every booking path in the merged UI | Agent, on the test DB |
| P1-7, P1-8 | Do the action in the browser, reload, compare with the DB row | Agent, on the test DB |
| Q-14 | You describe the steps you took | You |
| P0-9 on `Bradley` | Put `<img src=x onerror=alert(1)>` in an event title, open admin, click Edit | Agent, on the test DB |

---

## 5. Branch integration plan

Goal: one branch that has `Bradley`'s fixes, Andrew's UI from `main` (already inside `Bradley`) and Rishil's map, then `main` points at it.

Order (each step needs your approval; nothing is pushed or merged without it):

1. **Commit or stash the audit files.** Proposed: commit `audit/` and `MAIN_AUDIT_AND_E2E_PLAN.md` on `Bradley`, with no AI co-author line. Or keep them out of the repo; your call.
2. **Ask Rishil** to open a PR from `feature/interactive-map` into `main`, or to agree that `Bradley` takes it. His commit must keep his name as author.
3. **Merge the map into `Bradley` on a new branch** `integrate/map`. Conflicts are only in `explore.html` and `app.css`. Rule: keep `Bradley`'s page structure, add Rishil's map block and his CSS. Rishil reviews the result.
4. **Run the e2e suite** on the test DB. All 46 current tests must pass.
5. **Open a PR `integrate/map` → `main`.** At least one teammate approves. Merge with a merge commit (no squash), so each person's commits keep their authorship.
6. **Delete `fix/sql` worktree and branch** after `main` contains `2edff67` (needs OK).
7. After this, all new work branches off `main` and returns by PR.

**Attribution rules**

- Never rebase, squash or rewrite someone else's commits.
- Each person commits their own work under their own GitHub account.
- Agent-written code is committed by whoever directed it, and disclosed in the report (I-4).
- Never add AI co-author lines (your standing rule).
- SQL changes are committed by the person who wrote them.

---

## 6. Application-only fixes (no SQL)

The agent can do these after approval. None adds, edits or generates SQL.

| ID | Fix | Files | Depends on | Done when |
|---|---|---|---|---|
| A-1 | Redeploy: stop Tomcat 9, deploy `Bradley` WAR to Tomcat 11 on 8080, write run steps in README | Tomcat, README | Your OK to stop Tomcat 9 | `localhost:8080/spaces-navigator/reservations.html` loads; `admin.html` loads |
| A-2 | Remove the unsafe `/api/user/register` and `/api/user/login` routes from `UserServlet` (whole methods and their URL mappings) | `UserServlet.java` | **Q-12** | Both return 404; e2e A4 passes; probe P2 cannot create a user |
| A-3 | Profile field names: make `profile.html` send the names `UserServlet` reads | `profile.html` | none | Saved values show after reload; e2e A7 passes (remove xfail) |
| A-4 | Preference validation in Java: `notify_pref` ∈ {NONE, EMAIL, SMS}, `calendar_view` ∈ {DAY, WEEK, MONTH}, `map_radius` 1 to 100, city must exist | `UserServlet.java` (Java checks only, no query changes) | none | Bad values return 400 and nothing is saved |
| A-5 | Rename "Find facilities" to "Search by Space" | `explore.html` and nav | Branch step 3 (same file) | Text shows on the page |
| A-6 | Escape all user text in the admin page and other pages (`textContent` instead of `innerHTML`) | `admin.html`, `events.html`, `discussions.html`, `js/*.js` | none | Script in a title shows as text; new e2e test |
| A-7 | Date and time picker for reservation edit: choose space, date, then a time from the existing slot list | `reservations.html` | P1-7 repro | No slot ID is typed anywhere |
| A-8 | Map: filter by city, link pins to space and event pages | `explore.html`, map JS | Branch step 3 | Picking San Jose shows only San Jose pins; a pin opens its page |
| A-9 | Favorites remove button | `favorites.html` | none | Removed favorite is gone after reload |
| A-10 | Home page: load forum preview from `/api/home` instead of hard-coded text | `index.html` | none | Preview matches the DB |
| A-11 | Session ID renewal at login (`request.changeSessionId()`); only allow relative `next=` paths | `AuthServlet.java`, `auth.js` | none | Session ID changes; `next=https://x` stays on the app |
| A-12 | Sign-up UX (after Q-1): general sign-up; profile "Become a reservation user" flow with phone, simulated code, billing and payment stub fields (front end and Java checks) | `register.html`, `profile.html`, `AuthServlet.java` | Q-1; H-4 for the DB update | General user upgrades and can then book |
| A-13 | Hide OPEN_PLAY spaces from booking; show "walk-in" label (D9) | `reservations.html`, `explore.html` | Q-2 for PAY_TO_PLAY | OPEN_PLAY spaces never offer "Hold slot" |
| A-14 | Admin page UI for the new admin actions | `admin.html` | H-7, H-8 | Each action works and survives reload |
| A-15 | Test isolation: e2e harness reads DB name and user from env, refuses to run if the name is `city_recreation` | `e2e/conftest.py` (Python, no SQL text added) | H-13 | Running against `city_recreation` exits with an error |
| A-16 | Update `PROJECT_PLAN.md` / README: Tomcat 11, Jakarta, run steps, decisions D1-D18 | docs | none | Docs match the code |

Note on Java that calls SQL: A-2 deletes methods. A-4 adds Java checks before an existing query runs. A-11 does not touch queries. If you answer Q-12 with "yes, deleting counts", A-2 moves to a human.

---

## 7. Human SQL handoff queue

Each item says what the SQL must do. It does **not** contain the SQL. A team member writes it by hand. The agent can then wire the Java around it (calling the human's statement, passing parameters, handling the result) if you allow that.

Where the SQL lives:
- **Java-embedded**: a string in the named servlet, run through `PreparedStatement`.
- **Script**: `schema.sql` or a new script file the human creates.

### H-1 Cancel a reservation and remove its event (P0-5, P1-3, P1-4, D7, D8)

- **Purpose:** cancelling keeps the reservation as history but removes everything that hung off it.
- **Source path:** `ReservationServlet.java` `cancelAndFree` (line ~139); `BookingServlet.java` cancel action; `AdminConsoleServlet.java` `cancel_reservation`. One shared method is best.
- **Inputs:** `reservation_id`; acting `user_id`; whether the actor is admin.
- **Outputs:** number of rows changed; success or 403 / 404 / 409.
- **Affected tables:** `RESERVATION` (status → `CANCELLED`), `TIME_SLOT` (status → `AVAILABLE`), `EVENT`, `EVENT_PARTICIPANT`, `COMMENT`, `IMAGE` (deleted), `SYSTEM_LOG` (one row).
- **Constraints:** all in one transaction. Delete children before parents (`IMAGE` on comments and on the event, then `COMMENT`, `EVENT_PARTICIPANT`, then `EVENT`). Non-admin may cancel only their own `CONFIRMED` reservation. Already-cancelled → 409. `active_slot_id` becomes NULL by itself.
- **Acceptance:** after cancel, the reservation row exists with `CANCELLED`; no `EVENT` row for it; zero participants, comments and images for that event; slot is `AVAILABLE`; another user can book the slot; a comment post to the old event id returns 404; one log row.

### H-2 Visibility rules for event reads and writes (P0-3, P0-4, P1-15, D6)

- **Purpose:** private events reveal nothing except "occupied" to people who are not the host, an invitee or an admin.
- **Source path:** `EventServlet.java` participants read (~137), RSVP (~165-189), comment post and read (~217-238); `FunctionalRequirementServlet.java` FR-4; `MyEventsServlet.java`.
- **Inputs:** `event_id`; viewer `user_id` (or none for guests); viewer role.
- **Outputs:** event, comments, participants only when allowed; otherwise 404 (not 403, so existence is not leaked).
- **Affected tables:** read `EVENT`, `RESERVATION`, `EVENT_PARTICIPANT`, `COMMENT`, `USER`.
- **Constraints:** allowed = event is `PUBLIC`, or viewer is the host (reservation owner), or viewer has an `EVENT_PARTICIPANT` row with any status (including `INVITED`), or viewer is admin. Reservation must be `CONFIRMED`. Participant lists never return emails to guests; return a display name or count.
- **Acceptance:** probe P3 gets 404 on all four calls for a non-invited user; host and admin succeed; guests see public event participants without emails.

### H-3 Remove the unsafe register/login SQL (P0-1, P0-2)

- **Purpose:** the only way to create an account is `/api/auth`, which hashes passwords and forces `GENERAL_USER` or `RESERVATION_USER`.
- **Source path:** `UserServlet.java` `handleRegister` and `handleLogin`.
- **Inputs / outputs:** none after removal.
- **Affected tables:** `USER` (no longer written by this path).
- **Constraints:** only if Q-12 says deleting SQL is a human job. Otherwise A-2.
- **Acceptance:** same as A-2.

### H-4 Upgrade a general user to reservation user (P1-1, D1, D10)

- **Purpose:** after the simulated code is entered, set the user's role and 2FA flag, and save phone, billing address and payment stub.
- **Source path:** `AuthServlet.java` or `UserServlet.java` (new "upgrade" action).
- **Inputs:** `user_id` (from session), `phone_num`, `billing_address`, `payment_method_stub`.
- **Outputs:** updated role name.
- **Affected tables:** `USER` (`role_id`, `twofa_enabled`, `phone_num`, `billing_address`, `payment_method_stub`), `ROLE` (lookup by name, never by client id), `SYSTEM_LOG`.
- **Constraints:** only from `GENERAL_USER`; never to `ADMIN`; requires `email_verified`; role id looked up by `role_name = RESERVATION_USER`. Phone must be U.S. format (checked in Java).
- **Acceptance:** general user upgrades, signs in again with the 2FA screen, and can hold a slot; an admin role can never be reached through this action.

### H-5 Space search: partial name and availability filter (P1-11, P1-12, FR-1)

- **Purpose:** "Search by Space" finds spaces whose name contains the typed text, optionally only those with an open future slot in a chosen date/time range.
- **Source path:** `FunctionalRequirementServlet.java` FR-1 query.
- **Inputs:** name text (optional), `city_id` (optional), `space_type` (optional), date (optional), start and end time (optional), `available_only` flag.
- **Outputs:** space id, name, type, facility, city, access mode, price, count of open slots.
- **Affected tables:** read `SPACE`, `FACILITY`, `CITY`, `TIME_SLOT`, `SLOT_LOCK`, `RESERVATION`.
- **Constraints:** case-insensitive contains match, passed as a parameter (no string building). Only active spaces, facilities, cities. "Open" = status `AVAILABLE`, start in the future, no confirmed reservation, no unexpired lock.
- **Acceptance:** "court" finds every court; adding a date shows only spaces with an open slot that day; input `%` or `'` does not break the query.

### H-6 Availability shows only current and future slots (P1-13, FR-3)

- **Purpose:** past slots are neither shown as bookable nor bookable.
- **Source path:** `FunctionalRequirementServlet.java` `SQL_FR3` (~62-71); `BookingServlet.java` and `ReservationServlet.java` lock queries.
- **Inputs:** `space_id`, optional date.
- **Outputs:** slots with start time ≥ now, and their state (open / held / occupied / closed / private event).
- **Affected tables:** read `TIME_SLOT`, `SLOT_LOCK`, `RESERVATION`, `EVENT`.
- **Constraints:** the lock step must also refuse a past slot, inside the existing `FOR UPDATE` transaction.
- **Acceptance:** a yesterday slot is not listed, and a direct lock request for it returns 409.

### H-7 Admin facility, space, slot and city management (P1-8, P1-9)

- **Purpose:** admins can create, update, deactivate and reactivate cities, facilities (with coordinates) and spaces; create and delete slots; change slot status.
- **Source path:** `AdminConsoleServlet.java` (new actions); `AdminServlet.java` `/api/admin/slots` already has create with overlap check.
- **Inputs:** entity id and fields per action.
- **Outputs:** the saved row.
- **Affected tables:** `CITY`, `FACILITY`, `SPACE`, `TIME_SLOT`, `SYSTEM_LOG`.
- **Constraints:** deactivate means `is_active = FALSE`, never delete. Slot delete only if it has no reservation history. New slots must not overlap (reuse the existing check). Closing a slot with a confirmed booking needs Q-7-style rule (cancel it via H-1, or refuse).
- **Acceptance:** each action persists after reload and writes one log row; a new facility with coordinates appears on the map.

### H-8 Admin users and roles (P1-9, Q-5, Q-7)

- **Purpose:** admins list users and change roles.
- **Source path:** `AdminServlet.java` `/api/admin/users`.
- **Inputs:** `user_id`, new role name.
- **Outputs:** user id, email, role, verification and 2FA flags (never password hash).
- **Affected tables:** `USER`, `ROLE`, `RESERVATION` (if Q-7 says cancel on downgrade), `SYSTEM_LOG`.
- **Constraints:** an admin cannot remove their own admin role (keeps at least one admin). Upgrade to reservation requires the eligibility fields.
- **Acceptance:** role change takes effect on the user's next request; log row written.

### H-9 Login logging (P1-14, D17)

- **Purpose:** record successful and failed logins.
- **Source path:** `AuthServlet.java`.
- **Inputs:** `user_id` (NULL for unknown email), action text.
- **Affected tables:** `SYSTEM_LOG`.
- **Constraints:** never log the password or the 2FA code.
- **Acceptance:** each login attempt adds one row. (If the existing log helper's statement can be reused unchanged, no new SQL is needed.)

### H-10 Optional CHECK constraints on preferences (P1-2)

- **Purpose:** database-level guard for `notify_pref` (NONE, EMAIL, SMS) and `calendar_view` (DAY, WEEK, MONTH), matching the design document.
- **Source path:** `schema.sql` `PREFERENCE` table.
- **Affected tables:** `PREFERENCE`.
- **Constraints:** existing seed rows must already satisfy them.
- **Acceptance:** inserting `BOGUS` fails; seed loads cleanly.

### H-11 Seed corrections (D11, D12, Q-2)

- **Purpose:** make the 10-row seed match the rules.
- **Source path:** `schema.sql` seed section.
- **Affected tables:** `CITY`, `FACILITY`, `SPACE`, `TIME_SLOT`, `USER`, `RESERVATION`, `EVENT`, `IMAGE`, `PREFERENCE`.
- **Required fixes:**
  - Every `CONFIRMED` reservation belongs to a user who is eligible (reservation role, verified, 2FA, billing, payment stub).
  - No event on a `CANCELLED` reservation (D7).
  - No reservation on an `OPEN_PLAY` space (D9).
  - Spaces only in San Jose (D11). `CITY` may still list 10 Santa Clara County cities for the map's city filter; facilities outside San Jose either removed or kept without spaces. Pick one and say so in the report.
  - Every facility has valid coordinates.
  - `IMAGE` rows point to files that exist under the web app, uploaded by reservation users (D3).
  - Slots stay relative to the load time (already done in `2edff67`).
- **Row counts:** after the fixes, at least 10 tables must still have 10 rows (D12). Today 13 tables have 10 or more (`ROLE` 3, `SLOT_LOCK` 4). Moving all spaces to San Jose keeps `SPACE` at 10 only if San Jose facilities get the moved spaces. Recount after the human edits.
- **Acceptance:** a checklist query set (written by a human) returns zero violations for each rule above.

### H-12 Invitations (reach, D6, Q-4)

- **Purpose:** host invites a user by email; invitee sees the private event and can RSVP.
- **Source path:** `MyEventsServlet.java` (new invite action), `EventServlet.java`.
- **Inputs:** `event_id`, invitee email.
- **Affected tables:** read `USER`; write `EVENT_PARTICIPANT` (status `INVITED`), `SYSTEM_LOG`.
- **Constraints:** only the host can invite; unknown email returns the same message as a known one (no user listing).
- **Acceptance:** invitee gets the event in their list and passes H-2's rule.

### H-13 Restricted test database and user

- **Purpose:** tests can never touch `city_recreation`.
- **Source path:** a setup script run once by a human (not in the app).
- **Inputs:** test DB name `city_recreation_test`, user `cs157a_test`, a password kept out of Git.
- **Affected objects:** new database and MySQL user.
- **Constraints:** the user has rights only on `city_recreation_test` (create, drop and DML inside it), none on any other database, and is not root.
- **Acceptance:** logged in as `cs157a_test`, any statement against `city_recreation` is denied; the e2e suite passes using only this user.

### H-14 Image upload (reach, Q-3)

- **Purpose:** reservation users attach images to their events (and comments, if chosen).
- **Source path:** a new upload servlet.
- **Inputs:** file, `event_id` or `comment_id`.
- **Affected tables:** `IMAGE`.
- **Constraints:** exactly one of event or comment (existing XOR CHECK). Type and size limits checked in Java before the insert; store the file outside the WAR.
- **Acceptance:** allowed type and size saved and shown; wrong type, oversize and renamed files refused.

---

## 8. Proposed ownership

Based on D14. **Proposed**, not decided (Q-10). Each member must have code in the final repo (syllabus).

| Area | Lead | Review |
|---|---|---|
| Map, city filter, pins (A-8, branch step 3) | Rishil | Bradley |
| Reservations, booking, cancel (A-7, A-13, H-1, H-6) | Andrew | Bradley |
| Admin console (A-14, H-7, H-8) | Andrew | Rishil |
| Favorites (A-9) | Andrew | Rishil |
| Security P0 (A-2, A-6, A-11, H-2, H-3) | Bradley | Andrew |
| Accounts, upgrade, profile (A-3, A-4, A-12, H-4, H-10) | Bradley | Rishil |
| Search by Space (A-5, H-5) | Rishil | Andrew |
| Seed data (H-11), test DB (H-13) | Bradley writes, all review | all |
| Deployment and docs (A-1, A-16), integration (section 5) | Bradley | all |
| Report, minutes, slides | all | all |

Per D14, Bradley may pick up any unclaimed item.

---

## 9. Architecture contingency (only if the instructor says JSP is required)

Today: static HTML + JavaScript call servlets that return JSON. No Spring, no JAX-RS. This is not "Spring Boot" and does not use a REST framework, but the endpoints are REST-like.

If the instructor rejects it:
1. Keep every servlet's Java and its SQL unchanged.
2. Add JSP pages that the servlets forward to with `request.setAttribute`, starting with the pages shown in the demo: search, availability, reservations, admin.
3. Forms post to servlets; servlets redirect back to JSPs.
4. Estimate: 2 to 3 days for the demo pages. Not possible before Dec 3; possible before Dec 10 only if started by Dec 4.

No rewrite starts until the instructor answers I-1.

---

## 10. Course documentation required (syllabus)

From the syllabus and course slides:

- MySQL database. ✔
- All project artifacts in GitHub, including **meeting minutes** (Q-13). ✘ not found in the repo.
- Normalized design, BCNF expected. Report must argue it table by table. ✘ not written.
- Each member contributes code, visible in Git history. Partly: Rishil's map is not merged.
- Repo title "CS157A-team#", public, instructor added as collaborator (I-3).
- Design document's MySQL Workbench section: table screenshot, row-count screenshots for all 15 tables, a connected scenario (City → Facility → Space → Time Slot → Reservation → User → Event), and constraint test screenshots (duplicate preference error, invalid foreign key error). Retake after H-11.
- ERD must match the design document (I-7): `payment_info` → `payment_method_stub`, `billing_add` → `billing_address`, `expire_at` → `expires_at`.

---

## 11. Rehearsal readiness checklist (December 3)

Must be true before the rehearsal:

- [ ] A-1: port 8080 runs the current code on Tomcat 11.
- [ ] A-2 or H-3: `/api/user/register` and `/api/user/login` gone.
- [ ] H-2: private event comments, RSVPs and participants blocked for outsiders.
- [ ] H-1: cancel removes the event; slot shows open again.
- [ ] A-6: no script runs from user text on the admin page.
- [ ] Map branch merged on an integration branch (branch steps 2-4), or demo the map from Rishil's branch and say so.
- [ ] e2e suite green on the test DB.
- [ ] `mysqldump` of `city_recreation` taken.
- [ ] Demo script written: guest search → availability → sign in as reservation user (2FA code on screen) → hold and confirm → create event → general user views and comments → cancel → admin view.
- [ ] Each member knows which part they present.
- [ ] Instructor asked I-1 (JSP) and I-3 (repo name).

May show as "in progress" at rehearsal: P1-1 upgrade flow, admin user management, search filters, date picker.

## 12. Final submission readiness checklist (December 10)

- [ ] All P0 and P1 items closed, or written up as known limitations.
- [ ] `main` has everyone's work by PR, authorship intact.
- [ ] All SQL in the repo written by team members; handoff items H-1 to H-11 done.
- [ ] Seed meets D11 and D12; recount recorded.
- [ ] Workbench screenshots retaken (section 10).
- [ ] ERD redrawn to match the design document.
- [ ] Report: description, architecture, ERD, BCNF argument per table, FR traceability, decisions D1-D18 (including D5's change from the proposal), limitations, AI-use disclosure (I-4), contributions.
- [ ] Meeting minutes in the repo.
- [ ] README run steps tested on a clean checkout.
- [ ] Repo name and visibility per I-3; instructor is a collaborator.
- [ ] e2e suite green; constraint tests pass.
- [ ] `city_recreation_recovery_check` and `audit/recovery/` removed or archived (your OK).
- [ ] Demo rehearsed with the final build.

---

## 13. Approval boundary

Nothing in this plan has been done. To start, please give:

1. Answers to Q-1, Q-2, Q-11, Q-12 (these block P0 and P1 work).
2. OK to stop Tomcat 9 and deploy to Tomcat 11 on 8080 (A-1).
3. OK for the agent to start the application-only fixes in section 6, on a new branch off `Bradley`.
4. Who writes H-1, H-2 and H-13 first (they block the rehearsal).
5. Whether to commit `audit/` and this file.
