# Post-demo baseline reconciliation and regression audit

Date: 2026-12-03 (evening). Scope: audit only. No code, SQL, schema or seed was changed; nothing was merged, rebased, reset, pushed or deleted. Earlier audit records are kept as history (`TEST_MANIFEST_20261203_1335_prev.md` is the 13:30 manifest; the older run records are untouched).

This file contains no SQL. "Human-authored" below means the course rule that SQL, schema and seed are written by team members.

---

## 1. Repository and integrated-build state

| Item | State |
|---|---|
| Worktree | `bradley-dev` at `5e71f0c`. Uncommitted: `schema.sql` (two comment lines at the top deleted, by a person; not touched here) and untracked run records `20261203_152220…json`, `20261203_155834…json` |
| `bradley-dev` vs `main` (local) | 35 ahead, 0 behind. Local `main` (`9df1bea`) is stale |
| `bradley-dev` vs `origin/main` (`1491436`) | 33 ahead, **2 behind** (Rishil: `d5d7408` "Improve map availability and fix details modal", `1491436` "Add map directions and availability features"). A dry-run `git merge-tree` shows **conflicts in `explore.html` and `css/app.css`** (the same two files as the earlier `c1f4a17` reconciliation). Nothing was merged |
| `origin/Bradley` | **`5e71f0c`, pushed 2026-12-03 14:52** (reflog: "update by push"). So `bradley-dev` content is on the remote under the branch name `Bradley`; `bradley-dev` itself has no upstream. This contradicts docs that say "nothing pushed" (`COURSE_CHECKLIST.md`, `OPEN_QUESTIONS.md` T-7). The committed run records (local paths, DB user `root@localhost`, backup file names) are therefore already public if the repo is public |
| Local `Bradley` branch | `da2644f`, 19 behind `origin/Bradley` (stale) |
| `origin/Andrew` | 7 commits not in `bradley-dev` (Oct 27–Nov 9: `e51b9ed` email verification and discussions, `6e5ae72`, `1bdc9d0` AdminServlet, `9f99332` **CommunityServlet**, `0e00fd0`, `859f7f7` "Remove multiple tables and constraints from schema", `7e780b3`). Superseded or reworked in `bradley-dev` (T-2) but not merged, so attribution is by blame only |
| `origin/feature/interactive-map` | nothing missing from `bradley-dev` |
| Other worktrees | `~/cs157a-candidate` (`candidate-sql-r4` at `670bedd`, already merged into `bradley-dev` by `922c687`); `~/CS157a-fix-sql` (`fix/sql` `2edff67`, merged earlier) |
| Integration | `bradley-dev` contains: Rishil's `c1f4a17` (merge `a2a07b0`), the R4 candidate (merge `922c687`, 15 team statements), favorites (`5e71f0c`). **It does not contain** `d5d7408` and `1491436`. So the build under test is integrated for everything except Rishil's two newest commits |
| Build under test | `git archive HEAD` built to WAR sha256 `cd99b65c…ca275`, identical to the WAR of the 15:22 run, so the build is reproducible. Tomcat 11.0.29 |

Unmerged or pending contributions: Rishil `d5d7408`, `1491436` (map; conflicting); Andrew's 7 old commits (T-2); `fix/app`/`fix/sql` already integrated.

## 2. Reconciliation of SQL contracts after R4

Only **15 statements** from R4/R4b are wired into the application (`HumanSql.java`): N-11, N-07a–d, N-08a/b, N-09, N-02, N-04a/b (as EVENT_IMAGES/COMMENT_IMAGES), N-01, N-10, A-08, E-01i. The other accepted statements exist only in `audit/answers/*.sql`, a **git-ignored, local-only folder**: if that machine is lost the team's SQL is lost.

