# Route inventory and Servlet/JSP migration plan

**Course rule** (3-Tier slides pp. 13–14): JSP is the taught view technology; scriptlets are discouraged; "You are not allowed to use Spring Boot & REST API for this course project."

**Today:** 13 static HTML pages call 15 servlet routes with `fetch` and JSON, which is a REST-style API. **This app is not compliant yet**, and nothing in this plan has been implemented. The plan does not rename routes cosmetically: an `/api/…` servlet renamed to `/x` but still answering JSON to `fetch` is still the same architecture.

## 1. Inventory (`74c71ab`)

### Servlet routes

| Route | Servlet | Methods | Answers | Page callers (`fetch` sites) | Duplicate / note |
|---|---|---|---|---|---|
| `/api/auth/*` (login, register, verify-email, resend-email-code, verify-2fa, logout, me) | AuthServlet | GET, POST | JSON | `js/auth.js` (7) | — |
| `/api/account/*` (billing, upgrade/start, upgrade/verify) | AccountServlet | POST | JSON | profile.html | — |
| `/api/user/*` (me, preferences, favorites; register, login → 410; rsvp, comments → forwarded) | UserServlet | GET, POST, DELETE | JSON | profile.html, explore.html, favorites.html | rsvp/comments duplicate `/api/events/*`; register/login dead (U-05/U-06) |
| `/api/spaces/search` | SpaceSearchServlet | GET | JSON | explore.html | — |
| `/api/fr` | FunctionalRequirementServlet | GET | JSON **including each query's text** | `js/fr-api.js` (explore map, events, home) | echoing statement text to the browser should go |
| `/api/home` | HomeServlet | GET | JSON | home.html | — |
| `/api/reservations/*` (POST create, eligibility, lock, cancel, event; GET list) | ReservationServlet | GET, POST | JSON | availability.html (create, eligibility, lock) | GET list and `/event` have no caller (R-12, R-13); cancel duplicates `/api/booking` |
| `/api/booking` | BookingServlet | GET, POST | JSON | reservations.html (8) | second booking route |
| `/api/events/*` (detail, mine, participants, comments, rsvp, invite; DELETE comment) | EventServlet | GET, POST, DELETE | JSON | events.html, my-events.html, discussions.html | — |
| `/api/my-events` | MyEventsServlet | GET, POST | JSON | my-events.html | event create also in `/api/reservations/event` |
| `/api/discussions` | DiscussionServlet | GET | JSON | discussions.html | — |
| `/api/images` | ImageServlet | GET, POST | JSON (501 until H-14) | **none** | — |
| `/api/admin/*` (users, users/role, facilities, spaces, slots) | AdminServlet | GET, POST | JSON | admin.html | overlaps `/api/admin-console` (space insert, slot status) |
| `/api/admin-console` | AdminConsoleServlet | GET, POST | JSON | admin.html | — |
| `/api/health/db` | DbIdentityServlet | GET | JSON | e2e harness only | dev diagnostic, enabled by `EXPOSE_DB_IDENTITY` |

### Pages and `fetch` call sites

| Page | Call sites |
|---|---|
| admin.html | 8 |
| reservations.html | 8 |
| events.html | 6 |
| profile.html | 5 |
| discussions.html | 4 |
| my-events.html | 4 |
| availability.html | 2 |
| explore.html | 2 (+ map via `js/fr-api.js`) |
| favorites.html | 2 |
| home.html | 1 |
| `js/auth.js` (all pages) | 7 |
| index.html, login.html, register.html | via `js/auth.js` |

### Tests

* The e2e suite references `/api/…` **159 times**: flows 7, journeys 30, isolated 48, readonly 28, restored 42, conftest 4.
* Most write checks call the JSON routes directly. Every converted route therefore needs its tests rewritten to drive the form and page, before the JSON route is removed.

### Build

