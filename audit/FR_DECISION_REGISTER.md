# FR and decision register

**Build:** `bradley-dev` at `9fd82be`. WAR sha256 `8b6cdfe6d5c75bfd6e395d7cdaf372514ad0540af15f136594d8e48f362b4dbe`, deployed to Tomcat 11.0.29 (`~/cs157a-tomcat-dev`, PID 11766) at http://localhost:8080/spaces-navigator/, connected to the `city_recreation` dev DB as root (demo only; never used by state-changing tests).
**Test run:** `e2e/results/manifest.json`, summarized in `TEST_MANIFEST.md`. 29 PASS, 37 BLOCKED_ENVIRONMENT, 5 BLOCKED_SQL, 2 BLOCKED_DECISION, 0 FAIL.

> **Update 2026-12-03.** The status table below is from build `9fd82be` and is historical. Current recorded status: the full run `e2e/results/runs/20261202_234455_b6f18f4_473da7ea11cc.json` gives 26 FRs PASS and 6 PARTIAL (FR-11b, FR-24c, FR-25c, FR-27b, FR-28b, FR-32c/d). After D-17 and the paid-access proposal (D-18), the passes for **FR-01, 02, 03, 05, 06, 18–22, 28, 29 and 31 are stale**. New subcases are PENDING. Per-FR detail: `PAYMENT_DEMOTION_PROPOSAL.md` §4.

The canonical IDs are FR-01..FR-32 from `AUDIT_BUNDLE.md`. Old proposal IDs are aliases: proposal FR-1..5 → FR-01..05; FR-6 map → FR-06; FR-6 auth → FR-08/09/10; FR-7 → FR-12; FR-8 → FR-13; FR-9 → FR-14; FR-10 → FR-15/16.

**How to read the status column.** It applies only to this build. PASS means every case for that FR that could run did run and pass, and no write path is left untested. PARTIAL means some cases passed and others are blocked or unbuilt. BLOCKED_ENVIRONMENT means the code is implemented but its data-changing tests need the isolated test DB (H-13), so it is **unverified**. Every FR touches SQL that H-21 must review, so **no FR is PR-eligible to main yet** (see `PR_CANDIDATES.md`).