| Previously missing | Status |
|---|---|
| H-4 / N-02 phone change | resolved, integrated, FR11-b PASS |
| H-1 / N-04a/b, N-01 cancel with images | resolved, integrated, FR25-c PASS |
| H-15/16/17 / N-07, N-08, N-09 cities, facilities, space reactivate | resolved, integrated, FR28-b/e/f PASS |
| H-18 / N-10 admin deletes event | resolved, integrated, FR32-e PASS |
| H-19 / N-11 log viewer | resolved, integrated, FR32-c/d PASS |
| A-08 slot create lock | resolved, integrated, FR29-d PASS (one test; M-SLOT-1 is timing evidence, not proof) |
| E-01i invite without overwrite | resolved, integrated; no dedicated FR subfeature, covered by invite tests. Java precondition (user and event must exist before the call) **not verified** |
| R-02 rev 2 (lock user row) | received, accepted, **not integrated** (booking, move, confirm, cancel and demotion transactions still use the old read). FR31-h and M-ADM-2 open |
| R-08a (this hold still live) | received, accepted, **not integrated**. M-HOLD-1/2 open |
| DEM-01/DEM-02 demotion | received, **not integrated**. FR31-d..g open |
| N-03, N-05a/b, N-06, N-13 images | received (N-05a/b pending the two-session verification), **not integrated**. `ImageServlet` still answers 501. FR27-b/d, FR07-f open |
| U-01, U-03, A-01, A-02, A-04, A-05, R-03..R-11, B-01..B-04, E-01..E-06 | received and accepted; the app still runs the older (partly agent-written) statements for these. Replacing them is the H-21 compliance work, not new function. U-03, R-03, B-04 are "pending PAY-00" |
| PAY-00 / PAY-01 | spec drafted (`PAY00_SPEC.md`), decisions D-P1..D-P3 unanswered; nothing written |
| H-13 isolated DB | not provisioned by a person. This run used a scratch database loaded as root by the agent instead (see §3) |
| H-14 images | see N-03..N-06 above |
| CT-01, S-04 seed | not done (human) |

Provenance (`sql_provenance.py --strict`): 174 UNESTABLISHED (pre-agent, authorship unrecorded), 52 GENERATED (agent), 15 NEW_UNRECORDED (R4 statements awaiting an `Author:` confirmation). The ledger is empty. None of this proves who wrote anything.

A merged statement is not proof of correctness. What this run proves is narrower: the 15 integrated statements are reachable from the browser or API and the tests above passed against them.

## 3. Regression run (what was done, exactly)

| Item | Value |
|---|---|
| Commit / WAR | `5e71f0c` (+ uncommitted comment-only `schema.sql` change, which does not alter the schema); WAR `cd99b65c65002d964af527ea80a56092db2d1293ab4185156db8024c0ebca275` |
| Database | **scratch** `city_recreation_postdemo` on the local MySQL 26.7.0 (Homebrew), created 15:57 from a copy of the committed `schema.sql` whose lines 9–10 (CREATE DATABASE/USE) were changed by sed to the scratch name; diff verified to be only those two lines. Seed version = the seed inside `schema.sql` at `5e71f0c` (S-01..S-06, agent-reviewed, not human-rewritten). Slots dated Nov 26 – Dec 12 (fixed dates). Server default isolation REPEATABLE READ |
| Why not H-13 | creating a restricted user is an identity/grant the owner had not approved in chat, and H-13 says a person does it. The harness's other supported path was used: `E2E_ALLOW_DEV_DB=1` with `E2E_DEV_DB_NAME=city_recreation_postdemo`, which still requires the effective DB reported by `/api/health/db` to match and a backup file to exist. The app and Tomcat connect as local root with an empty password, exactly as the owner's existing dev Tomcat does. The dev DB `city_recreation`, the 8080 and 8081 Tomcats were not touched |
| Tomcat | private base `<scratchpad>/tomcat-postdemo`, port 8082 (shutdown 8007), stopped after the run |
| Backup and restore proof | baseline dump (`--set-gtid-purged=OFF`) sha256 `d7bc7459c6b004352fbdd40b5f27420512c7d064f0c498203e7438dc0cc08e6a`, restored into a second scratch database; `CHECKSUM TABLE` equal for all 15 tables; the second database was dropped. A first dump failed to restore (GTID line) and was discarded and redone; no data was involved |
| Command | `cd e2e && E2E_BASE_URL=http://localhost:8082/spaces-navigator/ E2E_ALLOW_DEV_DB=1 E2E_DEV_DB_NAME=city_recreation_postdemo E2E_DEV_BACKUP=<baseline> E2E_BROWSER_CHANNEL=chrome python3 -m pytest -m full -q` (headless Chrome) |
| Time | started 15:58 PST, 6 min 31 s |
| Result | **115 passed, 23 skipped, 0 failed** (138 cases). Skips: 19 BLOCKED_SQL, 1 BLOCKED_DECISION (Q-2), 1 BLOCKED_ENVIRONMENT, 2 PENDING (Servlet/JSP, seed rework) |
| Record | `e2e/results/runs/20261203_155834_5e71f0c_cd99b65c6500.json` (untracked, not edited after writing). `e2e/results/manifest.json` was **not** replaced |
| Recovery | the scratch DB is disposable: `DROP DATABASE city_recreation_postdemo;` in Workbench, or reload from the copy of `schema.sql` with the two renamed lines. The baseline dump is in the session scratchpad; it is not in the repo |
| Final DB state (after the run) | CITY 12, FACILITY 12, SPACE 15, TIME_SLOT 52, USER 26, RESERVATION 32, EVENT 12, COMMENT 9, IMAGE 6, SYSTEM_LOG 215, USER_FAVORITE 12. It is not a clean seed; do not export it for submission |

