# Current state (authoritative, 2026-12-08)

Replaces the status sections of the R5/R6 reports and the December 3 handoff.

## Builds and deployments

| Where | What | Database | Use |
|---|---|---|---|
| :8080 | `origin/Bradley` build of 12-03 (WAR `cd99b65c`), tag `demo-checkpoint-deployed-20261203` | `city_recreation` | known deployed version, **not** comprehensively verified today |
| :8081 | same WAR | `city_recreation_cand` | untouched |
| :8082 | `bradley-dev` `6d7112f` (WAR `2d35037f`), `~/cs157a-tomcat-demo` | `city_recreation_demo` | demo recording candidate |
| :8084 | integration branch build (scratch Tomcat) | `city_recreation_closeout` | testing only |

Branch `integration/final-closeout` = `bradley-dev` + `origin/main` + today's commits. Nothing pushed.

## Reported problems

| Report | Reproduced? | Cause | State |
|---|---|---|---|
| Images do not work | yes, by code: the 8080 build answers 501 | stale deployment | implemented since `1943579`; verify on 8082 |
| Fee filtering does not work | yes: no fee control exists on any branch | missing feature and SQL | waits on Package D |
| Pay-to-play edge case | yes, by code: billing and payment are required for every booking | `ReservationServlet.requireEligible` | waits on PAY-02f |
| Admin cannot edit others' reservations | yes | missing feature | **done** (integration branch), 2 browser tests pass |
| Admin logging unverified | n/a | | covered by the browser run; check once by hand |
| Deactivate and restore accounts | yes: absent | missing schema and SQL | waits on Package A |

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

| Area | View | Create | Edit | Deactivate / remove | Gap |
|---|---|---|---|---|---|
| Accounts | yes | self-registration | phone: no UI; email: decision D-7 | **no** | ACC-01..06 |
| Roles | yes | | yes | yes (revoke) | |
| Cities | yes | yes | yes | yes | |
| Facilities | yes | yes | yes | yes | |
| Spaces | yes | yes | route only, **no UI** | yes, and reactivate | UI comes with PAY |
| Access and fees | partly | old mode and price | old mode and price | | Package D |
| Availability and slots | yes | yes | status | CLOSED | decision D-9 |
| Reservations | yes | own bookings | **move (new)** | cancel | decision D-8 |
| Events | yes | own | yes | delete | |
| Comments | yes | own | **no** | delete | ADM-01 |
| Images | on event pages | | | remove | verify in browser |
| System log | yes, filtered | automatic | never | never | |

## Tests run today
- Admin reservation move: 2 passed (scratch database).
- Full suites on :8082 and :8084: running; results to be recorded here. R6's 131 passes are historical.
