# Design decisions for approval: demotion and paid access (no DDL)

Status (2026-12-03): **D-17a–g approved** (recommended options) and **P1 approved** for paid access. The physical schema is still a human assignment (PAY-00/PAY-01). Not implemented yet. It contains no schema change, SQL or migration; those are assigned as human tasks after approval (`HUMAN_SQL_ASSIGNMENT.md`, batch 6).

## 1. Approved rules restated (baseline for every FR check)

| ID | Rule | Source |
|---|---|---|
| D-A1 | Every registration starts as GENERAL_USER. Upgrading to RESERVATION_USER needs a verified e-mail and a phone 2FA code (simulated). | approved |
| D-A2 | Billing is a placeholder (address and non-sensitive card stub, e.g. `VISA-4242`). No real payment, no external sign-in, no external payment service. | approved |
| D-A3 | Hosts cannot turn comments off; comments are always on. | D-13 |
| D-A4 | Invitations and images are required features. | approved |
| D-A5 | Images: JPEG and PNG only, at most 5 MB, fully decoded, pixel cap (40 MP). | D-14 |
| D-A6 | Cancelling keeps the reservation as CANCELLED history. It removes the event and its comments, images and RSVPs, and frees the slot, in one transaction; files are deleted after commit. | approved |
| D-A7 | **Demotion**: cancel outstanding bookings, release holds, remove their events, and change the role in one transaction. Keep CANCELLED history. Do not touch unrelated or completed bookings. | approved 2026-12-03 |

## 2. Demotion: details still needing a yes

The rule (D-A7) is approved. These points decide the exact behavior; the recommended answer is listed first.

| ID | Question | Recommended | Alternative |
|---|---|---|---|
| D-17a | Which role changes trigger the cleanup? | Only a change **to GENERAL_USER**, which loses the right to book. ADMIN → RESERVATION_USER keeps bookings | any downgrade |
| D-17b | Which reservations are "outstanding"? | CONFIRMED and the slot **has not ended**: future and in-progress ones are cancelled. Completed past ones stay CONFIRMED as history | only not-yet-started ones (in-progress kept) |
| D-17c | What happens to a cancelled in-progress slot? | Freed. Nobody can book it again anyway, because booking refuses started slots | left as is |
| D-17d | Events the demoted user only *attends* | Unchanged (their RSVP stays) | remove their RSVPs |
| D-17e | Self-demotion and last admin | Self-demotion stays refused (409). Because an admin cannot demote themself, the last admin cannot be removed; no extra check needed | add a count check |
| D-17f | Existing session | Role is re-read on each request, so the next request sees the new role (J09 shows this for promotion) | force sign-out |
| D-17g | Hard delete instead of CANCELLED | No | only if the team explicitly supersedes D-A6 |

**Order inside one transaction:**

1. DEM-01: lock the outstanding reservations.
2. For each reservation: event cleanup (comment images, comments, RSVPs, event images N-01, event), then set the reservation CANCELLED, then R-10.
3. DEM-02: release all of the user's holds.
4. A-06: change the role.
5. A-07: one log row.
6. Commit, then delete the image files.

Any failure rolls back all of it, and the role stays unchanged.

**Effect on existing tests.** J10 (`test_j10_demotion_blocks_booking`) checks only that the next booking is refused; it stays valid. No current test asserts that bookings are *kept* after demotion; the old Q-7 default ("kept") is superseded. New subcases FR31-d..g are added as PENDING (`e2e/subfeatures.py`).

## 3. Paid access: proposed minimal model

### Problem

`SPACE.access_mode` (OPEN_PLAY / PAY_TO_PLAY / RESERVATION_ONLY) plus one `price` mixes two independent questions:

* Does it cost money to **enter or play**?
* Can, or must, you **book a time**, and does booking cost money?

A paid badminton club with optional paid court booking, or a free court that must be booked, cannot be stated. Today PAY_TO_PLAY is bookable like RESERVATION_ONLY (Q-2), which implies "paid entry = bookable".

### Proposed logical attributes (one per space; all depend only on `space_id`, so the table stays in BCNF)

| Attribute | Meaning | Values |
|---|---|---|
| admission fee | cost to enter or play without a booking | 0 = free; > 0 = paid (DECIMAL, ≥ 0) |
| booking mode | whether time slots can be booked | NONE (walk-in only) / OPTIONAL (walk-in or book) / REQUIRED (book only) |
| booking fee | cost per booked slot | 0 = free; > 0 = paid; must be 0 when booking mode is NONE |
| payment notes | short free text, e.g. "membership or day pass at the desk" | optional, plain text, length-limited |
| external info link | informational link to the operator's own page | optional; shown as a plain link; **never** used for booking or payment |