No assertion was weakened, no constraint bypassed, no case excluded. A side effect of mine, `audit/sql_provenance.json` rewritten by a `--strict` run, was restored with `git checkout` (it contained only line-number shifts caused by the uncommitted `schema.sql` edit).

Limits of this run: headless only; one machine and one timezone; the 23 skipped cases are not passes; the concurrency tests are timing evidence.

## 4. All 32 FRs

Previous = `TEST_MANIFEST_20261203_1335_prev.md` (13:30 full run, build `5c8d22a`). Current = this run. Acceptance criteria are the subfeature IDs in `e2e/subfeatures.py`; `-f/-g…` names are in `TEST_MANIFEST.md` "Subfeatures". "R4/fav" says whether R4 or favorites changed the result. Source locations are the main files (JS/HTML in `src/main/webapp`, Java in `src/main/java/com/cityrecreation/controller`; SQL constants sit next to the Java that runs them, R4 ones in `HumanSql.java`).

Status values: PASS, PARTIAL, BLOCKED (only for the missing part). No FR is FAIL in this run, and none is UNTESTED, but see §4a: PASS here means "all subfeatures defined in the catalog passed", which is narrower than the FR text in several places.

| FR | Description | Prev → Now | Tests (current) | R4/fav effect | Source | Remaining work / blocker |
|---|---|---|---|---|---|---|
| 01 | Search and filter spaces: name, city, type, availability, date | PARTIAL → PARTIAL | a–e PASS (5); f entry-fee, g booking filter BLOCKED_SQL | none | `SpaceSearchServlet`, `explore.html` | fee filters need PAY-00/01 (D-18) |
| 02 | Space details | PARTIAL → PARTIAL | a PASS; b fee details BLOCKED_SQL | none | `explore.html` modal, `FunctionalRequirementServlet` | fee fields (D-18); description, hours, rules need a schema decision (D-10, T-9); not in the catalog so currently invisible to the PASS count |
| 03 | Availability by slot | PARTIAL → PARTIAL | a, b PASS; c walk-in shows no times BLOCKED_SQL (10 cases) | none | `availability.html`, `SQL_FR3` | booking-mode (D-18); held vs reserved (H-20) optional |
| 04 | Public events | PASS → PASS | a | none | `events.html`, `EventPageServlet`, `events.jsp` | none |
| 05 | Access-mode labels, OPEN_PLAY not bookable | PARTIAL → PARTIAL | a–c PASS; d, e, f BLOCKED_SQL (30 parametrized cases) | none | `BookingServlet.requireReservableSpace`, `availability.html` | PAY-00/01; Q-2 replaced by D-18 |
| 06 | Interactive map on Explore | PARTIAL → PARTIAL | a–d PASS; e map fee filters BLOCKED_SQL | favorites button on map popups indirectly exercised | `explore.html`, `FunctionalRequirementServlet` | fee filters (D-18); Rishil's `d5d7408`/`1491436` not merged and conflict; search-table overflow noted earlier |
| 07 | Guest restrictions, private-event protection | PARTIAL → PARTIAL | a–e PASS; f private images BLOCKED_SQL | none | `EventAccess`, `EventServlet`, `DiscussionServlet` | image statements (H-14) |
| 08 | Register, starts GENERAL | PASS → PASS | a, b | none | `AuthServlet`, `register.html` | none |
| 09 | Sign in/out, session | PASS → PASS | a–f | none | `AuthServlet`, `Authz` | none |
| 10 | Simulated 2FA | PASS → PASS | a–c | none | `AccountServlet`, `login.html` | none (code is shown on screen by design) |
| 11 | Profile: phone, billing | PARTIAL → **PASS** | a, b | **R4 (N-02)** | `AccountServlet` (`SAVE_PHONE_SQL`), `profile.html` | cannot change e-mail or password (FR text says "manage profile"; team to confirm scope) |
| 12 | Preferences | PASS → PASS | a, b | none | `UserServlet`, `profile.html` | none |
| 13 | Favorites | PASS → PASS | a–c (+ 7 new favorites tests, no FR tag) | **favorites commit** | `UserServlet`, `explore.html`, `favorites.html` | favorites tests carry no FR marker; add `FR13` markers so the manifest counts them |
| 14 | RSVP | PASS → PASS | a–c | E-01i touches invites only | `EventServlet` | none |
| 15 | Comments | PASS → PASS | a–c | none | `EventServlet`, `DiscussionServlet` | none |
| 16 | Delete own comment | PASS → PASS | a, b | none | `EventServlet` | none |
| 17 | General user cannot reserve | PASS → PASS | a–c | none | `BookingServlet.canReserve`, `ReservationServlet` | none |
| 18 | Eligibility | PASS → PASS | a, b | none | `ReservationServlet.requireEligible` | uses old eligibility read; R-02 rev 2 (lock) not integrated |
| 19 | Billing placeholder | PASS → PASS | a, b | none | `AccountServlet /billing` | none |
| 20 | Temporary lock | PASS → PASS | a, b | none | `ReservationServlet.holdSlot` | R-08a not integrated |
| 21 | Concurrent attempt rejected | PASS → PASS | a, b | none | slot lock + `FOR UPDATE` | timing evidence only |
| 22 | Confirm | PARTIAL → PARTIAL | a, b PASS; c shows booking fee BLOCKED_SQL | none | `BookingServlet.confirm` | booking fee (D-18); M-HOLD-1/2 need R-08a |
| 23 | View own reservations | PASS → PASS | a | none | `reservations.html` | none |
| 24 | Edit/move own reservation | PARTIAL → PARTIAL | a, b PASS; c started reservation cannot move BLOCKED_ENVIRONMENT | none | `BookingServlet.update`, `reservations.html` | c skipped because no CONFIRMED, already-started seed reservation by a seed reserver existed at that moment. It passed in the 13:30 run. Cause not isolated (seed has fixed dates and earlier tests change state); it is a seed/test-order dependence, not an app finding. Needs the seed rework (S-04) |
| 25 | Cancel own reservation | PARTIAL → **PASS** | a–d | **R4 (N-04a/b, N-01)** | `ReservationServlet.cancelAndFree/deleteEventOf` | none |
| 26 | One event per reservation, invitations | PASS → PASS | a–f | E-01i | `MyEventsServlet`, `EventServlet` | E-01i Java precondition unverified |
| 27 | Image upload | PARTIAL → PARTIAL | a, c PASS (file validation, 501 refusal path); b upload/list/retrieve/delete, d cap race BLOCKED_SQL | none | `ImageStore`, `ImageServlet` | N-03, N-05a/b, N-06, N-13 integration; the endpoint answers 501. D-12 says required, so this is the largest functional gap |
| 28 | Admin cities, facilities, spaces | PARTIAL → PARTIAL | a, b, c, e, f PASS; d space fee attributes BLOCKED_SQL | **R4 (N-07/08/09)** | `AdminLocationsServlet`, `HumanSql`, `admin-locations.jsp`, `AdminServlet` | fee fields (D-18). **Space delete and any city/facility delete do not exist** (§5 G-1); FR text says "CRUD … (deactivate)" |
| 29 | Admin time slots | PARTIAL → **PASS** | a–d | **R4 (A-08)** | `AdminServlet.slotTimeProblem`, `HumanSql.LOCK_SPACE_SQL` | none beyond timing caveat |
| 30 | Admin reservations | PASS → PASS | a | none | `AdminConsoleServlet` | FR text mentions edit/override; only view and cancel exist (audit bundle). Team to confirm |
| 31 | Admin roles and user management | PARTIAL → PARTIAL | a–c PASS; d–h demotion BLOCKED_SQL | none | `AdminServlet` role change | DEM-01/02, R-02 rev 2 integration (D-17). **No user delete, no suspend/"no account" state** (§5 G-2) |
| 32 | Moderation and logs | PARTIAL → **PASS** | a–e | **R4 (N-10, N-11)** | `AdminConsoleServlet`, `AdminLocationsServlet`, `admin-log.jsp` | none |

