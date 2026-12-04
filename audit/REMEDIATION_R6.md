# Remediation round 6 (2026-12-03 night, branch `bradley-dev`)

Baseline: R5 checkpoint `905534b` (full run on WAR `44cc553`: 127 passed, 18 skipped; catalog 24 PASS / 8 PARTIAL).

**Constraints this round:**
* No SQL, schema or seed statements were authored.
* No D-P decision was answered.
* No teammate branch or `main` was merged, and nothing was pushed.
* Mutating tests ran only against the scratch database `city_recreation_remed` on a private Tomcat 11 (port 8083).

## 1. Servlet/JSP inventory (authoritative; supersedes `REMEDIATION_R5.md` §8)

R5 reported "about 15 pages". That was 6 JSP views plus 9 static pages; the 3 redirect stubs and the 2 fragments are not counted as pages.

R5 also overstated two things:
* `events.jsp` still used `fetch` for image upload and remove.
* Every JSP loaded `js/auth.js`, which calls `fetch('/api/auth/me')`.

Both are fixed in R6 (§2).

### Server-rendered (9)

| Address | Servlet → view | Writes (all CSRF-checked, Post/Redirect/Get) | Since |
|---|---|---|---|
| `/home` | HomePageServlet → home.jsp | — | R5 |
| `/events` | EventsPageServlet → events.jsp | RSVP, comment add/delete, **event/comment image upload and remove (multipart forms to `ImageServlet` form mode)** | R5; images R6 |
| `/discussions` | DiscussionPageServlet → discussions.jsp | — | R5 |
| `/favorites.html` | FavoritesPageServlet → favorites.jsp | remove favorite | R5 |
| `/admin/locations` | → admin-locations.jsp | city/facility/space activation | R5 |
| `/admin/log` | → admin-log.jsp | — | R5 |
| `/my-events.html` | MyEventsPageServlet → my-events.jsp | create, edit, invite | **R6** (`609ec97`) |
| `/reservations.html` | ReservationsPageServlet → reservations.jsp | hold, confirm, move, cancel | **R6** (`609ec97`) |
| `/profile.html` | ProfilePageServlet → profile.jsp | preferences, phone change, 2FA upgrade, billing placeholder | **R6** (`e957d30`) |

Shared header (`WEB-INF/jspf/header.jspf`):
* It is now rendered on the server: the navigation is chosen by role, and the user chip shows the email and role.
* Sign-out is a CSRF form posting to the new `LogoutServlet` (`/logout`; GET only redirects).
* No JSP page loads `js/auth.js` any more.

### Static, still calling `/api/*` with `fetch` (6)

| Page | Why it is not converted yet |
|---|---|
| `explore.html` (+ map, `js/fr-api.js`) | Teammate map work on `origin/main` (`d5d7408`, `1491436`) touches `explore.html` and `app.css`; converting now would conflict |
| `availability.html` | Depends on PAY-02 (D-18 rev reservability/fees) and the open D-P decisions |
| `admin.html` | Space create/edit carry `access_mode`/`price` (PAY-02 re-authors them); the user panel will carry the ACC-02 activation flag |
| `login.html`, `register.html` | Sign-in reads are replaced by ACC-03; converting before ACC lands means doing it twice |
| `index.html` | Landing page with an embedded sign-in and 2FA flow (`Auth.login` in `js/auth.js`). It goes with login/register (same ACC-03 dependency) |

**Not pages:**
* redirect stubs: `home.html`, `events.html`, `discussions.html`
* fragments: `event-card.jsp`, `header.jspf`

**Compliance:** not claimed. `test_pending.py::test_pages_navigate_without_json_api` stays pending, with its text updated to 9/6.

### JSON routes kept for compatibility

Every write a page now performs calls the same static method the JSON route uses, so the SQL, transactions and lock order are identical:
* `BookingServlet.act`
* `AccountServlet.act`
* `EventServlet.invite`
* `MyEventsServlet.create/update`
* `UserServlet.readProfile/savePreferences`

