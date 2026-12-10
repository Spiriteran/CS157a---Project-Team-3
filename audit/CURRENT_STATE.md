# Current state (authoritative, 2026-12-09)

Replaces the status sections of the R5/R6 reports and the December 3 handoff.

## Builds and deployments

| Where | What | Database | Use |
|---|---|---|---|
| :8080 | `origin/Bradley` build of 12-03 (WAR `cd99b65c`), tag `demo-checkpoint-deployed-20261203` | `city_recreation` | known deployed version, **not** comprehensively verified today |
| :8081 | same WAR | `city_recreation_cand` | untouched |
| :8082 | `bradley-dev` `6d7112f` (WAR `2d35037f`), `~/cs157a-tomcat-demo` | `city_recreation_demo` | demo recording candidate |
| :8084 | integration branch build (scratch Tomcat) | `city_recreation_closeout` | testing only |

Branch `integration/final-closeout` = `bradley-dev` + `origin/main` + the commits of 2026-12-08. Nothing pushed.

## Reported problems

| Report | Reproduced? | Cause | State on the integration branch |
|---|---|---|---|
| Images do not work | yes, by code: the 8080 build answers 501 | stale deployment | implemented since `1943579` |
| Fee filtering does not work | yes: no fee control existed on any branch | missing feature | **done**: search and map filter access fee and reservation fee separately |
| Pay-to-play edge case | yes: billing and payment were required for every booking | `ReservationServlet.requireEligible` | **done**: only a reservation fee needs them, checked at confirmation and when moving |
| Admin cannot edit others' reservations | yes | missing feature | **done** |
| Deactivate and restore accounts | yes: absent | missing schema and SQL | **done**: sign-in and open sessions are refused; role and data are kept |

## Teammate work

| Source | Disposition |
|---|---|
| Rishil `d5d7408`, `1491436` | merged: directions link, marker color, modal above map |
| Andrew `CommunityServlet` (favorite, join, comment) | superseded by `UserServlet` and `EventServlet`; commits remain on `origin/Andrew` |
| Andrew `bin/` uploads | build output; not needed |
| Andrew other unmerged files | pages and servlets exist today, partly through his squashed `000e250` |

## Pages (all served by a Servlet and rendered by a JSP)

| Address | Servlet | Rendered on the server | Still through fetch |
|---|---|---|---|
| `index.html`, `login.html`, `register.html` | `LandingPagesServlet` | header, signed-in state | sign-in, verification, 2FA |
| `explore.html` | `ExplorePageServlet` | header, city and type filters | search, map, details, favorites |
| `availability.html` | `AvailabilityPageServlet` | header, space list | slots, hold, confirm |
| `admin.html` | `AdminPageServlet` | header, role gate | lists and changes |
| `home`, `events`, `discussions`, `favorites.html`, `my-events.html`, `reservations.html`, `profile.html`, `admin/locations`, `admin/log` | (existing) | content and forms | none |

`home.html`, `events.html` and `discussions.html` are redirects.

## Admin capability matrix

| Area | View | Create | Edit | Deactivate / remove | Limit |
|---|---|---|---|---|---|
| Accounts | yes | self-registration | email, phone | deactivate, reactivate | no password access; no permanent deletion (D-20) |
| Roles | yes | | yes | revoke | |
| Cities | yes | yes | yes | yes | |
| Facilities | yes | yes | yes | yes | |
| Spaces, access and fees | yes | yes | all columns | deactivate, reactivate | |
| Availability and slots | yes | yes | status | CLOSED | slots are not retimed or deleted (D-9) |
| Reservations | yes | own bookings | move any | cancel | no booking on another user's behalf (D-8) |
| Events | yes | own | yes | delete | |
| Comments | yes | own | yes | delete | |
| Images | on event pages | | | remove | |
| System log | yes, filtered | automatic | never | never | |

## SQL and schema
- Supplied batches are in `sql/team/received/` (12-03, 12-08) and used verbatim; the 12-09 seed and constraint revisions are recorded in `SQL_ASSIGNMENT_FINAL.md`. No SQL contract is outstanding.
- `schema.sql` applies the paid-access changes as `ALTER`/`UPDATE` statements after the sample data. A database must be reloaded from it before running this build.
- All five standalone scripts run on a fresh load.
- **Open:** `audit/sql_authorship.json` is filled in by the team; it has no entries.

## Tests, 2026-12-09
- Full browser suite at `228c299` (WAR `815779bb`, fresh scratch database, :8084): **140 passed, 1 skipped, 0 failed**; 32 of 32 requirements pass (`TEST_MANIFEST.md`).
- The skip is `test_fresh_seed_meets_course_minimums`, a placeholder from before the seed was revised. The team checked row counts by hand.
- Not covered: :8082, MySQL Workbench, and a manual walkthrough.

## Submission materials
`submission/` (see its README). The pull request text is in `PR_DRAFT.md`; nothing is pushed.