Totals: previous PARTIAL 15 / PASS 17 → now **PARTIAL 11 / PASS 21**. Changed: FR11, 25, 29, 32 to PASS; FR28 improved from 5 to 1 blocked subfeature; FR13 gained tests. Nothing regressed. All changes come from R4; the favorites commit added tests but no manifest change.

### 4a. Cautions about reading "PASS"

* PASS means every subfeature in the catalog passed. FR-02 (description/hours/rules), FR-11 (e-mail/password change), FR-28/31 (delete), FR-30 (edit/override) have requirement text beyond the catalog. Those are recorded as gaps in §5, not as passes.
* D-17 and D-18 make the earlier passes of FR01, 02, 03, 05, 06, 18–22, 28, 29, 31 stale in the sense that the model they test (access_mode/price) will change. They pass today against today's schema.
* The 11 PARTIAL FRs break down as: D-18 paid access (01, 02, 03, 05, 06, 22, 28), images (07, 27), demotion (31), seed/test dependence (24).

## 5. Remaining work by category

Complexity: S = under half a day, M = about a day, L = several days. "Human SQL" = needs team-written SQL, schema or seed; "Approval" = team or instructor decision.

### Confirmed application bugs (all verified by reading code or run output)
| ID | Issue | FRs | Complexity | Human SQL / approval |
|---|---|---|---|---|
| B-27 | Search list still shows spaces of a deactivated facility with "No open times"; the FR-5 statement does not check the facility flag | 28, 05 | S | Human SQL (revise the statement) |
| B-NEW-1 | Deactivating a city does not hide its spaces from guests (needs B-04/R-03 revisions) | 28, 01, 06 | S | Human SQL (after R-03/B-04 rev) |
| B-NEW-2 | E-01i does not distinguish "bad user/event id" from "already invited" (INSERT IGNORE hides FK errors); Java must pre-check | 26 | S | none (Java) |
| B-21 | Search uses JVM clock, locks use DB NOW() | 01, 03 | S | none |
| known | `/api/fr?fr=3` still returns past slots (hidden in UI) | 03 | S | optional H-20 |
No test in this run failed, so no new defect was found by the suite.