The JSON routes stay until the tests that call them drive pages instead (M6).

## 2. Changes this round

| Commit | Change | Behavior preserved |
|---|---|---|
| `609ec97` | My Events and Reservations server-rendered at their old addresses | Same URLs, test ids, messages. D-17 lock order unchanged (USER → RESERVATION → TIME_SLOT). General users see no booking controls (FR17-c), and the server still refuses them |
| `e957d30` | Profile server-rendered | Same messages; the demo codes come from the same session attributes `AccountServlet` keeps |
| (this round) | Header rendered on the server; `/logout`; image upload/remove as forms | JSON image API unchanged. A non-form `POST /api/images/{id}` answers 405 (removal stays an HTTP DELETE) |
| (this round) | SQL cleanup (§3) | — |

## 3. Duplicate SQL audit (Java)

Method: every statement in `GeneralUserService`/`JdbcGeneralUserService` and the admin console was traced to its callers. The provenance ledger was then regenerated (`audit/sql_provenance.json`).

### Retired: no executable caller

* **`GeneralUserService`:**
  * The method declarations getPreferences, updatePreferences, getFavorites, addFavorite, removeFavorite, isFavorite, getEventParticipants, setRsvp, getEventComments, addComment and deleteComment are retired, with their `JdbcGeneralUserService` implementations.
  * Pages and routes use the team statements in `UserServlet`/`EventServlet` instead: U-01, preferences, favorites, E-01..E-06.
  * Also removed: dead helpers `findCommentById`, `mapComment`, `VALID_RSVP_STATUSES`.
* **`MockGeneralUserService` and the models `Comment`, `EventParticipant`, `FavoriteSpace`, `Preference`:** unreferenced. The files were authored on this branch's own identity.
* **`AdminConsoleServlet` `create_facility`:** no page or test caller. `admin.html` creates facilities through `POST /api/admin/facilities` (team A-02). It now answers 410, like U-05/U-06.

### Switched to an existing team statement (same effect)

* `AdminConsoleServlet` `deactivate_space` now uses N-09 (`AdminSql.SET_SPACE_ACTIVE`, false). It was an inline UPDATE.
* `ReservationServlet.deleteEventOf` / `adminDeleteEvent` now read comment ids with E-06 and participant ids with E-05. They run on the same transaction connection as before.

### Kept

* **`create_space`:** first retired, then **restored**. The targeted run showed that `admin.html` ("Create space") and `test_restored.py::test_deactivated_space_hidden` call it. Its parameters (`access_mode`, `price`) differ from `POST /api/admin/spaces`, so it is not a drop-in duplicate.
* **Executable inline SQL with no team equivalent:**

| Class | Statements | Team replacement pending |
|---|---|---|
| JdbcGeneralUserService | user read base (authenticate / findByEmail / findById), register INSERT, markEmailVerified UPDATE, getUserRsvp SELECT | ACC-03/ACC-04 replace the reads |
| AdminConsoleServlet | comment image/comment delete, facility/space/event/reservation/slot/comment lists, `create_space`, `update_space`, `update_event`, `update_slot` | PAY-02 re-authors space create/edit |
| AdminServlet | space INSERT, slot status UPDATE | PAY-02 |
| BookingServlet, MyEventsServlet | `queryReservations` | — |
| MyEventsServlet | own-event delete, event INSERT/UPDATE | — |
| ReservationServlet | reservation INSERT, cancel UPDATE | PAY-01a/01b |
| EventServlet | RSVP delete | — |
| UserServlet | preference upsert, favorite DELETE / INSERT IGNORE | — |
| DiscussionServlet (2), HomeServlet (1), FunctionalRequirementServlet (FR1–FR6) | — | — |

**Ledger totals:**
* UNESTABLISHED 157 (174 at R5).
* GENERATED 33.
* NEW_UNRECORDED 38.

The ledger is change-control evidence; it does not establish who wrote any statement.

**Remaining SQL dependencies:** all unchanged and unanswered:
* PAY-01a, PAY-02, PAY-01b
* ACC-01..ACC-05
* CLK-01
* S-04 / CT-01
* H-20