| FR | What | Status | Tests (pass/blocked) | New human SQL needed | Main files | Evidence |
|---|---|---|---|---|---|---|
| FR-01 | Search/filter by name, city, type, availability, date | **PASS** (read path) | 3 / 2 env (journeys) | — | `SpaceSearchServlet.java`, `explore.html` | partial-name match, city+type, past date returns nothing, bad date 400, OPEN_PLAY excluded from "has open slots" |
| FR-02 | Space details | **PARTIAL** | 1 / 0 | schema has no description/hours/rules columns (needs a schema decision) | `explore.html` modal | type, access mode, price, facility and address shown |
| FR-03 | Current and future availability | **PARTIAL** | 2 / 0 | H-20 (tell held from reserved) | `availability.html`, `SpaceSearchServlet` | past slots hidden in UI and search; FR-3 query still returns them |
| FR-04 | Public events | **PASS** | 1 / 1 env | — | `events.html` | cards shown = FR-4 rows exactly |
| FR-05 | Access-mode labels; OPEN_PLAY not reservable | **PARTIAL** | 2 / 2 env | — | `BookingServlet.requireReservableSpace`, `availability.html`, `reservations.html` | walk-up note, no Reserve button; booking refusal untested (env); PAY_TO_PLAY is Q-2 |
| FR-06 | Interactive map | **PASS** (read path) | 2 / 1 env | — | `explore.html`, `css/app.css` (Rishil `ce60d40`) | pins → availability page; empty city message; event links match FR-4 by space |
| FR-07 | Guest restrictions, private protection | **PASS** (guest side) | 3 / 3 env | — | `EventAccess.java`, `EventServlet.java` | non-public event ids 404 on detail, participants and comments; no e-mails or user ids to guests; no RSVP/comment UI |
| FR-08 | Register + verify; everyone starts GENERAL | BLOCKED_ENVIRONMENT | 0 / 4 | — | `AuthServlet.java`, `register.html` | legacy `/api/user/register` 410 (PASS) |
| FR-09 | Sign in/out, session renewal, safe redirect | **PARTIAL** | 2 / 4 | — | `AuthServlet.establishSession`, `Authz.java`, `auth.js` | legacy login 410 (PASS); renewal and redirect unverified |
| FR-10 | 2FA (simulated) | BLOCKED_ENVIRONMENT | 0 / 4 | — | `AccountServlet.java`, `login.html`, `profile.html` | — |
| FR-11 | Profile/account info | **BLOCKED_SQL** (phone) | 0 / 1 env, 1 sql | **H-4** phone update | `profile.html` | — |
| FR-12 | Preferences: mapping, validation, persistence | BLOCKED_ENVIRONMENT | 0 / 2 | — | `UserServlet.normalizePreferences/preferenceProblem`, `profile.html` | old xfail removed with the quarantined suite; new test not yet run |
| FR-13 | Favorites | BLOCKED_ENVIRONMENT | 0 / 2 | — | `UserServlet.java`, `explore.html`, `favorites.html` | — |
| FR-14 | RSVP GOING/MAYBE/DECLINED, private needs invite | **PARTIAL** | 1 / 4 | — | `EventServlet.java`, `events.html` | guest has no RSVP controls |
| FR-15 | Comments | see TEST_MANIFEST.md | — | none (Q-8 closed: comments always on, D-13) | `EventServlet.java`, `events.html`, `discussions.html` | — |
| FR-16 | Delete own comment only | BLOCKED_ENVIRONMENT | 0 / 1 | — | `EventServlet.java` | — |
| FR-17 | General users cannot reserve | **PARTIAL** | 7 / 3 | — | `BookingServlet.canReserve`, `ReservationServlet` | the 7 passes are signed-out refusals; the general-user refusal is untested |
| FR-18 | Eligibility before booking | BLOCKED_ENVIRONMENT | 0 / 1 | — | `ReservationServlet.requireEligible` | — |
| FR-19 | Billing/payment placeholder | BLOCKED_ENVIRONMENT | 0 / 3 | — | `AccountServlet /billing`, `profile.html`, `availability.html` | — |
| FR-20 | Temporary lock | BLOCKED_ENVIRONMENT | 0 / 4 env, 1 decision | — | `ReservationServlet.holdSlot` | — |
| FR-21 | Concurrent attempt rejected | BLOCKED_ENVIRONMENT | 0 / 2 | — | `SLOT_LOCK` unique, `FOR UPDATE` | earlier audit probe P6b (pre-change build) |
| FR-22 | Confirm | BLOCKED_ENVIRONMENT | 0 / 7 | — | `BookingServlet.confirm` | — |
| FR-23 | View own reservations | BLOCKED_ENVIRONMENT | 0 / 2 | — | `reservations.html` | — |
| FR-24 | Edit by space/date/time | BLOCKED_ENVIRONMENT | 0 / 3 | — | `reservations.html` edit panel, `BookingServlet.update` | — |
| FR-25 | Cancel: dialog, transactional cleanup, slot restored | **BLOCKED_SQL** (event images) | 0 / 3 env, 1 sql | **H-1** | `ReservationServlet.cancelAndFree/deleteEventOf` | events with event-level images: 409 and rollback |
| FR-26 | One event per reservation; invitations | BLOCKED_ENVIRONMENT | 0 / 5 | — | `MyEventsServlet`, `EventServlet /invite`, `my-events.html`, `events.html` | — |
| FR-27 | Images | **BLOCKED_SQL** | 1 / 1 sql | **H-14** | `ImageStore.java`, `ImageServlet.java` | endpoint answers 501 BLOCKED_SQL (PASS); file validation code exists but is unexercised |
| FR-28 | Admin cities/facilities/spaces | **BLOCKED_SQL** (cities) | 0 / 2 env, 1 sql | **H-15, H-16, H-17** | `admin.html`, `AdminServlet` | — |
| FR-29 | Admin time slots | BLOCKED_ENVIRONMENT | 0 / 2 | — | `AdminServlet.slotTimeProblem`, `admin.html` | — |
| FR-30 | Admin reservations | BLOCKED_ENVIRONMENT | 0 / 2 | — | `AdminConsoleServlet` | — |
| FR-31 | Admin roles | **PARTIAL** | 7 / 3 | — | `admin.html` users panel, `AdminServlet` | the 7 passes are signed-out refusals |
| FR-32 | Moderation and logging | **BLOCKED_SQL** (viewer) | 0 / 2 env, 1 sql | **H-18, H-19** | `AdminConsoleServlet`, `AuthServlet.logLogin` | login logging added through the existing `logAction` |