### Missing application functionality
| ID | Item | FRs | Complexity | Dependency |
|---|---|---|---|---|
| G-1 | Delete a space (and city/facility) | 28 | M | **Team decision first** (see `SQL_CONTRACTS_DELETE_SPACE_USER.md`): FR text says "(deactivate)"; design doc says deleting a structural layer deletes children |
| G-2 | Delete or suspend a user account; the "no account" role | 31 | M-L | **Team decision**; design doc §185 forbids deleting users with reservations; no `account_status` column (schema decision) |
| F-1 | Image upload/list/fetch/delete | 27, 07 | L | N-03/05/06/13 human SQL already received; integrate, then M-IMG-1 |
| F-2 | Demotion cleanup | 31 | L | DEM-01/02 and R-02 rev 2 integration; D-17 approved |
| F-3 | Paid-access model (entry fee, booking mode, booking fee, notes, link) across search, map, details, booking, admin | 01, 02, 03, 05, 06, 22, 28 | L | PAY-00/01 (human schema+seed), D-P1..P3 |
| F-4 | Space description/hours/rules | 02 | M | schema decision D-10/T-9 |
| F-5 | E-mail/password change; admin reservation edit/override | 11, 30 | M | team to confirm they are required |

### Missing SQL statements (human)
PAY-01/PAY-02 (fee schema and dependent statements); images: N-03, N-05a/b verification, N-06, N-13 are written but not integrated (not "missing", integration is agent work after authorship is recorded); delete space, delete/suspend user, delete city/facility (not supplied, contracts in the new file); H-20 (optional); revisions for B-27, R-03/B-04/U-03 after PAY-00.

