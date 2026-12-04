# Post-demo remediation, round 5

Date: 2026-12-03 (deadline Tuesday 2026-12-08). Branch `bradley-dev`, local commits only (nothing pushed, nothing merged into `main`). Every mutating test ran against the scratch database `city_recreation_remed` on a private Tomcat 11 at port 8083. The demo database `city_recreation` and the 8080/8081 instances were not touched.

## 1. Decisions reconciled

| ID | State | Where |
|---|---|---|
| D-17 rev | Demotion changes the role only. Reservations preserved, holds neither released nor extended. A demoted or inactive user cannot confirm unless eligibility returns before the hold expires. Confirm and demotion serialize on the USER row | `FR_DECISION_REGISTER.md`; §2 here |
| D-18 rev | Three properties (access fee, reservable, reservation fee), six cases W1, W2, R1–R4. Non-reservable means fee 0. Billing only for paid reservations. No real payments | `PAY00_SPEC.md` (rewritten) |
| D-19 | Activation separate from role. "No-account" means an unauthenticated visitor. Reversible deactivation and reactivation | register; `HUMAN_SQL_PACKET_R5.md` ACC-01..05 |
| D-20 | No permanent deletion without explicit approval. FR-28 "(deactivate)" and FR-31 "manages users" do not mandate deletion | register; `SQL_CONTRACTS_DELETE_SPACE_USER.md` parked |
| T-10 | Only the instructor-repository-access part is complete | register |

The superseded D-17 and D-18 rows are kept in the register, struck through, with their old text.

**Decisions that cannot be inferred and are still open:** D-P1..D-P5, D-P9 (FR-18 wording vs D-18 for free reservations), D-P10 (billing check at hold or confirm) in `PAY00_SPEC.md` §7. Also the D-19 attribute (name, default), and whether permanent deletion is ever wanted (D-20). Open from earlier: FR-02 description/hours/rules columns, H-20.

## 2. D-17 rev specification and how it is enforced

* **Demotion** (`AdminServlet.handleUpdateUserRole`) runs in one READ COMMITTED transaction:
  * Lock both USER rows with R-02 rev 2 in ascending `user_id` order.
  * Re-read the acting user's role under that lock; anyone who is no longer ADMIN gets 403.
  * Run A-06, write A-07, commit.
  * Nothing touches RESERVATION or SLOT_LOCK. DEM-01/DEM-02 are not integrated.
* **Confirm** (`BookingServlet.confirm`) holds the same USER row lock (R-02 rev 2, first in the lock order) while it checks eligibility and runs R-08a.
  * If the confirm commits first, the reservation is kept. If the demotion commits first, the confirm sees the new role and is refused.
  * R-08a checks the specific hold (`lock_id`, user, slot), so a replaced hold cannot be confirmed through the old id.
* **Hold expiry** is unchanged (five minutes). A user whose role returns before expiry can confirm.

### Lock experiments (two MySQL sessions on the scratch DB; all rolled back, 0 holds left)
```
E1 (FR31-h): session A holds R-02 rev 2 on user 2 for 4 s; session B runs A-06 with a 1 s lock wait
  B while A holds: ERROR 1205 (HY000) at line 1: Lock wait timeout exceeded; try restarting transaction after 1.1s
  B after A ended: rows changed = 1 

E2 (M-ADM-2): A locks users 2 then 3 (ascending); B tries the same order
  B's first lock while A holds both: ERROR 1205 (HY000) at line 1: Lock wait timeout exceeded; try restarting transaction

E3 (R-08a window): A resolves hold L (B-01); B replaces it with a new hold of the same user (R-06, R-07) and commits; A then checks
  slot 1 hold L = 13
  new hold L2 = 14 | session A output (B-01 row, then R-08a rows, then R-08 rows):
    1
    0
    R-08a rows:	0
    R-08a done
    1
    R-08 done
  cleanup: holds left on slot = 0
```
* E1 shows that demotion waits for a confirm's user lock.
* E2 shows that two admins demoting each other serialize, so one admin always remains.
* E3 shows the window that R-08a closes: R-08 still answers 1 for the newer hold, but R-08a answers 0 for the old lock id.
* Tests: `e2e/test_d17_concurrency.py` (FR31-d..i, FR22-d).