Their contracts are in `HUMAN_SQL_PACKET_R5.md`.

## 4. FR-11, 13, 27, 30, 31 against the written FRs

**Source.** The team proposal "CS157A - Team 3_ Project Proposal + Functional Requirements (5).pdf", which `AUDIT_BUNDLE.md` cites as P5. It is available; all 10 pages were read this round.

| FR | P5 text (paraphrased; page) | Implementation now | Discrepancy |
|---|---|---|---|
| FR-11 | General user: "create and manage their profile" (p5); "Manage profile and preferences" (p10); "Manage account information" (p9) | Profile page: email (read-only), role, phone change with code (N-02), 2FA upgrade, billing placeholder, preferences | The catalog note "no e-mail/password change" is an **audit reading, not P5 text**: P5 names no editable fields. Record FR-11 as meeting P5 unless the team decides those fields are required |
| FR-13 | "save their favorite spaces" (p5); "Save favorites" (p10); "Save favorite spaces" (p9) | add, list, remove; no duplicates; own account only; server-rendered favorites page | None. The R5 note on "quick access" has **no P5 basis** and is withdrawn |
| FR-27 | Required: paid users "upload images with size/type limits" (p4); "Upload approved images" (p10). Reach: "image support for comments/events?" (p7) | Event and comment images: upload, list, serve, remove; type/size checks; per-event/comment cap (N-05a/b) | `AUDIT_BUNDLE.md` row FR-27 ("Missing … no upload code") and `FR_DECISION_REGISTER.md` (501 BLOCKED_SQL) are **stale**; the feature landed in `1943579`. D-12 already settled required vs reach |
| FR-30 | Admin: "Correct/override availability (edit other people's reservations consequently as well), view/cancel reservations" (p6); "Full CRUD access to … reservations" (p10) | view, cancel; slot status override (`update_slot`, RESERVED refused) | **Gap:** an admin cannot move or edit another user's reservation. Slot override does not touch the reservation. This needs a team decision on what "edit" means, and SQL for it |
| FR-31 | Admin: "assign/revoke roles (permissions)" (p6); "Manage system data and users" (p10) | Role assign/revoke in `admin.html` (users panel) and `/api/admin/users/role` | `AUDIT_BUNDLE.md` says "API only, no UI" (**stale**) and cites P5 for admin "deactivate" users. **P5 says "deactivate" only for cities, facilities and spaces (p6).** Account activation (D-19, ACC-01..05) is a team decision layered on "manage users", not P5 text |

**Not changed here:**
* `AUDIT_BUNDLE.md` and `FR_DECISION_REGISTER.md` keep their history.
* The catalog in `subfeatures.py` is unchanged.
* This table is the current reading.

## 5. Why comment images need a reservation role

**Code.** `ImageServlet.upload` applies a single check to both event and comment images: `Authz.hasReservationRole` → 403 "Uploading images needs a reservation account". It was introduced with the images feature in `1943579`. The event card shows "Attach image" only on the user's own comments, and only when `can_upload` is true.

**Requirements:**
* P5 lists image upload among the **paid (reservation) user's** permissions only: "upload images with size/type limits" (p4) and "Upload approved images" (p10).
* The general user's list (p5, p10) has commenting ("Comment when enabled") but no upload.
* The reach item on p7 does not name a role.

**Conclusion.** The restriction follows the P5 role split: general users may comment, but uploads belong to reservation users. The text does not single out comment images, so the team could choose to open comment images to general users. That would be a requirement change, not a bug fix, and needs no SQL (the cap statements already cover comments).

## 6. Q-2 skip (`test_isolated.py::test_pay_to_play_policy`)

* The skip is `blocked_decision("Q-2", "PAY_TO_PLAY reservation policy")`.
* D-18 rev replaces `access_mode` with reservability and fees, but that model reaches the code only through PAY-01a/PAY-02, which are not integrated. The D-P decisions are also still open.
* The dependency is unresolved, so **the skip stays**.
* Once PAY lands, retarget the test to D-18 rev (reservable plus fee) instead of `PAY_TO_PLAY`.