### Incorrect SQL or constraints
None confirmed by tests. Open items: N-05a/b may count stale rows under REPEATABLE READ unless the upload transaction is READ COMMITTED (Java must set it; two-session Workbench experiment not attached); B-03 depends on B-02 locking order in Java; B-27.

### Schema and design decisions
D-17 (approved), D-18/P1 (approved; D-P1..D-P3 open), D-14 (JPEG/PNG only; T-8), T-9 (description/hours/rules, city deactivation), Q-6 (admins may book), T-11, G-1 and G-2 above.

### Missing seed data
CT-01 (every table ≥ 10 rows: ROLE 3, SLOT_LOCK 4), S-04 (relative future slots; current slots end Dec 12 so demos after that break; T-5), real image files and eligible owners (SD-07..10, H-11), coordinate fixes (SD-11), seeded phones invalid for upgrade (B-18). All human work.

### Test-environment limitations
H-13 not provisioned; this run used a root-loaded scratch DB (documented above). The 8080 dev instance still has the demo data. Headless only. FR24-c is seed-dependent. Favorites tests lack FR markers. E2E records contain local paths (T-7).

### Concurrency and transaction issues
Open until R-02 rev 2, R-08a, DEM-01/02 are integrated and tested: FR31-h, M-ADM-2 (two admins demoting each other), M-HOLD-1/2, M-IMG-1. Closed with timing evidence only: M-SLOT-1 (5 rounds), J03 double booking.

### Servlet/JSP migration
5 of about 15 pages are JSP (home, events, discussions, admin locations, admin log). Remaining: explore, availability, reservations, my-events, favorites, profile, login, register, admin (and JSON `fetch` routes). The instructor question C4 (are JSON servlets "REST") is still unasked. Complexity L overall; M per page.

### Git integration
Merge or rebase of Rishil's two newer commits (conflicts in `explore.html`, `app.css`); T-2 (CommunityServlet, Andrew's identity); T-3 path to `main`; `origin/Bradley` already carries the integrated work; decide T-7 (run records already pushed). `audit/answers` is git-ignored.

### Course compliance and documentation
Final report PDF, corrected ERD (waits on D-18), Workbench screenshots, meeting minutes, `Team3_Project.zip` with a **clean** DB export, collaborator invitation (T-10), peer evaluation date, ledger of SQL authors (empty; 174 + 52 + 15 statements), per-member verbal-explanation readiness. Deadlines: code in GitHub by **Dec 10 1:00 pm**; report/zip **Dec 10 11:59 pm**.

## 6. Reassessment of the named items

| Item | State now | Needs | Affects |
|---|---|---|---|
| D-17 | approved; FR31-d..h untested | DEM-01/02 + R-02 rev 2 integration, tests | FR31 |
| D-18 / PAY-00 / PAY-01 | P1 approved; PAY-00 draft; D-P1..P3 open; nothing written | owner answers D-P1..3, then a person writes schema, seed, dependent statements | 7 FRs |
| H-13 | not done | a person in Workbench (or owner approves the agent doing it) | test isolation |
| H-14, N-03, N-05a/b | statements received, not integrated; N-05a/b unverified | integrate, READ COMMITTED upload txn, M-IMG-1 | FR27, 07 |
| CT-01, S-04 | not done | human seed rework | course minimums, FR24-c, demos after Dec 12 |
| T-2 | open | Andrew to confirm identity and whether CommunityServlet returns | attribution |
| T-3, T-4 | T-4 half done (c1f4a17 merged, two newer commits not) | decision and Rishil review | map, main merge |
| T-5 | open; seed dates end Dec 12 | S-04 | demos |
| T-6 | partly superseded by this run's scratch DB approach | decide | testing |
| T-7 | **already pushed** in `5e71f0c` | decide whether to scrub | privacy |
| T-8 | open | decide | FR27 |
| T-9 | open | decide | FR02 |
| T-10 | unknown | confirm | course |
| T-11 | open | decide delete or keep R-12/R-13; D-17 details; D-18 placement | SQL assignment |