## 3. Account management (D-19, D-20)
There is no account status today. Roles are GENERAL_USER, RESERVATION_USER and ADMIN. Specified behavior:
* An admin deactivates or reactivates an account. An inactive account cannot sign in, hold, confirm, RSVP or comment, and its open session stops on the next request.
* Everything is preserved, and reactivation restores it.
* An admin cannot deactivate themselves, and the last active admin cannot be deactivated.
* Spaces, facilities and cities already have reversible deactivation (N-07c, N-08b, N-09).
* Permanent deletion of either kind is parked (D-20). Statements needed: ACC-01..ACC-05 (packet).

## 4. Sensitivity check of the pushed branch (no history rewrite)
* **Credentials:** none found. The database password is never committed. `DEMO_ACCOUNTS_PRIVATE.md` stays outside the repository.
* **Path disclosure:** the macOS user name appears in absolute local paths in 12 tracked audit/evidence files. This discloses a username, not a credential. New files written in this round use `<private>`/relative paths.
* **Personal data:** team e-mail addresses appear in `audit/CONTRIBUTION_FINDINGS.md`. They are team-internal; the team decides whether to redact them in a new commit.
* **Seed demo passwords** in `e2e/conftest.py` are the public seed test accounts of `schema.sql`, not personal credentials.
* Raw run records, screenshots and dumps of this round are not committed automatically (see §8).

## 5. FR catalog vs written FR text
The written FR text (quoted in `AUDIT_BUNDLE.md` §3.2) is the reference. The P5 PDF is not in the repository. Subfeature IDs are in `e2e/subfeatures.py`; changed texts keep their old wording in its `SUPERSEDED` dictionary.

PASS rows that cover only part of the written FR (catalog narrower than the text):
* **FR-02:** "details" includes description, hours and rules, which the schema does not have (open decision). PASS on the catalog would be partial.
* **FR-11:** phone editing now uses N-02. Account-info items beyond the catalog (e-mail change) are not covered.
* **FR-13:** the catalog covers add, list, remove, no duplicates and no cross-account change. Showing favorites as "quick access" in other pages is not tested.
* **FR-28:** "CRUD" is covered as create/update/deactivate (D-20). B-27 and B-NEW-1 (spaces of a deactivated facility or city still listed) remain until PAY-02.
* **FR-30:** admin reservation management is covered for list/cancel only.
* **FR-31:** "manages users" beyond roles (activation, D-19) is not built.
* **FR-18:** FR-18-c (billing only for paid reservations) is pending PAY-01a/PAY-02. Today billing is required for every reservation.

## 6. SQL integration ledger
* **Received SQL preserved:** `sql/team/received/SQL_R4_SUPPLIED_20261203.sql` and `SQL_R4b_SUPPLIED_20261203.sql`. These are byte-identical copies of the git-ignored `audit/answers/` files.
* **Domain classes:** `com.cityrecreation.sql.{Account,Profile,Favorites,Reservation,Admin,Event,Image}Sql`, generated verbatim by `audit/tools/gen_team_sql.py`. `HumanSql.java` was removed after a check that its 15 constants are text-identical to the domain constants.
* **Integrated:** 50 team statements. They are listed in `HUMAN_SQL_PACKET_R5.md` §4, where authorship is still to be confirmed.
* **Not integrated:** DEM-01 and DEM-02 (contradict D-17 rev); the old R-02 (superseded by rev 2).
* **Provenance** (`audit/sql_provenance.json`): UNESTABLISHED 174, GENERATED 33 (12 team statements text-identical to earlier agent output, 21 outside the team set), NEW_UNRECORDED 38. The ledger `sql_authorship.json` is empty until authors confirm. `sql_provenance.py` now decodes Java string escapes; no earlier revision contained escaped SQL, so earlier results are unchanged.
* **No SQL was authored by the agent in this round.** Missing statements are in `HUMAN_SQL_PACKET_R5.md` §1.

