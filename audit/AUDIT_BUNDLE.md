# CS157A Team 3 — Repository, Requirements, Database and Course Compliance Audit

City Recreational Spaces Navigator. Audit run on 2026-12-02, eight days before the final submission deadline (2026-12-10, 11:59 PM).
Nothing was committed, pushed, merged or fixed. One incident affected local data (section 0).

**Finding classes:** CD confirmed defect · DD documentation discrepancy · CR course compliance risk · ME missing evidence · SD unresolved scope decision · AE approved exception (none exist yet; candidates are marked "AE?").
**Course requirement vs engineering recommendation:** every item is tagged **[Course]** (traceable to an instructor document) or **[Eng]** (good practice, not graded by any document found).

---

## 0. Incident during this audit (read first)

| | |
|---|---|
| What happened | To build an isolated copy, I ran `sed 's/\bcity_recreation\b/city_recreation_audit/g' schema.sql`. macOS `sed` does not support `\b`, so nothing was renamed, and loading the file **dropped and re-created the 15 tables of the local `city_recreation` database** at 2026-12-02 19:24:35. |
| Before | An older seed loaded at 01:37:17 today: plain-text `hashedpwdN` passwords, ten slots dated 2026-10-01..03, `RESERVED` slot statuses, no billing data, 10 `TIME_SLOT` rows. Snapshot taken minutes earlier: `audit/evidence/live_db.txt`, `audit/evidence/live_ddl.sql`. |
| After | The current `schema.sql` seed (PBKDF2 hashes, relative dates, 17 slots, 12 spaces). |
| Effect | The Tomcat 9 instance on port 8080 still serves an older `spaces-navigator` build that reads `city_recreation`; it now sees the new seed. Nothing else on the server was touched. |
| Recovery | MySQL binary logging is on (ROW format). Between the 01:37 load and the incident, the binlog shows only the seed inserts on `city_recreation` (0 updates or deletes). `audit/recovery/restore_city_recreation.sql` replays exactly that load. I verified it by replaying the same events into a separate scratch database `city_recreation_recovery_check`: its contents match the pre-incident snapshot row for row (`diff` differs only in the `NOW()` line). |
| Decision | 2026-12-02: the user chose to **keep the current `schema.sql` seed** in `city_recreation`. No restore was run. The restore script and the scratch copy remain available. |

To restore when you decide to (it drops and re-creates `city_recreation` again, back to the 01:37 state):

```bash
/opt/homebrew/opt/mysql/bin/mysql -u root < audit/recovery/restore_city_recreation.sql
```

Afterwards the scratch database can be removed:

```bash
/opt/homebrew/opt/mysql/bin/mysql -u root -e "DROP DATABASE city_recreation_recovery_check;"
```

All later database work used `city_recreation_audit` (renamed with `perl`, checked to contain no live name before loading; dropped afterwards) or the e2e harness's own `city_recreation_e2e` (also dropped).

---

## 1. Repository state and environment inventory

### Repository

| Item | Observed | Command |
|---|---|---|
| Remote | `github.com/Spiriteran/CS157a---Project-Team-3`, **public**, created 2026-09-15 | `gh repo view … --json visibility` |
| Local branch | `Bradley` at `da2644f` = `origin/Bradley` | `git log -1` |
| `origin/main` | `000e250` (2026-12-01). **15 commits behind `origin/Bradley`**; local `main` is stale at `9df1bea` | `git log origin/main..origin/Bradley` |
| `origin/feature/interactive-map` | `ce60d40` (2026-12-02), one commit not merged to `main` | `git log origin/main..origin/feature/interactive-map` |
| Other branches | `origin/Andrew` (`e51b9ed`, 2026-11-09), local `Andrew`, `fix/app`, `fix/sql` (merged into `Bradley`) | `git branch -a` |
| Untracked | `MAIN_AUDIT_AND_E2E_PLAN.md`, `audit/` (this bundle) | `git status` |
| Git-ignored working docs | `PROJECT_PLAN.md`, `db_model_design.md`, `CODE_EXPLANATION.md`, `GENERAL_USER_SQL_PROPOSAL.md` exist locally only (`.gitignore:10-13`) | `git check-ignore -v` |
| Tracked build junk | `build/classes/com/recreation/HomeServlet.class` (pre-refactor package), `src/main/webapp/WEB-INF/lib/mysql-connector-j-26.7.0.jar` (excluded from the WAR by `pom.xml:45`) | `git ls-files` |
| Duplicate SQL | `workbench_setup.sql` is byte-identical to `schema.sql` | `diff -q` |

### Software versions and compatibility

| Layer | Declared | Installed / running | Compatible? |
|---|---|---|---|
| Java | `maven.compiler.release` 17 (`pom.xml:13`) | OpenJDK 22 (SDKMAN), Homebrew OpenJDK for Tomcat | Yes |
| Servlet API | `jakarta.servlet-api` 6.1.0, provided (`pom.xml:18-23`); `web.xml` 6.1 | Tomcat 11.0.29 at `/opt/homebrew/opt/tomcat/libexec` | Yes |
| | | Tomcat 9.0.123 running on :8080 (Homebrew default `catalina`) | **No** for the current WAR (javax). It serves an older build. |
| JDBC | `mysql-connector-j` 8.4.0 (`pom.xml:24-28`) | bundled in WAR | Yes |
| JSON | `gson` 2.10.1 | bundled | Yes |
| MySQL server | Proposal: "MySQL 8.4 LTS"; `schema.sql:1` "MySQL 8" | **26.7.0** (Homebrew) | Works (CHECK, generated columns). Version differs from the proposal; technology is the same. |
| MySQL client on `PATH` | — | `/opt/anaconda3/bin/mysql` **5.7.24** shadows Homebrew's 26.7 client | Risk: the e2e harness and the setup instructions call plain `mysql`. I ran the suite with Homebrew's client first on `PATH`. |
| Build | Maven | 3.10.0 | Yes |
| E2E | pytest ≥8, Playwright ≥1.40 | pytest 8.3.3; Playwright needed `E2E_CHROMIUM` because its expected headless shell (1228) was not installed | Works with the override |

---

## 2. Course compliance matrix