`TIME_SLOT.status = OPEN_PLAY` stays what it is: a scheduled drop-in period. It is independent of the fee and of whether the space is bookable.

**Placement options** (team picks one):

* **P1 (recommended):** the five attributes on SPACE, replacing `access_mode` and `price`. The labels "Open play", "Pay to play" and "Reservation only" are derived in Java for display.
* **P2:** keep `access_mode`/`price` and add the new attributes. Fewer edits, but two sources of truth (a consistency risk in the report).
* **P3:** a separate 1:1 SPACE_ACCESS table. Cleaner ERD story, more joins in every catalog query.

### Mapping current data (to be done by a person, per seed space)

| Current | Proposed default | Check with team |
|---|---|---|
| OPEN_PLAY, price p | admission p, booking NONE, booking fee 0 | — |
| RESERVATION_ONLY, price p | admission 0, booking REQUIRED, booking fee p | is p a booking fee or an entry fee? |
| PAY_TO_PLAY, price p | admission p, booking **NONE** | Q-2: which seed PAY_TO_PLAY spaces (e.g. the Lap Pool) should be OPTIONAL with a booking fee? |

### Scenario matrix (acceptance cases)

| Scenario | Admission | Booking mode / fee | Search filters it matches | Shows | Booking allowed? | Mock checkout |
|---|---|---|---|---|---|---|
| S1 free walk-in | 0 | NONE / 0 | free entry; not bookable | "Free · walk-in" | no (409, no booking UI) | — |
| S2 paid walk-in | > 0 | NONE / 0 | paid entry; not bookable | "$x entry · walk-in", notes, info link | no | — |
| S3 free bookable | 0 | REQUIRED or OPTIONAL / 0 | free entry; free booking | "Free · booking required/optional" | yes, eligible users | confirm shows $0 |
| S4 paid bookable | 0 | REQUIRED / > 0 | free entry; paid booking | "$y per slot" | yes | confirm shows $y and the saved card stub; nothing is charged |
| S5 mixed | > 0 | OPTIONAL / > 0 | paid entry; paid booking | both prices | yes, optional | as S4 |

Rules for all scenarios:

* Eligibility (D-A1, D-A2) is unchanged in every bookable case.
* Bookability depends on the booking mode plus a valid slot. It **never** depends on the admission fee.

### Filters (FR-01, FR-06)

* **Entry:** any / free / paid.
* **Booking:** any / not bookable / free booking / paid booking.

The two filters combine with AND. Both are applied server-side (in the Servlet/JSP form, see `ROUTE_MIGRATION_PLAN.md`).

### FR impact

| FR | Change |
|---|---|
| FR-01 | two new filters; results and no-results |
| FR-02 | details show entry fee, booking mode and fee, notes, info link |
| FR-03 | availability shown only for bookable spaces; walk-in spaces say so |
| FR-05 | labels derived from the two dimensions; booking refused for NONE; PAY_TO_PLAY no longer implies bookable |
| FR-06 | map popups and filters as FR-01 |
| FR-18..FR-22 | booking gate uses the booking mode; the confirm step shows the booking fee (mock) |
| FR-28 | admin create/edit space sets the five attributes, with validation |
| FR-29 | slots only for spaces with booking mode ≠ NONE (or OPEN_PLAY status slots for walk-in schedules) |
| seed, ERD, report | seed rows per scenario S1–S5; ERD attribute change; report section on the fee model |

### Questions to settle before any DDL is assigned

1. Placement P1, P2 or P3?
2. Is the booking fee per slot (recommended) or per hour?
3. Membership-only access: notes text only (recommended), or a separate value?
4. External link: informational only (recommended), never an external-only booking path?
5. Per space or per facility? Recommended: per space, because a facility can mix free courts and a paid pool.

**Human tasks after approval:**

* PAY-01: DDL and seed migration.
* PAY-02: the catalog and search statements (UJ-19..UJ-24, UJ-13, UJ-10, B-04, U-03) re-authored for the new attributes, and the booking gate inputs.

Each gets a contract in `HUMAN_SQL_ASSIGNMENT.md` once the shape is approved.

## 4. FR alignment after these decisions

The status shown is from the immutable full run `runs/20261202_234455_b6f18f4_473da7ea11cc.json` (98 PASS, 6 BLOCKED_SQL, 1 BLOCKED_DECISION, 1 BLOCKED_ENVIRONMENT). **Stale** means a pass recorded there no longer proves the FR under the current written design.