## 7. Remediation packages

| Pkg | Source changes | Tests | FR effect |
|---|---|---|---|
| A: R-02 rev 2 / R-08a, D-17 | `ReservationServlet.requireEligible` (R-02 rev 2), `confirmHeldSlot(..., lockId)` uses R-08a when a lock id is given; `BookingServlet.confirm/update/querySlots` on B-01..B-04 (B-03 must change exactly one row, else 409); `AdminServlet.handleUpdateUserRole` locks both users ascending and re-checks the actor | `test_d17_concurrency.py` (4) | FR31-d..i and FR22-d now tested; FR-31 still partial on "manages users" (D-19) |
| B: images | `ImageServlet` rewritten (the 501 is gone): upload event/comment image (N-05a/b lock+count in READ COMMITTED, N-03 insert; file stored first, removed on failure), list (N-04a/b), retrieve (N-13 + EventAccess visibility, `nosniff`), delete (N-13, N-06; file removed after commit); uploader, host or admin may delete. Event card shows strips and upload forms | `test_images.py` (8) | FR27-a..d, FR07-f |
| C: E-01i, clock | `EventServlet.handleInvite` reads SQL warnings: 1452 → 404, 1062/none → 409. `SpaceSearchServlet` no longer filters "future" with the JVM clock (B-04's `NOW()` decides). Residual: `AdminServlet.slotTimeProblem` still uses the JVM clock until CLK-01 | readonly invite/search tests | FR26 invite errors; B-21 closed for search |
| D: deactivated facility/city | none possible without SQL: the FR-1..6 catalog reads, U-03 and B-04 need revised statements that test `FACILITY.is_active` and `CITY.is_active` (PAY-02 in the packet) | — | B-27, B-NEW-1 open |
| E: attribution | favorites tests carry `FR13` + `FR13-a`; FR13 markers were already in the module (the audit read an older file) | `test_favorites.py` | — |
| F: FR24-c | deterministic: admin creates a slot starting two minutes ahead, a seed reservation user books it, the test waits past the start and the move is refused with 409, reservation unchanged | `test_restored.py::test_started_reservation_cannot_move` | FR24-c no longer skips on missing data |
| JSP | favorites page moved to `FavoritesPageServlet` + `favorites.jsp` at the same address `/favorites.html`; remove is a CSRF form with Post/Redirect/Get; JSON route kept for explore | `test_favorites.py::test_favorites_page_is_server_rendered_and_removes_by_form` | none (architecture) |

## 8. Servlet/JSP inventory (authoritative, from the source tree at this commit)

**Server-rendered pages (servlet → JSP):**
| Address | Servlet | View | Phase |
|---|---|---|---|
| `/home` (`home.html` redirects) | `HomePageServlet` | `home.jsp` | M1 |
| `/events` (`events.html` redirects) | `EventPageServlet` | `events.jsp` + `jspf/event-card.jsp` | M1 (plus RSVP/comment forms) |
| `/discussions` (`discussions.html` redirects) | `DiscussionPageServlet` | `discussions.jsp` | M1 |
| `/favorites.html` | `FavoritesPageServlet` | `favorites.jsp` | M2 (new) |
| `/admin/locations` | `AdminLocationsServlet` | `admin-locations.jsp` | M5 (partial) |
| `/admin/log` | `AdminLocationsServlet` | `admin-log.jsp` | M5 (partial) |

**Static pages still loading data with `fetch` (9):** `index.html`, `explore.html` (map, search, favorite toggle), `availability.html`, `reservations.html`, `my-events.html`, `profile.html`, `login.html`, `register.html`, `admin.html`.

**JSON servlets still used by those pages (kept working):** `/api/account/*`, `/api/admin-console`, `/api/admin/*`, `/api/booking`, `/api/discussions`, `/api/events/*`, `/api/fr`, `/api/home`, `/api/my-events`, `/api/reservations/*`, `/api/spaces/search`, `/api/user/*`, `/api/images`, `/api/images/*`, `/api/auth/*` (AuthServlet), and `/api/health/db` for the test harness.

**Reconciling the M0/M1 counts:** `ROUTE_MIGRATION_PLAN.md` §5 said "M1: 1 of 6". In fact home, events and discussions are done (3 of the 6 M1 pages). Explore with its map, space details and availability remain. Two admin pages (M5) and favorites (M2) were done out of order. 6 server-rendered views in total.

**Order for the rest:**
1. profile (M2; reuses U-01/N-02/R-01).
2. login/register (M2; session renewal and safe-next must be kept).
3. reservations and my-events (M3; their actions are the booking transactions above, kept in the same servlets).
4. availability (M1/M3).
5. explore plus map (largest; Rishil's map code).
6. admin (M5).
7. M6 removes JSON routes only when no page or test uses them.

## 9. Test runs of this round (isolated scratch DB `city_recreation_remed`, Tomcat 11 on 8083)

| Run | Build (WAR sha256 prefix) | Result |
|---|---|---|
| full `-m full`, before this round's image/B-21/FR24-c/favorites-page changes | `a27be5b` | 119 passed, 23 skipped, 0 failed |
| targeted: images, favorites, read-only | `44cc553` | 45 passed |
| targeted: D-17 (4), FR24-c, favorites redirects/guest pages (first attempt) | `44cc553` | 3 passed, 1 failed: `test_two_admins_demoting_each_other_leave_one_admin` `KeyError: 'rows'`. Cause: the Mac idle-slept on battery mid-run (pmset log; 45-minute gap with no requests in the Tomcat access log), and the root admin's session expired. Not a code fault |
| same selection, machine kept awake | `44cc553` | 11 passed in 3.5 min |
| **full `-m full` after a fresh reset** | `44cc553` | **127 passed, 18 skipped, 0 failed** (run record `20261203_191733_5e71f0c_44cc553552c8.json`, not committed) |

The 18 skips are 15 BLOCKED_SQL (PAY-01a/PAY-02), 1 BLOCKED_DECISION (Q-2 pay-to-play policy) and 2 PENDING (JSP migration not finished; seed rework S-04).

The manifest line "ran against the owner's dev DB" is the harness's label for its `E2E_ALLOW_DEV_DB` opt-in path. In this round that path pointed at the scratch DB, verified fail-closed through `/api/health/db`. The demo DB was not used.

### FR status (catalog, from `TEST_MANIFEST.md` at this run): PASS 24, PARTIAL 8

* **PARTIAL:** FR01 (f, g), FR02 (b), FR03 (c), FR05 (d, e, f), FR06 (e), FR18 (c, new), FR22 (c), FR28 (d). All of these are BLOCKED_SQL on PAY-01a/PAY-02.
* **Newly PASS on the catalog:** FR07 (f, private images), FR24 (c, deterministic), FR27 (a–d), FR31 (d–i, D-17 rev).
* **Catalog PASS that is narrower than the written FR (§5):** FR-11, FR-13, FR-30 and FR-31.
  * FR-31's PASS covers roles only; account activation (D-19) is not built.
  * FR-28 stays PARTIAL, and B-27/B-NEW-1 are open in addition.
  * FR-02 is PARTIAL in the catalog and also lacks description/hours/rules.

## 10. Remaining bugs and risks
* B-27, B-NEW-1: spaces of a deactivated facility or city are still listed and bookable (needs PAY-02 revised reads).
* The admin past-slot check uses the JVM clock (CLK-01).
* Billing is still required for free reservations until PAY-01a/PAY-02 (D-18 rev, D-P9).
* Duplicate pre-team statements remain in `JdbcGeneralUserService` (different output columns; not replaced without team text).
* Comment-image upload requires a reservation role (FR-27 actor reading); a general user can comment but not attach images.
* Race tests are timing evidence. The deterministic proof of the lock order is §2 (E1–E3).
* Authorship of the 50 integrated statements is unconfirmed (`HUMAN_SQL_PACKET_R5.md` §4).
* JSP migration: 9 static pages remain. The architecture rule is not yet met.
* Long E2E runs need the machine awake (one false failure this round).