## Decision register

| ID | Decision | Source | Effect |
|---|---|---|---|
| D-01 | All accounts start GENERAL_USER; reservation access comes from the phone + simulated 2FA upgrade | user | `AuthServlet` ignores the client role |
| D-02 | DB is the role authority; every request reloads the user | user | `Authz.currentUser` |
| D-03 | Old `/api/user/register` and `/api/user/login` disabled (410), SQL text untouched | user / instructor rule | `UserServlet` |
| D-04 | Private events visible to host, participants (incl. INVITED) and admins only | user, DB design | `EventAccess` |
| D-05 | Invitations by exact registered e-mail; no self, no duplicate | user | `EventServlet /invite` |
| D-06 | Cancelling deletes the event, its comments, participants and comment images; files deleted after commit; no grace period | user | `ReservationServlet.deleteEventOf` |
| D-07 | OPEN_PLAY not reservable | user, DB design | `BookingServlet.requireReservableSpace` |
| D-08 | Images: JPEG/PNG/WebP, 5 MB, 5 per event, 3 per comment, stored outside the WAR | user | `ImageStore` |
| D-09 | ~~Keep the city_recreation seed; no restore~~ **Superseded by D-16** | user | — |
| D-10 | No schema expansion without approval | user | Q-8, FR-02 columns deferred |
| D-11 | Notification preference stored only; nothing is sent | user | `UserServlet` |
| D-12 | Images and private invitations are required functionality | user (reaffirmed 2026-12-02) | FR-26, FR-27 |
| D-13 | Hosts cannot disable comments (closes Q-8) | user | no schema change |
| D-14 | Images: JPEG and PNG only. WebP is refused until a decoder is available, because uploads must be really decoded | agent (from "only where real decoding exists") | `ImageStore.requireDecodes` |
| D-15 | Data-changing tests may run against the owner's own `city_recreation` dev instance ("you can just work directly on the existing SQL instance", 2026-12-02); the harness still checks the effective DB and requires a backup | user | `E2E_ALLOW_DEV_DB=1`, `E2E_DEV_BACKUP`; supersedes the isolation requirement H-13 for this checkout |
| D-16 | Restore `city_recreation` to the clean pre-test baseline ("Restore it", 2026-12-02), and accept it with commit `74c71ab` as the rehearsal checkpoint (2026-12-03). No further data-changing tests until after the team meeting | user | `audit/handoff/RESTORE_PROCEDURE.md` |
| D-17 | **Revised 2026-12-03 evening (supersedes D-17a–g).** Demotion changes the role only. CONFIRMED reservations stay in the database unchanged; an admin may cancel them explicitly (FR-30). Live holds are neither released nor extended; they expire after the normal five minutes. A demoted (or inactive, D-19) user cannot confirm a hold unless eligibility is regained before it expires. Restoring the role restores access to the preserved reservations. Confirm vs demotion serialize on the USER row (R-02 rev 2 `FOR UPDATE OF u`): confirm committed first → reservation kept; demotion committed first → confirm refused. Self-demotion refused; an admin's own role is re-read under the same lock. DEM-01/DEM-02 (cancel outstanding bookings, release all holds) contradict this and are **not integrated** | user | `REMEDIATION_R5.md` §2; FR31-d..h revised |
| ~~D-17 (first version)~~ | Superseded. Was: **Approved 2026-12-03 (D-17a–g as recommended).** Demotion to GENERAL_USER cancels CONFIRMED reservations whose slot has not ended, releases holds and RESERVED slots (CLOSED/OPEN_PLAY kept), removes their events, keeps CANCELLED history and attended RSVPs; self-demotion refused; new role on the next request. Booking and demotion serialize on the user row (one lock order) | user | `HUMAN_SQL_ASSIGNMENT.md` §0.1/§0.4; FR31-d..h pending |
| D-18 | **Revised 2026-12-03 evening.** Three independent properties per space: access fee (physical access; paid on site/externally, never in the app), reservable (yes/no), reservation fee. Six cases (W1, W2, R1–R4). Pay-to-play = access fee > 0 or reservation fee > 0; pay-to-reserve = reservable and reservation fee > 0. A non-reservable space has no reservation fee. Confirming a **paid** reservation requires the existing simulated billing; a paid access fee alone never requires billing. No real payment, no card data. Fee amounts are kept and shown. OPTIONAL/REQUIRED booking modes of the earlier draft are dropped | user | `PAY00_SPEC.md` (rev); open D-P1..P5, D-P9, D-P10 |
| ~~D-18 (first version)~~ | Superseded. Was: **P1 approved 2026-12-03.** Per-space entry fee, booking mode (none/optional/required), booking fee per slot, notes, informational link replace `access_mode`/`price`. Membership in notes only; no real payment or external booking; mock billing and eligibility kept. Physical schema = human task PAY-00/PAY-01 | user | `PAYMENT_DEMOTION_PROPOSAL.md` §5; FR-01..03, 05, 06, 18–22, 28, 29 stale until done |
| D-19 | **2026-12-03 evening.** Account activation status is separate from role. "No-account user" means an unauthenticated visitor, never a stored role. Preferred behavior: reversible deactivation/reactivation that preserves reservations, favorites, preferences, comments and logs. An inactive account cannot sign in, hold, confirm, RSVP or comment; reactivation restores everything. Needs a human-authored USER status attribute and statements (ACC-01..ACC-05) | user | `HUMAN_SQL_PACKET_R5.md` §ACC |
| D-20 | **2026-12-03 evening.** No permanent deletion of accounts or of structural location records (city, facility, space) without explicit approval. Reading of the FR text: FR-28 "Admin CRUD cities, facilities, spaces (deactivate)" names deactivation as the delete; FR-31 "assigns/revokes roles, manages users" names no deletion. Neither makes permanent deletion mandatory. `SQL_CONTRACTS_DELETE_SPACE_USER.md` stays a parked contract | user | G-1, G-2 closed as "not required" pending team confirmation |
| T-10 | Instructor repository access **confirmed** (2026-12-03 evening). Only that part is complete; the rest of T-10 stays open | user | course checklist |
| Q-2 | PAY_TO_PLAY reservable? | **Replaced by D-18** | Today still bookable like RESERVATION_ONLY. Under D-18, bookability comes from a separate booking mode, never from the admission fee |
| Q-6 | Admins may book? | **open** | allowed today |
| Q-7 | Demotion vs existing reservations | **Closed by D-17** | Old default ("kept") superseded |
| Q-8 | Per-event comment enable flag | **Closed 2026-12-02: hosts cannot disable comments.** No schema field | Comments are always on for anyone who can see the event; `test_comments_enable_disable` removed |