| FR | Recorded | After D-A7 / paid model | New PENDING subcases |
|---|---|---|---|
| FR-01 | PASS | **stale** (filters) | FR01-f entry-fee filter, FR01-g booking filter |
| FR-02 | PASS | **stale** (details) | FR02-b fee details, notes, info link |
| FR-03 | PASS | **stale** (bookable-only availability) | FR03-c walk-in spaces show no booking times |
| FR-04 | PASS | unchanged | — |
| FR-05 | PASS | **stale** (labels; PAY_TO_PLAY) | FR05-d paid walk-in refuses booking, FR05-e free bookable allowed, FR05-f mixed |
| FR-06 | PASS | **stale** (filters on map; also `c1f4a17` not merged) | FR06-e map fee filters |
| FR-07 | PASS | unchanged | FR07-f private-event images hidden (with H-14) |
| FR-08..FR-10 | PASS | unchanged | — |
| FR-11 | PARTIAL (phone, H-4) | unchanged | — |
| FR-12..FR-17 | PASS | unchanged | — |
| FR-18..FR-22 | PASS | **stale** (booking gate and mock fee) | FR22-c confirm shows the booking fee and charges nothing |
| FR-23 | PASS | unchanged | — |
| FR-24 | PARTIAL (24c fixture) | unchanged | — |
| FR-25 | PARTIAL (25c, H-1) | demotion reuses it | — |
| FR-26 | PASS | unchanged | — |
| FR-27 | PARTIAL (H-14) | unchanged | — |
| FR-28 | PARTIAL (cities) | **stale** (space fee attributes) | FR28-d edit fee attributes, FR28-e facility edit/deactivate/reactivate, FR28-f space reactivate |
| FR-29 | PASS | **stale** (bookable spaces only) | — |
| FR-30 | PASS | unchanged | — |
| FR-31 | PASS | **stale** (demotion now cancels) | FR31-d demotion cancels outstanding bookings, FR31-e releases holds, FR31-f keeps completed history, FR31-g rollback on failure |
| FR-32 | PARTIAL (log viewer) | unchanged | FR32-e admin deletes an event, the reservation survives |

**Not re-verified here** (needs a person against the written design):

* FR-02 description, hours and rules: the schema has no such columns (D-10, T-9).
* The design document's CASCADE claims vs. the RESTRICT DDL: fix the document or the DDL.
* The ERD fixes listed in the migration handoff §ERD.

## 5. Approved 2026-12-03

**Demotion: D-17a–g approved as recommended.**

* Cleanup runs on demotion to GENERAL_USER.
* Outstanding means CONFIRMED and the slot has not ended (in-progress included).
* Only RESERVED slots are released; CLOSED and OPEN_PLAY are kept.
* RSVPs of attended events are kept.
* Self-demotion is refused.
* The new role applies on the next request.
* CANCELLED history is kept.

**Concurrency.** Booking, confirm, move, cancel and demotion take locks in one order: user, reservation(s), slot(s) by ascending id, hold (`HUMAN_SQL_ASSIGNMENT.md` §0.1). Booking and demotion therefore serialize on the user row. Pending acceptance test: FR31-h.

**Paid access: P1 approved.**

* `access_mode` and `price` on SPACE are replaced by per-space attributes: entry fee, booking mode (none / optional / required), booking fee per slot, notes, informational link.
* Membership is described in notes only.
* No real payment, membership management or external booking. Mock billing, 2FA and eligibility rules stay.
* The interface shows entry and booking independently; the three old labels are no longer exclusive categories.

### All valid combinations (acceptance)

| # | Entry | Booking mode | Booking fee | Bookable | Example label |
|---|---|---|---|---|---|
| C1 | free | none | — | no | Free · walk-in |
| C2 | paid | none | — | no | $x entry · walk-in |
| C3 | free | optional | free | yes | Free · booking optional |
| C4 | free | optional | paid | yes | Free entry · $y to book |
| C5 | free | required | free | yes | Free · booking required |
| C6 | free | required | paid | yes | $y per slot |
| C7 | paid | optional | free | yes | $x entry · free booking optional |
| C8 | paid | optional | paid | yes | $x entry · $y to book (mixed) |
| C9 | paid | required | free | yes | $x entry · booking required (free) |
| C10 | paid | required | paid | yes | $x entry · $y per slot |

"none" with a booking fee above 0 is invalid and must be rejected by a constraint (PAY-00).