## 7. Dependency-ordered plan (not started)

1. **Decisions (today, no code):** D-P1..D-P3; G-1 and G-2 (are delete and suspend required?); T-7; whether FR-02 description/hours/rules, FR-11 e-mail/password, FR-30 edit are required.
2. **Human-authored, parallel:** PAY-00/01 schema and seed; seed rework (CT-01, S-04, SD-07..10); author lines for the 15 + 37 received statements; any delete/suspend SQL if approved; B-27 revision.
3. **Git:** bring in Rishil's two commits by `--no-ff` merge with review; settle T-2.
4. **Integrate received SQL (agent work, after authorship lines):** R-02 rev 2 and R-08a with the lock-order change → DEM-01/02 → images (N-03/05/06/13, READ COMMITTED) → remaining R/B/E/U/A replacements. Each step: build, read-only suite, mutation tests, race tests (M-ADM-2, M-HOLD-1/2, FR31-h, M-IMG-1), `sql_provenance.py --strict`.
5. **D-18 features** after PAY-01: search, map, details, booking, admin forms; revisit R-03, B-04, U-03.
6. **JSP migration** for the remaining pages, ahead of the code freeze (Dec 9) only if the instructor confirms it is required; otherwise report it as a known gap.
7. **Course package:** report, ERD, screenshots, minutes, clean DB export, zip, push by Dec 10 1:00 pm.

Cut line if time is short: 1, 2 (seed, authorship), 3, 4 (R-02, R-08a, DEM, images), 7. D-18 is the largest item and the one most likely to be reported as partial (question 7 for the instructor).

## 8. Proposed branches and ownership

No branch was created. Suggested boundaries; each owner works only in their own files and nobody edits another contributor's branch:

| Branch (from `bradley-dev`) | Scope | Owner | Touches |
|---|---|---|---|
| `integrate/map-rishil` | merge `d5d7408`, `1491436` | Rishil with Bradley reviewing | `explore.html`, `app.css`, `FunctionalRequirementServlet` |
| `sql/seed-ct01-s04` | seed rework | human SQL authors | `schema.sql` (seed part) |
| `sql/pay-00-01` | fee schema, seed, statements | human SQL authors | `schema.sql`, statements |
| `app/concurrency-r02-r08a-dem` | R-02 rev 2, R-08a, DEM-01/02 | Bradley (Java only; no SQL authored) | `ReservationServlet`, `BookingServlet`, `AdminServlet` |
| `app/images` | N-03/05/06/13 integration | Bradley | `ImageServlet`, `ImageStore` |
| `app/paid-access-ui` | after PAY-01 | Bradley/Rishil | search, map, admin pages |
| `app/jsp-migration-<page>` | one page each | split by teammate | one JSP + servlet per branch |
| `docs/final-report` | report, ERD, screenshots, minutes | team | docs only |

Writers of the same file never run in parallel (`explore.html`, `schema.sql`, `ReservationServlet`).

## 9. Course and report gaps

See §5 "Course compliance". Additionally: the repo is public and now contains committed run records with local paths; the SQL ledger is empty while the verbal-verification rule applies; the REST/JSON question for the instructor is unasked; the Dec 12 vs Dec 10 peer-evaluation date is unconfirmed.

## 10. Blockers to a reliable completion assessment

1. No human-provisioned isolated DB (H-13); this run's evidence rests on a root-loaded scratch DB.
2. Seed is fixed-date and agent-reviewed; FR24-c is order- and date-dependent.
3. Concurrency evidence is timing-based until the locking statements are integrated.
4. FR text beyond the catalog (FR-02, 11, 28, 30, 31 delete) is not in the test catalog, so PASS counts may overstate completeness until the team confirms scope.
5. Authorship of every statement is unconfirmed, so SQL compliance cannot be assessed from the repo.
6. Headless-only browser run.
