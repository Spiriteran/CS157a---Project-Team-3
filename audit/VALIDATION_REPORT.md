# Build validation and workflow report

## 1. Build and deployment identity

| Item | Value |
|---|---|
| Source revision | `bradley-dev` @ `9fd82be` (no uncommitted changes under `src/`) |
| Artifact | `target/spaces-navigator.war`, sha256 `8b6cdfe6d5c75bfd6e395d7cdaf372514ad0540af15f136594d8e48f362b4dbe`. Two rebuilds of the same source gave the same sha256 |
| Build | `mvn -q -o clean package -DskipTests`, Java 17 target, run on OpenJDK 22 |
| Server | Apache Tomcat 11.0.29, `CATALINA_BASE=~/cs157a-tomcat-dev`, PID 11766, started with `~/cs157a-tomcat-dev/run.sh` |
| URL | http://localhost:8080/spaces-navigator/ |
| Effective DB | Built-in default in `DatabaseUtil`: `jdbc:mysql://localhost:3306/city_recreation`, user `root`, because the dev start script sets no DB env vars. **Demo and read-only use only.** |
| Test deployment | None. The isolated Tomcat (port 8081) needs H-13; the harness refuses to start it without restricted credentials |
| Old server | brew `tomcat@9` was serving an older `spaces-navigator.war` (from `a9c5cdc`) on 8080. It was stopped with `brew services stop tomcat@9` after checking it was only the dev copy. Undo with `brew services start tomcat@9` |
| DB backup | taken before any change (file name and sha256 kept in the owner's local backup notes, not in the repo). Nothing has been restored from it; the clean baseline used on 2026-12-03 is described in `audit/handoff/RESTORE_PROCEDURE.md` |

## 2. Test results on this build

`E2E_BROWSER_CHANNEL=chrome python3 -m pytest e2e` → **29 passed, 44 not run, 0 failed** (about 46 s).
- 29 PASS: read-only guest cases (smoke, FR-01/02/03/04/05/06/07, refusals on signed-out requests, the image endpoint's blocked state).
- 37 BLOCKED_ENVIRONMENT: every data-changing case and all 14 journeys. No isolated DB exists (H-13).
- 5 BLOCKED_SQL: H-1, H-4, H-14, H-15 and H-19.
- 2 BLOCKED_DECISION: Q-2 and Q-8.

The isolation gate itself was checked three ways. Each was refused with BLOCKED_ENVIRONMENT:
`E2E_DB_NAME=city_recreation` ("is the development database"), `E2E_DB_USER=root` ("a restricted user is required"), and an unknown user ("cannot open city_recreation_test").

Manual browser checks on this build, in the built-in browser with no sign-in:
- Search "court" returns the 4 names containing "court"; city=Fremont returns 1.
- The events page shows events 1, 2, 5 and 6 (= FR-4) with no console errors.
- `Auth.safeNext` rejects off-site and `javascript:` targets.

SQL provenance check: `python3 audit/tools/sql_fragment_check.py da2644f` → 0 new SQL-looking literals in `src/main/java`. Nothing in `e2e/` matches a SQL statement pattern.

## 3. Workflow report (14 journeys)

Every journey is written (`e2e/test_journeys.py`) and every one is **BLOCKED_ENVIRONMENT**. None has run, so none is claimed to work.

| # | Journey | FRs | Actors (separate contexts) | Status |
|---|---|---|---|---|
| J01 | Guest searches, registers, favorites, saves preferences | 01 08 12 13 | 1 | BLOCKED_ENVIRONMENT |
| J02 | Register wanting reservations → phone code upgrade → billing → book → history | 08 10 19 22 23 | 1 | BLOCKED_ENVIRONMENT |
| J03 | Two users race one slot; exactly one wins | 20 21 22 | 2 | BLOCKED_ENVIRONMENT |
| J04 | Public event; member RSVPs and comments; guest sees no e-mails | 04 07 14 15 26 | 3 | BLOCKED_ENVIRONMENT |
| J05 | Private event, invitation, invitee RSVP and comment; stranger and guest get 404 | 07 14 15 26 | 4 | BLOCKED_ENVIRONMENT |
| J06 | Host cancels; invitee loses event; another user books the freed slot | 22 25 26 | 3 | BLOCKED_ENVIRONMENT |
| J07 | Move a reservation; someone else books the old slot | 22 24 | 2 | BLOCKED_ENVIRONMENT |
| J08 | Admin adds facility, space and slot; user finds it by search and books | 01 22 28 29 | 2 | BLOCKED_ENVIRONMENT |
| J09 | Admin promotes a signed-in user; nav updates without sign-in | 09 22 31 | 2 | BLOCKED_ENVIRONMENT |
| J10 | Admin demotes a reservation user; next booking refused | 17 31 | 2 | BLOCKED_ENVIRONMENT |
| J11 | Admin cancels a reservation with an event; event gone | 25 30 | 2 | BLOCKED_ENVIRONMENT |
| J12 | Admin removes a member's comment | 15 32 | 2 | BLOCKED_ENVIRONMENT |
| J13 | Same account in two contexts; sign-out in one only | 09 10 | 2 | BLOCKED_ENVIRONMENT |
| J14 | OPEN_PLAY walk-up: note, no button, booking refused | 05 06 17 | 1 | BLOCKED_ENVIRONMENT |

## 4. Fresh-init check (inspection of `schema.sql`, nothing loaded)

| Table | Seed rows | | Table | Seed rows |
|---|---|---|---|---|
| CITY | 10 | | RESERVATION | 10 |
| FACILITY | 10 | | EVENT | 10 |
| SPACE | 12 | | EVENT_PARTICIPANT | 10 |
| TIME_SLOT | 17 | | COMMENT | 10 |
| ROLE | 3 | | IMAGE | 10 |
| USER | 10 | | SYSTEM_LOG | 10 |
| PREFERENCE | 10 | | USER_FAVORITE | 11 |
| SLOT_LOCK | 4 | | | |

13 of 15 tables have at least 10 rows, so the "10 tables × 10 tuples" requirement holds. The quality caveats (expired locks, missing image files, lowercase stubs) are listed as H-11. Most of the current seed, including the relative-date slots and billing UPDATEs, came from agent-written commit `2edff67`, so it is also under H-21 review. A real fresh init (loading the script into an empty database) was **not run**: that needs H-13.

## 5. Web structure (reported, not rewritten)

- There are no JSPs, JAX-RS or Spring. The front end is 13 static HTML pages plus `js/auth.js` and `js/fr-api.js`. They call 14 `@WebServlet` JSON endpoints: `/api/fr`, `/api/home`, `/api/spaces/search`, `/api/auth/*` (array mapping), `/api/account/*`, `/api/user/*`, `/api/events/*`, `/api/discussions`, `/api/booking`, `/api/reservations/*`, `/api/my-events`, `/api/admin/*`, `/api/admin-console` and `/api/images`.
- Two pairs of routes overlap:
  - **Booking:** `/api/booking` (used by `reservations.html`) and `/api/reservations/*` (used by `availability.html`).
  - **Admin:** `/api/admin/*` (JSON REST style) and `/api/admin-console` (action field).

  Both routes in each pair now apply the same rules: eligibility, space checks, DB-role admin check. Merging each pair is a reasonable cleanup but was not done, to avoid rewriting teammates' work.
- The service layer (`JdbcGeneralUserService`) exists only for users, RSVPs, comments, favorites and preferences. Other servlets open JDBC connections directly.

## 6. ERD, normalization and slot-state notes

- **Column names.** The ERD has `payment_info`, `billing_add` and `expire_at`. The schema and code use `payment_method_stub`, `billing_address` and `expires_at`. The ERD should be updated to match (a documentation fix, not a schema change).
- **TIME_SLOT status.** The DB design lists AVAILABLE, RESERVED, OPEN_PLAY and CLOSED, and the schema CHECK matches. Code writes RESERVED only in the release path (`freeSlot` sets RESERVED back to AVAILABLE). Confirming does not set RESERVED; FR-3 derives OCCUPIED from the reservation and lock rows instead. The stored status and the derived state can therefore disagree. Pick one source of truth (see H-20).
- **EVENT_PARTICIPANT status** includes INVITED in the schema. It is now used by invitations.
- **Normalization.** USER mixes identity with billing and payment placeholders. That is acceptable at this scale; 3NF holds, since no non-key column depends on another non-key column. RESERVATION's generated `active_slot_id` plus its unique key enforces one confirmed reservation per slot without a trigger.
- **No ON DELETE CASCADE anywhere.** Cleanup order lives in Java (`deleteEventOf`). That is why the event-image delete (H-1) blocks cancellation.
