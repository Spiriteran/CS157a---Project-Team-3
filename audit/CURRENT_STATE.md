# Current state (authoritative, 2026-12-08)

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
- The statements supplied on 12-08 are in `sql/team/received/SQL_R7_SUPPLIED_20261208.sql` and are used verbatim.
- `schema.sql` and `workbench_setup.sql` apply them as `ALTER`/`UPDATE` statements after the sample data. A database must be reloaded from `schema.sql` before running this build.
- **Not updated:** `functional_requirements.sql`, `general_user_functional_requirements.sql` and `constraint_tests.sql` still use `access_mode` and `price`, so they fail on the new schema.
- **Open:** `audit/sql_authorship.json` is filled in by the team; it has no entries.

## Tests run 2026-12-08
- Full browser suite on the final build (WAR `1794a60c`, fresh scratch database, :8084): **140 passed, 1 skipped, 0 failed**. The skip is the seed-data minimums check.
- An earlier full run of nearly the same build gave 117 passed, 17 failed, 5 errors. The cause was not found; the three files rerun first passed 15 of 15, and the next full run was clean.
- The reservation user and administrator SQL scripts each run without errors on a fresh load.
- Not covered by this run: anything on :8082, a manual walkthrough, and the other three standalone SQL scripts (five statements still fail, see `SQL_ASSIGNMENT_SCRIPTS.md`).
- R6's 131 passes are historical.

## Functional requirements (automated checks on that run)

| Requirement | Checks passed | Not passed |
|---|---|---|
| FR-1 | 7 of 7 | none |
| FR-2 | 2 of 2 | none |
| FR-3 | 3 of 3 | none |
| FR-4 | 1 of 1 | none |
| FR-5 | 6 of 6 | none |
| FR-6 | 5 of 5 | none |
| FR-7 | 6 of 6 | none |
| FR-8 | 2 of 2 | none |
| FR-9 | 6 of 6 | none |
| FR-10 | 3 of 3 | none |
| FR-11 | 2 of 2 | none |
| FR-12 | 2 of 2 | none |
| FR-13 | 3 of 3 | none |
| FR-14 | 3 of 3 | none |
| FR-15 | 3 of 3 | none |
| FR-16 | 2 of 2 | none |
| FR-17 | 3 of 3 | none |
| FR-18 | 3 of 3 | none |
| FR-19 | 2 of 2 | none |
| FR-20 | 2 of 2 | none |
| FR-21 | 2 of 2 | none |
| FR-22 | 4 of 4 | none |
| FR-23 | 1 of 1 | none |
| FR-24 | 3 of 3 | none |
| FR-25 | 4 of 4 | none |
| FR-26 | 6 of 6 | none |
| FR-27 | 4 of 4 | none |
| FR-28 | 6 of 6 | none |
| FR-29 | 4 of 4 | none |
| FR-30 | 2 of 2 | none |
| FR-31 | 9 of 9 | none |
| FR-32 | 5 of 5 | none |