| # | Course requirement | Source | Status | Evidence / gap | Class |
|---|---|---|---|---|---|
| C1 | HTML/CSS/JS presentation | 3-Tier Architecture p10; Proposal p3 | **Met** | 13 static HTML pages, `css/app.css`, `js/*.js` | — |
| C2 | Apache Tomcat application server | 3-Tier p10, p13 | **Met** (Tomcat 11) | Runs on Tomcat 11.0.29; e2e passes | — |
| C3 | Java **JSP** application ("The 3-Tier Architecture for CS157A Project: JSP") | 3-Tier p13-14; Syllabus "JDBC, Java, JavaScript, JSP"; Proposal p3 "Java/JSP" | **At risk** | **Zero `.jsp` files.** Pages are static HTML that call `@WebServlet` handlers returning JSON (`fetch('api/…')`). Java servlets are the technology JSP compiles to, but the lecture names JSP as the CS157A pattern. | CR |
| C4 | No Spring Boot, no REST API | 3-Tier p14 | Spring Boot: **met**. REST: **ambiguous** | No Spring/JPA/Hibernate/JAX-RS anywhere (`grep`). But the shape is the one p14 describes as forbidden: a Java back end serving raw JSON (Gson) under `/api/*` to a separate JS front end, using `GET/POST/DELETE` on resource-like paths (`/api/user/favorites`, `DELETE /api/user/comments?comment_id=`, `/api/reservations/*` with `getPathInfo()`). Other handlers are action-style RPC (`/api/booking {"action":"lock"}`). | CR — ask the instructor |
| C5 | MySQL persistence | Syllabus "All projects MUST be implemented with MySQL" | **Met** | `DatabaseUtil.java:17-38` | — |
| C6 | Explicit SQL via Java DB access | 3-Tier p14 ("writing raw SQL") | **Met** | ~95 hand-written `PreparedStatement` SQL strings in `controller/*` and `service/JdbcGeneralUserService.java`; no ORM | — |
| C7 | Logical separation of presentation / logic / data | 3-Tier p2-p11 | **Partial** | Presentation is separate. Business rules and SQL sit together inside servlets (e.g. `ReservationServlet.java:55-155`); only the general-user path has a service layer (`JdbcGeneralUserService`). `MockGeneralUserService.java` (290 lines) is dead code — `ServiceRegistry.java:9` wires JDBC only, so there is no mock persistence at runtime. | [Eng] |
| C8 | ≥10 tables | Design report p3; Final p2 | **Met** (15) | `schema.sql:32-201` | — |
| C9 | Each table ≥10 tuples, "real-world" | Design report p3-4; Final p2 | **Not met for 2 tables** | `ROLE` 3, `SLOT_LOCK` 4 (section 5). Addresses and coordinates are not real-world (section 5). | CR |
| C10 | Workbench screenshots of every table | Final p2 | **Missing** for the final schema | The design-report PDF has screenshots of the October data; the seed has changed since. | ME |
| C11 | Public GitHub repo titled `CS157A-team#` | "Contributing to GitHub" slides | Public: **met**. Name: **not met** | Name is `CS157a---Project-Team-3` | CR |
| C12 | Professor added as collaborator | "Contributing to GitHub" slides | **Likely met** | Collaborators: `Mike-CS157A` ("Mike-CS157A Fall 2026"), `RishilPatel05`, `StanchPillow55`, `Spiriteran`. Pending invitations could not be listed (403, not admin). Identity of `Mike-CS157A` as the instructor's account is inferred from its name. | ME |
| C13 | Every student contributes code; GitHub shows it | Syllabus p5; Final p5 | **At risk** (attribution, not necessarily work) | Section 8 | CR |
| C14 | Meeting minutes and reports stored in GitHub | Syllabus ("all project artifacts including … meeting minutes, and report documents MUST be stored in GitHub") | **Not met** | No minutes or report PDFs in the repo; the four working docs are git-ignored | CR |
| C15 | Final report sections | Final p2-3 | **Not started in repo** | Section 9 | ME |
| C16 | `Team3_Project.zip`: report PDF, exported MySQL DB, all source | Final p3 | **Not prepared** | No export or zip exists | ME |
| C17 | Demo: all attend; each demos own code; show table changes and all ERD tables | Final p4-5 | **Feasible** | Section 9 | — |
| C18 | Normalization to BCNF expected | Syllabus ("to the level of BCNF is expected") | **Mostly met** | Section 4.6 | DD |
| C19 | AI-generated work | Syllabus p3 ("AI-generated homework answers will not be accepted"; verbal verification) | **Unclear for the project** | Section 8.4 | SD — ask the instructor |

---

## 3. Functional requirements: registry, numbering migration, traceability

### 3.1 Sources and the duplicated FR-6

The team's requirement document (Proposal + Functional Requirements PDF, copy "(5)", pp. 4-10) has **no FR numbers**. Numbers were introduced later in agent-assisted repo docs, and collided:

| Old number | Meaning A | Where | Meaning B | Where |
|---|---|---|---|---|
| **FR-6** | Explore map facility locations | `PROJECT_PLAN.md:121`, `functional_requirements.sql:103`, `FunctionalRequirementServlet.java:102,169` | Account registration, verification, 2FA, sign-in | `GENERAL_USER_SQL_PROPOSAL.md:9` (commit `3d2a996`), `CODE_EXPLANATION.md:83`, `AuthServlet.java:24` |
| FR-7..FR-10 | Preferences, favorites, RSVP, comments | `CODE_EXPLANATION.md:100-155` | — | — |

**Proposed migration** (does not rename code until the team approves; old labels stay as aliases in the report):

| Old | New |
|---|---|
| FR-1..FR-5 (guest) | FR-01..FR-05 |
| FR-6 (map) | FR-06 |
| FR-6 (auth) | FR-08 register/verify, FR-09 sign in/out, FR-10 2FA |
| FR-7 preferences | FR-12 |
| FR-8 favorites | FR-13 |
| FR-9 RSVP | FR-14 |
| FR-10 comments | FR-15, FR-16 |
| (unnumbered) reservation and admin items | FR-18..FR-32 |

Also rename in code comments only after approval: `AuthServlet.java:24`, `FunctionalRequirementServlet.java:40-169`.

### 3.2 Registry FR-01..FR-32

Source column: `P5:p#` = team Proposal + FR PDF copy (5), page. "Required" = stated as a capability in the human-written document; "Reach" = the document itself labels it reach. **Status** is from running code unless marked (code).