* No JSP or JSTL in the project.
* `pom.xml` has servlet-api, mysql-connector and gson.
* Tomcat 11 ships the JSP engine, but not JSTL. Avoiding scriptlets needs JSTL (Jakarta Tags) added as a dependency.

## 2. Target pattern

* **One servlet per page area**:
  * `doGet` loads data with the existing DAO methods and `forward`s to `WEB-INF/jsp/<page>.jsp`;
  * `doPost` performs one action and then **redirects** (Post/Redirect/Get), with a flash message in the session.
* **JSP with EL and JSTL only.** No scriptlets, and no SQL in JSP.
* **Forms:** HTML forms with a per-session CSRF token. Errors are re-rendered with the user's input.
* **Data access:**
  * Keep the SQL constants where they are (they carry the provenance ledger), and move the JDBC code into small DAO classes per area.
  * Moving a constant changes only its file/line; its hash, and therefore its ledger entry, stays the same.
  * **No SQL text changes as part of the migration.**
* **Map:**
  * The JSP renders the marker data into the page as a data attribute or JSON island.
  * Leaflet draws from that, and filters are GET form parameters.
  * The map needs no API call.
* **Images:** a servlet streams the file bytes (`GET /images?id=`, authorized via N-13). That is serving a resource, not an API. Upload is a multipart form POST.
* **Hold countdown:** the expiry time is rendered into the page; JavaScript only counts down and never calls the server.
* **`/api/fr`:** removed. The FR demo pages render their results through JSP. Statement text is shown, if wanted for the report, from the source file, not echoed by the server.
* **`/api/health/db`:** kept only for the harness, moved under a non-public `dev` path and disabled unless `EXPOSE_DB_IDENTITY=1`. Or replaced by a check in the harness itself.

## 3. Phases and regression gates

Each phase ends with its own gate:

* the targeted headed E2E for the phase's FRs;
* the full suite on the exact WAR, with an explicit dev-DB opt-in and a backup;
* `sql_provenance.py --strict` showing no NEW_UNRECORDED;
* no route of that phase left answering JSON to the pages.

| Phase | Scope | FRs | Depends on | Gate |
|---|---|---|---|---|
| M0 | JSTL dependency, JSP layout (header, nav, flash), CSRF filter, PRG helper, DAO skeleton; page tests that drive forms (new `flows_html.py`) | — | team approval of this plan | build; one sample page test |
| M1 | Read-only pages: home, explore + map, space details, availability (view only), public events, discussions (read) | 01–07 | M0 | R: suite rewritten to pages, all PASS |
| M2 | Accounts: register, verify, login, 2FA, logout, profile, billing, upgrade, preferences, favorites | 08–13, 19 | M0; N-02 (H-4) for FR-11b | FR-08..13, 19 tests via forms |
| M3 | Booking: hold, confirm, list, move, cancel (one route; `/api/reservations` and `/api/booking` merged) | 17–25 | **batch 1 human SQL integrated first** (the same files) | J03 race, FR-17..25 via forms |
| M4 | Events: my events, invitations, RSVP, comments, image upload/list/delete | 14–16, 26, 27 | batch 2 and 3 SQL | FR-14..16, 26, 27 via forms |
| M5 | Admin: catalog, slots, reservations, roles (demotion), moderation, log viewer | 28–32 | batch 4 SQL; D-17 | FR-28..32 via forms |
| M6 | Remove `/api/*` servlets, Gson, `fetch` code and `js/fr-api.js`; delete U-05/U-06, R-12/R-13 | all | M1–M5 | `grep fetch(` = 0 in pages; full suite PASS |

**Not before:**

* M3–M5 must not start on a file while its human SQL batch is being integrated. Integrate the batch first, then convert, so a person's statement is never moved mid-review.
* Removing a JSON route waits until every test that used it drives the page instead.

## 4. App-only work that can run in parallel with the SQL homework

None of the following touches SQL:

1. M0 scaffolding (JSTL, layout, CSRF, PRG, DAO skeleton without moving statements).
2. M1 read-only pages (they reuse existing read statements unchanged).
3. E2E: page-driven `flows_html.py`; headed mode (added 2026-12-03; `e2e/README.md`, "Watching a run"); stop writing absolute local paths into run records (T-7).
4. The image UI (upload form, gallery). It renders the 501 "pending" state until H-14 is integrated.
5. Demotion Java helper (`cancelAllOutstanding`), wired behind a flag, with its statements as named placeholders that throw "awaiting DEM-01/DEM-02". It cannot be tested until the SQL arrives.
6. Admin city, facility-edit and log-viewer screens: forms only, showing "pending" until N-07..N-11.

**Not claimed:**

* No page is converted yet.
* Compliance with the architecture rule is claimed only after M6, with `fetch(` absent from the pages and the full suite passing through forms.

## 5. Progress (2026-12-03)

| Phase | State |
|---|---|
| M0 | **Done.** JSTL 3.0 (Jakarta Tags) in `pom.xml`. Views under `WEB-INF/jsp`, so they are not reachable directly (404). Shared header `WEB-INF/jspf/header.jspf`. `PageSupport`: render, Post/Redirect/Get flash, per-session CSRF token, date format. No scriptlets |
| M1 | **1 of 6 pages.** Discussions moved to `/discussions` (`DiscussionPageServlet` + `discussions.jsp`). It reuses `DiscussionServlet.summaries()/comments()` unchanged; their statements were not moved. `discussions.html` redirects there. Posting and deleting stay on the Events page until E-02..E-04 are rewritten (batch 2). Next: public events read view, then space details/availability. Explore waits for the `c1f4a17` reconciliation |
| M1 (2026-12-03 evening) | **3 of 6 pages**: home (`/home`), public events (`/events`, with RSVP and comment forms) and discussions are server-rendered. Remaining: explore + map, space details, availability. The "1 of 6" row above is kept as the earlier state |
| M2 | **favorites done** (`FavoritesPageServlet` + `favorites.jsp` at `/favorites.html`, CSRF remove form, PRG). Profile, login, register remain |
| M5 | admin locations and admin log are server-rendered (`/admin/locations`, `/admin/log`); `admin.html` remains |
| M3, M4, M6 | not started (R5 state, kept). Authoritative inventory: `REMEDIATION_R5.md` §8 |
| R6 (2026-12-03 night) | **M2:** profile server-rendered at `/profile.html`; sign-out is a CSRF form to `/logout`; the shared header is rendered server-side (no `js/auth.js` on JSP pages). **M3:** reservations (`/reservations.html`) server-rendered; hold/confirm/move/cancel post to `ReservationsPageServlet`, which shares `BookingServlet.act` with `/api/booking`. **M4:** my events (`/my-events.html`) server-rendered; event image upload/remove are multipart/CSRF forms. Remaining static: index, explore, availability, login, register, admin. Authoritative inventory: `REMEDIATION_R5.md` → superseded by `REMEDIATION_R6.md` §1 |

**Also done:**
* R-12, R-13 (+UJ-32), U-05 and U-06 removed.
* Show SQL removed, and `/api/fr` no longer returns statement text.
* One hold length (5 minutes).

**`/api/fr` retirement plan:**

* Pages move to JSP one at a time, and each loads its data in its servlet through the existing FR methods.
* Tests that read `/api/fr` today (20 references) are switched to assert on the rendered page, keeping the same assertions: same rows, no private data. They also compare against the old JSON while both exist.
* The route is deleted only when no page or test uses it. No verification SQL is added.

**`/api/health/db` retirement plan:** the harness's fail-closed identity check stays mandatory. Before the route goes, it moves to a non-public path that is enabled only by `EXPOSE_DB_IDENTITY=1`, and the harness is updated in the same change. The check is never dropped.

**Still not compliant:** 6 static pages still use `fetch` (R6; 9 at R5), and their JSON routes remain in use. No compliance is claimed.