## 7. Submission documentation inventory (preliminary)

| Item | Where | State |
|---|---|---|
| ERD | `db_model_design.md` §A (Mermaid `erDiagram`, 15 tables); the Workbench ERD also appears in the team design PDF (versions 3/4, 21 pp., not in the repo) | Mermaid needs rendering to an image for the report; add the PDF ERD figure if the team wants the Workbench version |
| Relational schemas | `db_model_design.md` §B onward (entities, attributes, constraints, CRUD matrices, normalization); `schema.sql` | Present. Re-check after PAY/ACC DDL |
| Setup instructions | `DEMO_RUNBOOK.md` (demo-day), `e2e/README.md` (test harness), `workbench_setup.sql` | **Missing:** a root README with build (`mvn package`), Tomcat 11 deploy, DB load and environment variables (`DB_URL`, `DB_USER`, `DB_PASSWORD`, `IMAGE_DIR`) |
| Screenshots | `audit/screenshots/01–10` (2026-12-02) | **Stale:** taken before the R5/R6 JSP migration. Retake from a fresh demo load |
| DB exports | none committed (by rule: no dumps) | A team-approved export of the demo DB after the final seed (S-04/CT-01) |
| Individual contributions | `audit/CONTRIBUTION_FINDINGS.md` (git evidence only), `HUMAN_SQL_PACKET_R5.md` authorship table | **Missing:** per-member statements, which each member must write. Git metadata does not establish authorship |

## 8. Test results

Isolated scratch DB `city_recreation_remed`, reset before each deploy; Tomcat 11 on 8083.

| Run | Build | Result |
|---|---|---|
| Page tests after each package (`test_pages_jsp.py`, `test_favorites.py`, booking/my-events/profile groups) | `609ec97`, `e957d30` | all passed |
| Full run 3 (header, logout, image forms) | WAR `fa44713f` | **stopped at 63 tests** (62 passed, 1 skipped, 0 failed) to fold the SQL cleanup into one final run |
| Targeted run (cancel with event, cancel with images, admin cancel, j06, j11, deactivated space, `test_admin_r4`, `test_images`, `test_pages_jsp`) | WAR `009a9e6d` (SQL cleanup, `create_space` retired) | 21 passed, **1 failed**: `test_deactivated_space_hidden` still called `create_space` → `create_space` restored (§3) |
| Re-run of the failed test | WAR `e61c0998` | passed |
| **Final full run** | WAR `e61c0998` (git `e957d30` + this round's uncommitted changes, committed afterwards without further source edits) | **131 passed, 18 skipped, 0 failed**; catalog **24 PASS / 8 PARTIAL** (unchanged from R5; all PARTIALs are BLOCKED_SQL subfeatures). `TEST_MANIFEST.md` regenerated; previous kept as `TEST_MANIFEST_20261203_1926_prev.md` |

**The 18 skips:**
* 15 BLOCKED_SQL (PAY-00/01/01a/02, R-03, B-04)
* 1 BLOCKED_DECISION (Q-2)
* 2 PENDING (JSP migration; seed rework)

Passes rose from 127 to 131 because of the four new page tests.

## 9. Genuine blockers

1. **PAY-01a / PAY-02 / PAY-01b and D-P1..D-P3** (team SQL and decisions). These block:
   * `availability.html` and `admin.html` conversion
   * the Q-2 retarget
   * FR-17..25 fee behavior
2. **ACC-01..ACC-05 (D-19)** block:
   * account activation (FR-31 "manage users" as the team reads it)
   * `login`/`register` conversion
   * retirement of the remaining `JdbcGeneralUserService` reads
3. **FR-30 "edit other people's reservations":** needs a decision on scope, plus SQL.
4. **Teammate map changes on `origin/main`** block `explore.html` conversion until they are merged by the team.
5. **CLK-01, S-04/CT-01, H-20:** unchanged from R5.