| FR | Name | Actor | Source | Scope | Status |
|---|---|---|---|---|---|
| FR-01 | Search and filter facilities by type, location, availability | Guest+ | P5:p4, p9 | Required | **Partial**: city and type only; no availability filter |
| FR-02 | View space details (description, open/occupied/closed/reservable, hours, rules, prices "when available") | Guest+ | P5:p4, p9 | Required | **Partial**: no description, hours or rules columns |
| FR-03 | View current and future availability by slot; select date/time | Guest+ | P5:p9 | Required | **Partial**: list per space; no date/time picker; `fr=3` also returns past slots as `AVAILABLE` (probe P7) |
| FR-04 | View public events; never private details | Guest+ | P5:p4, p9-10 | Required | **Listing met**; **private protection broken** elsewhere (FR-07) |
| FR-05 | Open-play / pay-to-play / reservation-only labels with prices | Guest+ | P5:p4 (guest text) vs P5:p7 ("Reach: map includes…") | **SD** (conflicting labels) | Met |
| FR-06 | Interactive map on Explore (not Home, per professor's feedback) | Guest+ | P5:p4, p9; `PROJECT_PLAN.md:84-86` | Required | **Partial**: markers and popups; no open/occupied status on map |
| FR-07 | Guest restrictions: no edit, no comment, no private details or reservee data | Guest | P5:p4, p9-10 | Required | **Defect**: guests read attendee e-mails of a PRIVATE event (P3) |
| FR-08 | Register with e-mail verification | General | P5:p4, p10 | Required | Met (demo code shown on screen) |
| FR-09 | Sign in / sign out, sessions | General+ | P5:p10 | Required | Met; **second sign-in path is insecure** (D1) |
| FR-10 | 2FA with U.S. phone | Reservation (P5:p4 vs p10 says all) | P5:p4, p7, p10 | Required; **SD** who needs it | **Simulated**: the code is returned in the login response (P3 log). AE? |
| FR-11 | Manage profile/account information | General+ | P5:p5, p9-10 | Required | **Partial**: phone, billing; cannot change e-mail or password |
| FR-12 | Preferences: default city, sport, map radius, notifications, calendar view | General+ | P5:p9 (GUI, required) vs P5:p5, p7 ("reach") | **SD** | **Defect**: `profile.html` and `/api/user/preferences` disagree on field names (e2e A7 xfail); no validation (P10 stored `map_radius=-5`, `notify_pref=BOGUS`); only default city has any effect |
| FR-13 | Save / list / remove favorite spaces | General+ | P5:p5, p9-10 | Required | Met (P8) |
| FR-14 | Join / leave public events (RSVP) | General+ | P5:p5, p10 | Required | Met for public; **accepts PRIVATE events** (P3) |
| FR-15 | Comment on public events/discussions "if enabled" | General+ | P5:p5, p9-10 | Required | **Partial**: no enable/disable setting (no column); **accepts PRIVATE and cancelled events** (P3, P7) |
| FR-16 | Delete own comment | General+ | `db_model_design.md` CRUD matrix (agent doc) | **SD** (not in P5) | Met; others' comments untouched (P8) |
| FR-17 | General user cannot reserve or edit facility data | General | P5:p5, p10 | Required | Met (P4: 403) |
| FR-18 | Reservation eligibility: verified e-mail, 2FA, billing, payment placeholder | Reservation | P5:p4, p8 | Required | Met on both booking APIs (e2e regressions; P5 403) |
| FR-19 | Manage billing/payment placeholder | Reservation | P5:p4 ("front-end only, reach") | **Reach** per P5 | Partial (`ReservationServlet.java:274` update) |
| FR-20 | Temporary slot lock during booking | Reservation | P5:p4, p8-9 | Required | Met (5-minute hold; P6) |
| FR-21 | Reject second concurrent attempt | Reservation | P5:p9 | Required | Met: 5/5 parallel races ended with one 200, one 409, one lock row (P6b; e2e A9) |
| FR-22 | Confirm reservation; confirmation output | Reservation | P5:p9 | Required | Met; another user's lock id is refused (P6) |
| FR-23 | View own current/future reservations | Reservation | P5:p6 | Required | Met |
| FR-24 | Edit (move) own reservation | Reservation | P5:p6 | Required | **Partial**: user types a raw slot id |
| FR-25 | Cancel own reservation; availability restored | Reservation | P5:p6 | Required | **Partial**: slot is freed, but the event, its participants and comments stay, and new comments are still accepted (P7) |
| FR-26 | One event per reservation, public/private, edit own | Reservation | P5:p4, p6, p10 | Required | Met (DB unique + e2e A10) |
| FR-27 | Upload images with type/size limits | Reservation | P5:p4, p10 (required) vs P5:p7 ("Reach: … image support") | **SD** | **Missing**: `IMAGE` table only; no upload code; seed file paths point to files that do not exist |
| FR-28 | Admin CRUD cities, facilities, spaces (deactivate) | Admin | P5:p6, p9-10 | Required | **Partial**: no city management; facility create only; space create/update/deactivate |
| FR-29 | Admin manages time slots/availability, overlap prevention, override | Admin | P5:p6, p10; `PROJECT_PLAN.md:100-103` | Required | **Partial**: `/api/admin/slots` creates with overlap check (P9) but `admin.html` uses `/api/admin-console`, which cannot create slots |
| FR-30 | Admin views/cancels/edits reservations | Admin | P5:p6, p10 | Required | **Partial**: view and cancel; no edit/override |
| FR-31 | Admin assigns/revokes roles, manages users | Admin | P5:p6, p10 | Required | **Partial**: API only (`/api/admin/users/role`), no UI, no suspend (no `account_status` column) |
| FR-32 | Moderate events/comments; view system logs; log logins, reservations, admin changes | Admin | P5:p6, p10 | Required | **Partial**: edits events, deletes comments; logs bookings and admin changes (P6, P9); **no login logging, no log viewer, no event delete** |

**Reach features in P5 not counted as required:** reservation horizon limit and cancellation-to-open-play default (p6), inviting users to private events (p6), history of events/reservations/attendance (p6), finance handling (p7), DMs (p7). Do not add these to scope silently.

**Security and other non-functional requirements** (P5:p10) are tracked in the discrepancy register, not as FRs: hashing, HTTPS/TLS, secure cookies, session expiry, input validation, SQL injection/XSS protection, file validation, automatic lock release.

### 3.3 Traceability detail

SQL statements are quoted from source; line numbers refer to `src/main/java/com/cityrecreation/` unless a top-level file is named. "Tables" lists the affected relations; S/I/U/D = SELECT/INSERT/UPDATE/DELETE.

| FR | Preconditions | Inputs | Process → Outputs | SQL / tables | Front end | Back end | Constraints | Test evidence |
|---|---|---|---|---|---|---|---|---|
| 01 | none | city, space type | join active facilities and spaces → result list | S: `CITY⋈FACILITY⋈SPACE` | `explore.html`, `js/fr-api.js` | `controller/FunctionalRequirementServlet.java:40-50` | `is_active` filters | e2e A1 |
| 02 | none | space id | one space with facility and city → detail card | S: `SPACE⋈FACILITY⋈CITY` | `explore.html` | `FunctionalRequirementServlet.java:52-60` | — | e2e A1 |
| 03 | none | space id | slots with CONFIRMED reservation or live lock shown OCCUPIED → slot list | S: `TIME_SLOT ⟕ RESERVATION ⟕ SLOT_LOCK` | `availability.html` | `FunctionalRequirementServlet.java:62-71` | no future filter | e2e A1, past-slot test; P7 |
| 04 | none | — | public events on CONFIRMED reservations → event list | S: `EVENT⋈RESERVATION⋈TIME_SLOT⋈SPACE⋈FACILITY` | `events.html`, `home.html` | `FunctionalRequirementServlet.java:73-83`, `HomeServlet.java:51` | `visibility='PUBLIC'` | P1; e2e A3 |
| 05 | none | — | CASE label per access mode | S: `SPACE⋈FACILITY⋈CITY` | `explore.html` | `FunctionalRequirementServlet.java:85-100` | `chk_space_access_mode` | e2e A1 |
| 06 | none | city | facilities with coordinates → Leaflet markers | S: `FACILITY⋈CITY⋈SPACE` | `explore.html` | `FunctionalRequirementServlet.java:102-112` | lat/long not null | e2e A2, Fremont test |
| 07 | none | event id | guest reads comments/participants | S: `COMMENT`, `EVENT_PARTICIPANT` | `events.html` | `EventServlet.java:137, 194` (no visibility filter) | none | **P3 fails** |
| 08 | none | e-mail, password, phone, role | insert user, demo verification code → verified flag | I/U: `USER` | `register.html`, `js/auth.js` | `AuthServlet.java`, `service/JdbcGeneralUserService.java:60-103` | `email` UNIQUE | e2e A4 |
| 09 | account | e-mail, password | PBKDF2 check, session | S: `USER⋈ROLE` | `login.html` | `AuthServlet.java`; **also** `UserServlet.java:196-216` (plain compare) | — | e2e A4, A13; P2 |
| 10 | 2FA account | code | compare to session code | — | `login.html` | `AuthServlet.java:147-154, 271-277` | code disclosed in response | e2e A5 |
| 11 | signed in | phone, billing | update | U: `USER` | `profile.html` | `ReservationServlet.java:274` | — | (code) |
| 12 | signed in | 5 preferences | upsert | I/U: `PREFERENCE` (`ON DUPLICATE KEY UPDATE`) | `profile.html` | `UserServlet.java:267`; `JdbcGeneralUserService.java:195` | PK = user_id; no CHECKs | e2e A7 xfail; P10 |
| 13 | signed in | space id | insert ignore / delete | I/D/S: `USER_FAVORITE` | `explore.html`, `favorites.html` | `UserServlet.java:140, 292, 328` | composite PK | e2e A6; P8 |
| 14 | signed in | event id, status | upsert or delete | I/U/D: `EVENT_PARTICIPANT` | `events.html` | `EventServlet.java:165-189` | `chk_participant_status` | e2e A6; P3 |
| 15 | signed in | event id, body | insert | I: `COMMENT` | `events.html`, `discussions.html` | `EventServlet.java:217-238` | none on visibility | e2e A6; P3, P7 |
| 16 | owner | comment id | delete images then comment | D: `IMAGE`, `COMMENT` | `events.html`, `discussions.html` | `EventServlet.java:111-119` | owner in WHERE | P8 |
| 17 | general user | — | role check → 403 | — | `reservations.html` | `BookingServlet.java:50, 165`; `ReservationServlet.java:55-74` | — | P4; e2e A11 |
| 18 | reservation user | — | eligibility check in transaction | S: `USER⋈ROLE` | `reservations.html`, `availability.html` | `ReservationServlet.java:55-74` | app rule | e2e `test_each_eligibility_requirement` ×6; P5 |
| 19 | reservation user | billing, payment stub | update | U: `USER` | `availability.html` | `ReservationServlet.java:274` | — | e2e setup-form test |
| 20 | eligible | slot id | `SELECT … FOR UPDATE` on slot, delete expired/own lock, insert lock | S/D/I: `TIME_SLOT`, `SLOT_LOCK` | `reservations.html`, `availability.html` | `ReservationServlet.java:49-108`; `BookingServlet.java:60-68` | `SLOT_LOCK.slot_id` UNIQUE | P6, P6b; e2e A9 |
| 21 | as 20 | slot id | second attempt → 409 | as 20 | — | `ReservationServlet.java:92-95` | UNIQUE + row lock | P6b (5/5) |
| 22 | own live lock | lock id | re-check, insert reservation, delete lock, log | I: `RESERVATION`, `SYSTEM_LOG`; D: `SLOT_LOCK` | `reservations.html` | `ReservationServlet.java:111-127`; `BookingServlet.java:70-84` | `uk_active_slot` | P6; e2e A8 |
| 23 | signed in | — | list | S: `RESERVATION⋈TIME_SLOT⋈SPACE⋈FACILITY` | `reservations.html` | `BookingServlet.java:148-151` | — | e2e A8 |
| 24 | own future reservation | reservation id, new slot id | lock both, update slot, free old | U: `RESERVATION`, `TIME_SLOT`; D: `SLOT_LOCK`; I: `SYSTEM_LOG` | `reservations.html` | `BookingServlet.java:86-105` | future check | e2e A8, started-reservation test |
| 25 | own reservation | reservation id | status CANCELLED, free slot, log | U: `RESERVATION`, `TIME_SLOT`; D: `SLOT_LOCK`; I: `SYSTEM_LOG` | `reservations.html` | `ReservationServlet.java:139-155`; `BookingServlet.java:107-114` | generated `active_slot_id` | P7; e2e A8 |
| 26 | own CONFIRMED reservation | title, description, visibility | insert-select / update / delete | I/U/D: `EVENT` | `my-events.html` | `MyEventsServlet.java:50-63` | `EVENT.reservation_id` UNIQUE | P7; e2e A10 |
| 27 | — | file | — | `IMAGE` | — | none | `chk_image_association` | C5 only (DB) |
| 28 | admin | facility/space fields | insert/update | I/U: `FACILITY`, `SPACE` | `admin.html` | `AdminConsoleServlet.java:66-81`; `AdminServlet.java:123, 153` | — | e2e A12 |
| 29 | admin | space, start, end | overlap SELECT then insert; status update | S/I/U: `TIME_SLOT` | `admin.html` (status only) | `AdminServlet.java:183-224`; `AdminConsoleServlet.java:106` | `chk_timeslot_*`, `uk_space_time` | P9; e2e A12 |
| 30 | admin | reservation id | cancel and free | U: `RESERVATION`, `TIME_SLOT` | `admin.html` | `AdminConsoleServlet.java` → `ReservationServlet.cancelAndFree` | — | e2e admin-cancel test |
| 31 | admin | user id, role id | update role | U: `USER`; I: `SYSTEM_LOG` | none | `AdminServlet.java:51, 109-114` | `chk_role_name` | (code) |
| 32 | admin | event/comment id | update event, delete comment, log | U: `EVENT`; D: `IMAGE`, `COMMENT`; I: `SYSTEM_LOG` | `admin.html` | `AdminConsoleServlet.java:94-112`; `AdminServlet.java:243` | — | P9; e2e log tests |

**Actual contributor** per FR is in section 8.2 (git evidence), because several FRs passed through more than one author.

---

## 4. Written design vs ERD vs repository DDL vs running schema

Sources compared: **D** = written design ("DB Model & Design" section of the Team 3 PDF, copy (4) pp. 9-14, human-written, latest); **E** = ERD image in the same PDF p. 1 (draw.io source not found anywhere on this machine: `mdfind -name .drawio`); **S** = `schema.sql`; **L** = running `city_recreation` DDL dumped before the incident (`audit/evidence/live_ddl.sql`). `db_model_design.md` (git-ignored, markdown, likely agent-written; source tier 6) is cited only where it adds claims.

**L = S** structurally for all 15 tables (same columns, types, CHECKs, UNIQUEs, no `ON DELETE` clauses). The live **data** was an older seed (section 0).

### 4.1 Attribute-level comparison

| Item | D (written) | E (ERD) | S / L (DDL) | Finding |
|---|---|---|---|---|
| Payment | `payment_method_stub` | `payment_info` | `payment_method_stub VARCHAR(100)` | ERD drift. Fix ERD. DD |
| Billing | `billing_address` | `billing_add` | `billing_address VARCHAR(255)` | ERD drift. DD |
| Lock expiry | `expires_at` | `expire_at` (as drawn) | `expires_at DATETIME NOT NULL` | ERD drift. DD |
| `USER.created_at` | absent | **drawn on the `favorites` relationship**, not on USER | absent on USER; present on `USER_FAVORITE` | `db_model_design.md:68` claims `USER.created_at` exists; it does not. DD |
| Favorite `created_at` | junction has only `(user_id, space_id)` (D p14) | relationship attribute `created_at` | `USER_FAVORITE.created_at NOT NULL DEFAULT CURRENT_TIMESTAMP` | D omits an attribute E and S have. Add to D. DD |
| `CITY.state` | `CHAR(2) NOT NULL` | **missing** | present | ERD omits. DD |
| `TIME_SLOT.status` default | `'available'` lower-case (D p10) | — | `'AVAILABLE'` + CHECK | Case mismatch in D. DD |
| `TIME_SLOT.status = RESERVED` | allowed | — | allowed by CHECK; code never writes it now (`ReservationServlet.java:129-133` only clears it) | Second source of truth (`PROJECT_PLAN.md:63-67`). SD |
| `SPACE.access_mode` | VARCHAR, three values | — | NOT NULL + CHECK | S stricter; fine |
| `PREFERENCE.notify_pref`, `calendar_view` | value lists | — | no CHECK (C9 accepted `BOGUS`) | `db_model_design.md:77-78` says "constrained"; not enforced. CD (DB) |
| `SPACE.price` | DECIMAL(10,2) default 0 | — | no `price >= 0` CHECK (C15 accepted −5) | [Eng] |
| `SLOT_LOCK` | `created_at`, `expires_at` | drawn | no `expires_at > created_at` CHECK (C16 accepted) | [Eng] |
| `RESERVATION.active_slot_id` | generated, UNIQUE | not drawn (derived) | generated STORED, `uk_active_slot` | Matches D. Show as derived attribute in ERD (optional). |
| Description/hours/rules | promised by P5 GUI | absent | absent | FR-02 gap. SD |
| `EVENT.comments_enabled` | "comment if enabled" | absent | absent | FR-15 gap. SD |
| `USER.account_status` | admin "deactivate" users (P5) | absent | absent | FR-31 gap. SD |
| Referential actions | not specified in D | — | none (default RESTRICT) | `db_model_design.md:182-195` specifies CASCADE (Preference→User, Space→Facility, Event→Reservation, Slot_Lock→*) and SET NULL (System_Log→User, Preference→City). **None exist**: C11-C14 all refused. DD (agent doc) / SD |

### 4.2 Investigated rules

| Rule | D | DB enforcement (S) | App enforcement | Verified |
|---|---|---|---|---|
| Optional default city | nullable FK | `PREFERENCE.default_city_id` nullable FK | — | yes |
| ≤1 preference per user | PK = user_id | `PREFERENCE` PK `user_id` | upsert | C6 refused duplicate |
| ≤1 active lock per slot | UNIQUE(slot_id) | `SLOT_LOCK.slot_id UNIQUE` | — | C3 refused; P6b one row per race |
| Transactional lock expiry | delete expired before acquiring | none | `holdSlot` deletes expired/own lock inside a READ COMMITTED transaction after `SELECT … FOR UPDATE` on the slot (`ReservationServlet.java:49-108`) | P6b. Expired locks remain stored until that slot is next touched (seed has 4 expired locks); all reads filter `expires_at > NOW()` |
| ≤1 CONFIRMED reservation per slot, keep cancelled | generated column + UNIQUE | `active_slot_id` + `uk_active_slot` | also checked in app | C4 refused, C4b accepted |
| ≤1 event per reservation | UNIQUE | `EVENT.reservation_id UNIQUE` | insert-select | C8 refused |
| Image XOR | CHECK | `chk_image_association` | no upload code | C5, C5b refused |
| Overlapping slots | app must check | only exact duplicates (`uk_space_time`) | `/api/admin/slots` overlap SELECT | C2b **partial overlap accepted by DB**; P9 refused by API; `/api/admin-console` cannot create slots |
| Cancellation effects | D p11: cancelled reservation kept for history | status change only | slot freed; **event, RSVPs, comments untouched; comments still accepted** | P7 |
| PREFERENCE as weak entity | "weak entity", identifying `has` (E: double box, double diamond) | PK = owner's key; FK has no `ON DELETE CASCADE` | — | Valid 1:0..1 weak-entity mapping (no partial key needed). Owner deletion is blocked, not cascaded (C12). DD |
| M:N → junction tables | `USER_FAVORITE`, `EVENT_PARTICIPANT` | composite PKs, both FKs | — | correct |

### 4.3 ERD notation issues (from the image; resolution limits certainty)

1. `Reservation —books— TimeSlot` has arrowheads at **both** ends (1:1). D says 1 slot : 0..N reservations historically. Fix to N:1.
2. `User —has— Preference`: must read 1 : 0..1 (`PROJECT_PLAN.md:41-43` reports the drawing uses the "many" style; the PDF render is too small to confirm the connector style). ME
3. `Preference —Prefers— City` should be N:0..1 (many preferences may name one city; optional). The connector is drawn to City; anchoring could not be verified without the draw.io file. ME
4. `Event —attends— User` shows a **double line** (total participation) on Event — implies every event must have participants. Should be partial.
5. No XOR annotation between `shown in` (Event) and `attached` (Comment).
6. Entities `User`, `TimeSlot`, `Space`, `Reservation`, `Event`, `Comment` are drawn several times across fragments. Allowed in draw.io, but the professor asked for an ERD that "matches" the tables; one connected diagram is easier to defend.
7. `CITY.state` missing; attribute name drift (4.1).

### 4.4 Proposed ERD correction register (nothing changed yet)

| ID | Change | Basis | Class |
|---|---|---|---|
| E1 | Rename `payment_info`→`payment_method_stub`, `billing_add`→`billing_address`, `expire_at`→`expires_at` | D, S | DD |
| E2 | Add `CITY.state` | D, S | DD |
| E3 | `books`: TimeSlot 1 — 0..N Reservation; note "≤1 CONFIRMED" | D p13 | DD |
| E4 | `has`: User 1 — 0..1 Preference (identifying) | D p13 | DD |
| E5 | `Prefers`: Preference N — 0..1 City | D p11 | DD |
| E6 | `attends`: partial participation on Event | D p14 | DD |
| E7 | XOR arc or note on Image's two relationships | D p12 | DD |
| E8 | Keep `created_at` on `favorites`; add it to D's junction description | S | DD |
| E9 | Optionally show `active_slot_id` as a derived attribute | D p11 | [Eng] |
| E10 | Merge duplicated entity boxes into one connected diagram | Final p4 "Show all tables that match to your ERD" | [Course-adjacent] |
| E11 | Decide, then add or drop: `SPACE.description/hours/rules`, `EVENT.comments_enabled`, `USER.account_status` | P5 GUI text | SD |

### 4.5 Proposed DDL corrections (not applied)

`notify_pref`/`calendar_view` CHECKs; `price >= 0`; `expires_at > created_at`; decide referential actions per entity and write them in D; decide whether `RESERVED` stays in `chk_timeslot_status`.

### 4.6 Functional dependencies and normalization

All tables have a single-attribute surrogate key or a composite key whose non-key attributes depend on the whole key (`EVENT_PARTICIPANT`, `USER_FAVORITE`). Points to explain in the report rather than defects:

- `RESERVATION.active_slot_id` is functionally determined by `(slot_id, status)` — a derived, stored column. It does not create an update anomaly because MySQL maintains it.
- `TIME_SLOT.status = RESERVED` would duplicate a fact derivable from `RESERVATION` (anomaly risk). The code no longer writes it.
- `EVENT → RESERVATION → TIME_SLOT → SPACE` chains are FKs, not transitive non-key dependencies.
- Candidate keys beyond the PK: `USER.email`, `ROLE.role_name`, `EVENT.reservation_id`, `SLOT_LOCK.slot_id`, `(space_id,start_time,end_time)` — all declared UNIQUE, so BCNF holds for the declared FDs.
- Hidden semantic FD worth stating: `(FACILITY.address) → (latitude, longitude)` within a facility row only; no cross-row redundancy.

---

## 5. Per-table row counts (Course: ≥10 tables, each ≥10 tuples)

| Table | Pre-incident live DB | `schema.sql` seed | ≥10? | Notes |
|---|---|---|---|---|
| CITY | 10 | 10 | yes | Campbell has no facility; Fremont/Los Gatos gained spaces in the new seed |
| FACILITY | 10 | 10 | yes | **Coordinates are not real**: six non-San-Jose facilities sit inside San Jose (e.g. "Mitchell Park", Palo Alto, at 37.32,−121.85). Addresses are placeholders ("100 Main St"). |
| SPACE | 10 | 12 | yes | |
| TIME_SLOT | 10 (all in Oct 2026, **past**) | 17 (1 past by design; relative to load date) | yes | New seed dates move with the load day, so screenshots will show different dates each reload |
| SLOT_LOCK | **4** | **4** | **no** | All 4 expired. By design SLOT_LOCK holds only active locks, so 10 rows would mean 10 people mid-checkout. |
| ROLE | **3** | **3** | **no** | Only three real roles exist. Do **not** invent roles. |
| USER | 10 | 10 | yes | |
| PREFERENCE | 10 | 10 | yes | |
| RESERVATION | 10 | 10 | yes | **7 of 10 rows belong to users who fail the eligibility rule**, including 3 CONFIRMED: res 1 (user3, no 2FA/billing), 2 (user7, no billing), 3 (admin user8, no billing), 5 (**GENERAL_USER** user10). Seed contradicts FR-17/FR-18. |
| EVENT | 10 | 10 | yes | Events 7-10 sit on CANCELLED reservations and remain `PUBLIC` |
| COMMENT | 10 | 10 | yes | |
| IMAGE | 10 | 10 | yes | **All 10 `file_path` values point to files that do not exist** (`src/main/webapp/images/` absent) |
| SYSTEM_LOG | 10 | 10 | yes | Seed actions such as `APPROVE_EVENT`, `UPLOAD_IMAGE` have no corresponding feature |
| USER_FAVORITE | 11 | 11 | yes | |
| EVENT_PARTICIPANT | 10 | 10 | yes | |

13 of 15 tables meet the count, so "≥10 tables with ≥10 tuples" is satisfied **if** the instructor reads the rule as applying to ten tables; it fails if it applies to every table created. **Ask the instructor** (SD): (a) ROLE with 3 legitimate rows, (b) SLOT_LOCK as a transient table, (c) one-city scope (P5:p6 "for our use case, it is the one city") versus seed data spanning ten cities, and (d) whether placeholder addresses count as "real-world tuple instances".

Broken references: none (all FKs enforced; checked by the queries in `audit/evidence/audit_integrity.txt`). Overlapping seed slots: none.

---

## 6. Constraint and functional test evidence

### 6.1 Database constraints (isolated `city_recreation_audit`; `audit/evidence/constraints.sh`, results in `constraint_results.txt`)

| ID | Statement | Expected | Observed |
|---|---|---|---|
| C1 | slot with end < start | reject | `ERROR 3819 chk_timeslot_time` |
| C2 | exact duplicate slot | reject | `ERROR 1062 uk_space_time` |
| C2b | partially overlapping slot | app must reject | **accepted by DB** |
| C3 | second lock on one slot | reject | `ERROR 1062 slot_lock.slot_id` |
| C4 | second CONFIRMED reservation on one slot | reject | `ERROR 1062 uk_active_slot` |
| C4b | extra CANCELLED reservation on that slot | accept | accepted |
| C5 / C5b | image with neither / both parents | reject | `ERROR 3819 chk_image_association` ×2 |
| C6 | second preference for a user | reject | `ERROR 1062 preference.PRIMARY` |
| C7 | facility with unknown city | reject | `ERROR 1452` |
| C8 | second event on one reservation | reject | `ERROR 1062 event.reservation_id` |
| C9 | `notify_pref='BOGUS'` | reject per `db_model_design.md` | **accepted** |
| C10 | role `GUEST` | reject | `ERROR 3819 chk_role_name` |
| C11-C14 | delete user / event / city with children | per `db_model_design.md`: RESTRICT, CASCADE or SET NULL | all **refused** (`ERROR 1451`) — no cascades or SET NULL exist |
| C15 | negative price | — | accepted |
| C16 | lock expiring before creation | — | accepted |

`constraint_tests.sql` itself only contains setup INSERTs; the failing cases are commented out, so running the file proves nothing by itself, and its setup **adds rows** (including a CONFIRMED reservation by GENERAL_USER user1). `PROJECT_PLAN.md:28` tells people to run it against `city_recreation`, which would pollute the demo data. DD

### 6.2 E2E suite (`python3 -m pytest e2e`, disposable `city_recreation_e2e`, Tomcat 11 on :8081)

Command (Homebrew client first on `PATH`; installed headless shell):

```bash
E2E_CHROMIUM=$(ls -d ~/Library/Caches/ms-playwright/chromium_headless_shell-1255/*/chrome-headless-shell) PATH=/opt/homebrew/opt/mysql/bin:$PATH python3 -m pytest e2e -q -rA
```

Result: **46 passed, 1 xfailed** in 59.6 s (`audit/evidence/e2e_run.txt`). The xfail is A7 (profile preferences). A first run without `E2E_CHROMIUM` errored on all 46 tests because Playwright's expected browser build was missing. Limitations: the suite and the code it tests were written by the same contributor in the same commits (`d87a824`), so it is regression evidence, not independent verification; it does not cover private-event protection or `/api/user/register`.

### 6.3 Live probes (private Tomcat 11 on :8082 → `city_recreation_audit`; `audit/evidence/probe.sh`, full log `probe_results.txt`)

Each row shows the user input, the GUI-equivalent HTTP request, the SQL location, and the table state before/after as captured in the log.

| ID | Operation | Input → response | SQL (source) | Before → after | Expected vs observed |
|---|---|---|---|---|---|
| P1 | **SELECT** public events | guest `GET api/fr?fr=4` → 200, events 1,2,5,6 | `FunctionalRequirementServlet.java:73-83` | EVENT has 2 PRIVATE, 4 on cancelled | private and cancelled excluded ✔ |
| P2 | **INSERT** user via second registration path | `POST api/user/register {"role_id":3}` → 201 | `UserServlet.java:155-185` | USER 10 → 11; new row `role_id=3`, `password_hash='pw-probe-1'` (plain text), `email_verified=1` | **✘ Critical.** Then `POST api/user/login` → `role_name: ADMIN`; `GET api/admin/users` → 200 with all users; `GET api/admin-console` → 200 |
| P3 | **INSERT** on PRIVATE event 3 | user1 `POST api/events/comments`, `POST api/events/rsvp` → 201, 200 | `EventServlet.java:230`, `:180` | COMMENT/EVENT_PARTICIPANT for event 3: 0 → 1 each | **✘** should refuse. Signed-out `GET api/events/participants?event_id=3` → 200 with the attendee's **e-mail** |
| P4 | role restriction | general user1 lock on both booking APIs | `BookingServlet.java:50`; `ReservationServlet.java:55-74` | no rows | 403 ✔ |
| P5 | eligibility | user3 (no 2FA/billing/payment) lock | `ReservationServlet.java:55-74` | no rows | 403 with missing items ✔ |
| P6 | **INSERT/DELETE** lock, ownership | user2 lock → 200 (`lock_id 5`); admin1 lock same slot → 409; admin1 confirm user2's lock → 409; user2 confirm → 201 | `ReservationServlet.java:99-127` | SLOT_LOCK slot 13: 0 → 1 → 0; RESERVATION +1 CONFIRMED (`active_slot_id 13`); SYSTEM_LOG +`BOOKING_CONFIRM` | ✔ |
| P6b | concurrency | 5 rounds of two parallel lock requests | same | exactly 1 lock row each round | one 200 + one 409 each time ✔ |
| P7 | **UPDATE** cancel | create event 11 on reservation 11, RSVP + comment, cancel → 200 | `ReservationServlet.java:139-155` | RESERVATION 11 CONFIRMED→CANCELLED, `active_slot_id`→NULL; slot 13 AVAILABLE; EVENT 11 still PUBLIC; 1 participant, 1 comment remain | slot freed ✔; **comment after cancel accepted (201) ✘** |
| P8 | **DELETE** favorite / comment | add then `DELETE api/user/favorites?space_id=5`; user2 deletes user1's comment; user1 deletes own | `UserServlet.java:140`; `EventServlet.java:111-119` | USER_FAVORITE 3→2 rows; other's delete `deleted:0`; own delete `deleted:1` | ✔ (non-owner gets 200 with `deleted:0`, not 403 — [Eng]) |
| P9 | admin slot create + overlap | create 10:00-11:00 → 201; create 10:30-11:30 → 409; user2 `GET api/admin/users` → 403 | `AdminServlet.java:183-196` | TIME_SLOT +1; SYSTEM_LOG +`CREATE_SLOT` | ✔ |
| P10 | **UPDATE** preferences validation | `map_radius:-5, notify_pref:BOGUS, calendar_view:YEAR` → 200 | `UserServlet.java:267` | PREFERENCE user1 stored as sent | **✘** no validation |

GUI screenshots were not captured (the probes used HTTP with the same requests the pages send). The e2e suite drives the real pages for the ✔ journeys.

---

## 7. Architecture compliance findings

| ID | Finding | Evidence | Class |
|---|---|---|---|
| A1 | No JSP anywhere; the professor's CS157A pattern is JSP on Tomcat | `find src -name '*.jsp'` → none; 3-Tier p13-14 | CR |
| A2 | JSON-over-HTTP API consumed by `fetch()` from static pages — the decoupled style p14 contrasts with JSP, using HTTP verbs on resource paths | `@WebServlet("/api/…")` ×11; `doDelete` in `UserServlet.java:120`, `EventServlet.java:86`; `fetch(…, {method:'DELETE'})` in `favorites.html:118`, `events.html:275`, `discussions.html:196` | CR — **ask the instructor** whether plain servlets returning JSON count as the forbidden "REST API". Do not rewrite before the answer. |
| A3 | No Spring Boot, JPA, Hibernate, JAX-RS | `grep` over `src`, `pom.xml` | Met |
| A4 | Explicit SQL in JDBC `PreparedStatement` | section 3.3 | Met |
| A5 | Two parallel API stacks for the same features: `/api/booking` + `/api/admin-console` + `/api/my-events` (used by pages) and `/api/reservations/*` + `/api/admin/*` (mostly unused by pages) | page→endpoint map in `audit/evidence` (grep) | [Eng]; demo confusion risk |
| A6 | Two login implementations: `AuthServlet` (PBKDF2, 2FA) and `UserServlet` `/api/user/login` (plain-text compare, no 2FA) and `/api/user/register` (client-chosen role) | `UserServlet.java:155-216` | CD (security) |
| A7 | Business logic mixed into servlets; service layer only for general users; `MockGeneralUserService` unused | `ServiceRegistry.java:9` | [Eng] |
| A8 | Tomcat 9 (default `catalina`) cannot run the jakarta WAR; setup docs still say Tomcat 9/javax | `PROJECT_PLAN.md:18, 148-149` | DD; reproducibility |

If the instructor rules the current shape non-compliant, the lowest-risk path is to keep the servlets and SQL and render pages through JSP views (servlet forwards to `.jsp` with request attributes) for the demo-critical flows. That is a remediation option only.

---

## 8. Individual contribution evidence

### 8.1 Accounts

| Person (from proposal cover) | GitHub login(s) seen in commits |
|---|---|
| Andrew Song | `Spiriteran`, `spiriteran`, "Andrew Song" (same account owns the repository) |
| Bradley Haraguchi | `StanchPillow55` |
| Rishil Patel | `RishilPatel05`, "Rishil Patel" (web merges) |

E-mail addresses in commit metadata are not reproduced here.

### 8.2 Evidence matrix

| Contributor | Non-merge commits (all branches) | Lines added / deleted (excl. vendor, jars, images) | Surviving lines at `Bradley` HEAD (`git blame -w -M -C -C`) | Verifiable coding work |
|---|---|---|---|---|
| StanchPillow55 | 15 | 11,014 / 2,911 | most Java/HTML; all `e2e/` | `schema.sql` (constraints design), FR-01..05 servlets/queries, general-user tier (FR-08..16 back end), reservation rules FR-18..25, admin API, e2e suite |
| Spiriteran / spiriteran / Andrew Song | 10 | 5,554 / 597 | `BookingServlet` 68, `MyEventsServlet` 46, `AdminConsoleServlet` 18, `explore.html` 187, `app.css` 147, `admin.html` 19, `reservations.html` 20 | sign-in/create-account pages (`7e780b3`), email verification and discussions (`e51b9ed`, `6e5ae72`), AdminServlet/CommunityServlet (`1bdc9d0`, `9f99332`), "changed ui + completed features" (`000e250`: Auth, Discussion, Home, Profile, Reservation, Admin servlets; UI) |
| RishilPatel05 | 3 (+2 PR merges) | 265 / 61 | `FunctionalRequirementServlet` 15, `explore.html` 32, `functional_requirements.sql` 23, `app.css` 8 | Interactive map FR-06 (`48d8850`, `3d6665f`, `ce60d40` unmerged); PRs #2, #3 |

### 8.3 Attribution findings

| ID | Finding | Evidence | Class |
|---|---|---|---|
| G1 | Teammate code re-committed under another author: `DiscussionServlet.java` (86 lines, 13 changed) and `HomeServlet.java` (78 lines, 8 changed) from Andrew's `origin/Andrew` `e51b9ed` were added in `9c1fc77` by StanchPillow55 instead of merged, so `git blame` credits Bradley for Andrew's code | `git diff e51b9ed:…DiscussionServlet.java 9c1fc77:…` | CR (attribution). Do not rewrite history; cite both commits in the report |
| G2 | Andrew's `ReservationServlet`/`AdminServlet`/`ProfileServlet` from `000e250` were renamed to `BookingServlet`/`AdminConsoleServlet`/`MyEventsServlet` inside merge `b9a5ae1`; plain `git blame` shows them as StanchPillow55's; `-M -C -C` restores partial credit | `git diff 000e250:…ReservationServlet.java b9a5ae1:…BookingServlet.java` → 3 insertions, 1 deletion | CR (attribution) |
| G3 | Rishil's coding contribution is small and confined to FR-06; syllabus: "far less contribution on coding → 0" | 8.2 | CR — not a quality judgment; the team should make sure Rishil demos and explains FR-06 code and, if time allows, owns another FR end-to-end |
| G4 | Only 3 PRs, all merged by their own authors (#1 StanchPillow55; #2, #3 RishilPatel05); most work landed by direct merge commits on `Bradley` | `gh pr list --state all` | [Eng] (slides teach PR workflow; no rule found requiring review) |
| G5 | `main` lacks 15 `Bradley` commits; the graded branch is unclear | 1 | SD — choose the submission branch |
| G6 | Per-FR assignment to teammates is not written down anywhere in the repo | — | ME (needed for demo: "demo his/her work of coding on the assigned functional requirements") |

### 8.4 AI-use questions for the instructor

Recent `Bradley` commits and the git-ignored docs (`CODE_EXPLANATION.md`, `db_model_design.md`, `MAIN_AUDIT_AND_E2E_PLAN.md`) read as agent-assisted. The syllabus forbids AI-generated **homework answers** and reserves verbal verification; it says nothing found about the project. Ask: (1) is AI-assisted coding allowed on the project, (2) must it be disclosed, and (3) how is "coding contribution" judged for AI-assisted commits. Each student must be able to explain every line they demo either way.

---

## 9. Final report and demonstration readiness

### 9.1 Report (Final p2-3)

| Section | Ready? | What exists | Gap |
|---|---|---|---|
| Cover page, team info | No | Proposal cover has names and e-mails | Reuse |
| Updated FRs with process and I/O | Partial | Section 3 of this bundle (draft) | Team approval of numbering and scope decisions |
| Corrected ERD | No | Register 4.4 | Redraw (draw.io source missing — locate it) |
| Relational schemas | Partial | `schema.sql`, D p9-14 | Reconcile D with DDL (4.1) |
| ≥10 tables × ≥10 tuples | Partial | 13/15 tables | Instructor answer on ROLE/SLOT_LOCK; fix invalid seed rows |
| Workbench screenshots of every table | No | October screenshots in design PDF | Re-take from the final DB |
| GUI + DB screenshots for SELECT/INSERT/UPDATE/DELETE | No | Probe evidence (HTTP) | Capture with Workbench before/after |
| Implementation explanation | Partial | `CODE_EXPLANATION.md` (git-ignored, stale: plain-password fallback at :94 no longer exists) | Rewrite in each member's words |
| Step-by-step setup | No | `e2e/README.md`, `PROJECT_PLAN.md:23-29` (stale: Tomcat 9) | Write Tomcat 11 + MySQL steps; note `mysql` client PATH |
| Lessons learned + features per member | No | — | Each member |
| `Team3_Project.zip` with PDF, DB export, source | No | — | `mysqldump` of the final DB |

### 9.2 Demo (Final p4-5)

| Requirement | Ready? | Note |
|---|---|---|
| All three attend | — | |
| 12 min + 2 min Q&A | No script | |
| Each demos own coding | **At risk** | G1-G3, G6 |
| Show table changes in SQL | Feasible | P6, P7, P8 flows are good live examples |
| Show all tables matching ERD | After E1-E10 | |
| Explain source code | Feasible | |
| App runs in class | Feasible | Only on Tomcat 11; Homebrew default `catalina` is Tomcat 9 |

### 9.3 Clean checkout reproducibility

Read from the repo, not executed as a fresh clone: `mvn package` + Tomcat 11 + `schema.sql` reproduce the app (the e2e harness does exactly this from a clean `target/`). Undocumented local state: Tomcat 11 location (`--skip-link` install), `DB_URL/DB_USER/DB_PASSWORD` defaults to root with **empty** password (`DatabaseUtil.java:21-22`; graders likely have a password), the `mysql` 5.7 client shadowing, Playwright browser build, and the git-ignored docs. Seed slot dates depend on the load day.

---

## 10. Discrepancy and decision register

| ID | Item | Class | Course/Eng | Source | Confidence |
|---|---|---|---|---|---|
| X0 | Audit loaded `schema.sql` into live `city_recreation` (section 0) | incident | — | this audit | Confirmed; recovery verified on a copy |
| X1 | `/api/user/register` lets anyone create an ADMIN with a plain-text password, pre-verified; `/api/user/login` grants that session | CD | Eng (P5 security: hashing, access control) | `UserServlet.java:155-216`; P2 | Confirmed live |
| X2 | Private events: anyone signed in can comment/RSVP; signed-out users read attendee e-mails | CD | Course-traceable (P5 "Cannot view private event details") | `EventServlet.java:137, 180, 230`; P3 | Confirmed live |
| X3 | Comments accepted on events of cancelled reservations; participants/comments not handled on cancel | CD/SD | FR-25 | P7 | Confirmed |
| X4 | Preferences page cannot save (field mismatch) and API has no validation | CD | FR-12 | e2e A7; P10 | Confirmed |
| X5 | No JSP; JSON API architecture | CR | Course | 3-Tier p13-14 | Confirmed; compliance needs instructor ruling |
| X6 | Repo name not `CS157A-team3` | CR | Course | GitHub slides | Confirmed |
| X7 | ROLE 3 rows, SLOT_LOCK 4 rows | CR/SD | Course | section 5 | Confirmed |
| X8 | Seed reservations by ineligible users; images missing; fake coordinates | CD | Course ("real-world") / FR-17-18 | section 5 | Confirmed |
| X9 | ERD drift and notation (E1-E7) | DD | Course | section 4 | Medium (image resolution) |
| X10 | `db_model_design.md` referential actions, `USER.created_at`, CHECKs not in DDL | DD | — | 4.1 | Confirmed |
| X11 | Image upload (FR-27) missing; required vs reach conflict in P5 | SD | Course (FRs as written) | P5:p4,p7,p10 | Confirmed |
| X12 | Preferences, access labels: required vs reach conflict | SD | — | P5:p5,p7,p9 | Confirmed |
| X13 | 2FA and e-mail verification are simulated; code returned to client | SD / AE? | P5 security | `AuthServlet.java:147-154` | Confirmed |
| X14 | Who needs 2FA (all registered vs reservation users) | SD | — | P5:p4 vs p10 | Confirmed |
| X15 | Admin can reserve (`canReserve` includes ADMIN) | SD | — | `BookingServlet.java:165`; `ReservationServlet.java:64` | Confirmed |
| X16 | Teammate code attributed to another author | CR | Course | G1, G2 | Confirmed |
| X17 | Low coding share for one member | CR | Course | G3 | Confirmed (quantity only) |
| X18 | Submission branch (`main` stale) | SD | Course | G5 | Confirmed |
| X19 | Meeting minutes/report docs not in GitHub | CR | Course (syllabus) | C14 | Confirmed |
| X20 | Duplicate API stacks; dead mock service; tracked `.class` and jar | DD/Eng | Eng | A5, A7, section 1 | Confirmed |
| X21 | No login logging, no log viewer, no session ID renewal, no HTTPS/secure cookie config | CD/Eng | P5 security/logging | MAIN plan §2 Security; code | Code-read |
| X22 | `index.html` shows a hard-coded forum preview | DD | — | `index.html:109` | Confirmed |
| X23 | Partial overlaps allowed by DB; admin console cannot create slots | CD/Eng | FR-29 | C2b; A5 | Confirmed |
| X24 | Stale docs (Tomcat 9/javax; plain-password fallback) | DD | — | `PROJECT_PLAN.md:18,148`; `CODE_EXPLANATION.md:94` | Confirmed |
| X25 | `MySQL 8.4 LTS` in proposal vs 26.7 installed | DD | — | P5:p3 | Confirmed; same technology |

### Questions for the instructor (send as one e-mail, subject starting "CS157A:")

1. Our pages are static HTML/JS that call Java servlets on Tomcat which run hand-written SQL over JDBC and return JSON. No Spring Boot, no framework. Does this count as the prohibited "REST API", or must pages be JSP?
2. ROLE has exactly 3 legitimate rows and SLOT_LOCK holds only in-progress checkout locks. Must every table have 10 rows, or 10 tables with 10 rows?
3. Our scope is one city; may the seed include ten nearby cities, and do placeholder street addresses count as real-world instances?
4. Is AI-assisted coding allowed on the project, and must it be disclosed?
5. Is the repository name `CS157a---Project-Team-3` acceptable, or must it be renamed to `CS157A-team3`?

---

## 11. Prioritized remediation plan (not implemented)

Order is by risk to the grade and the demo, with the deadline 2026-12-10. Owners are suggestions; the syllabus requires each person to code and demo their own part.

| P | Action | Fixes | Owner (suggested) | Type |
|---|---|---|---|---|
| 0 | Done: kept the current seed in local `city_recreation` (no restore) | X0 | Bradley | — |
| 1 | Send the five instructor questions today | X5, X7, X13, AI, X6 | any | Course |
| 2 | Remove or lock down `/api/user/register` and `/api/user/login` (route everything through `AuthServlet`; never accept `role_id` from the client) | X1 | Bradley | Eng (critical) |
| 3 | Enforce PUBLIC + CONFIRMED on RSVP, comment post, comment read, participant read | X2, X3 | Andrew (owns discussions) | Course-traceable FR |
| 4 | Fix the seed: eligible owners for CONFIRMED reservations; real addresses/coordinates; image files or remove IMAGE rows' bogus paths; keep relative dates | X8 | Bradley + Rishil (coordinates) | Course |
| 5 | Pick the submission branch; merge `Bradley` and `feature/interactive-map` into `main` via PRs with a teammate's review | X18, G4 | all | Course |
| 6 | Record per-FR ownership; give each member at least one end-to-end FR with SQL they can explain (e.g. Rishil: FR-06 + FR-01 availability filter; Andrew: FR-14/15/25 event lifecycle; Bradley: FR-18-24) | G3, G6, X17 | all | Course |
| 7 | Document attribution in the report (G1, G2 commit pairs) | X16 | Bradley | Course |
| 8 | Fix profile/preferences page and add validation (or DB CHECKs) | X4 | Andrew or Rishil | FR |
| 9 | ERD redraw per register E1-E11; reconcile written design with DDL | X9, X10 | all | Course |
| 10 | Decide scope items (images, comments_enabled, account_status, hours/rules); implement or mark as reach in the report — no silent promotion | X11, X12 | all | SD |
| 11 | If the instructor requires JSP: wrap demo-critical flows in JSP views over the existing servlets/SQL | X5 | all | Course (conditional) |
| 12 | Final report, Workbench screenshots, CRUD before/after screenshots, setup steps for Tomcat 11, `mysqldump`, `Team3_Project.zip` | C10, C15, C16 | all | Course |
| 13 | Put meeting minutes and report sources in the repo | X19 | any | Course |
| 14 | Clean-ups: drop `build/`, the tracked jar, the dead mock service, one of the duplicate API stacks; update stale docs | X20, X24 | any | Eng |
| 15 | Security hardening: login logging, session ID renewal, cookie flags | X21 | any | Eng |
| 16 | Peer evaluation by 2026-12-12 11:59 PM | — | each | Course |

## Evidence index

| File | Contents |
|---|---|
| `evidence/live_db.txt`, `evidence/live_ddl.sql` | Running DB before the incident |
| `evidence/recovery_check.txt` | Same queries on the replayed copy |
| `evidence/audit_integrity.txt` | Counts and integrity queries on the current seed |
| `evidence/constraints.sh`, `evidence/constraint_results.txt` | C1-C16 |
| `evidence/e2e_run.txt` | Full pytest output |
| `evidence/probe.sh`, `evidence/probe_results.txt` | P1-P10 with before/after table dumps |
| `evidence/blame.txt` | Surviving lines per author per file (plain blame) |
| `recovery/restore_city_recreation.sql` | Binlog replay of the 01:37 load (not applied) |

Course documents read (outside the repo): `~/Downloads/Project_Final Report & Demo.pdf`, `3-Tier Architecture.pdf`, `Project DB Model and DB Dessign Report.pdf`, `Contributing to GitHub.pdf`, `CS157A-01 Fall 2026- Syllabus…pdf`, `CS157A - Team 3_ Project Proposal + Functional Requirements (4).pdf` and `(5).pdf`.
