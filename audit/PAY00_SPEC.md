# PAY-00: physical specification for paid access (D-18, revised)

Date: 2026-12-03 (evening revision). Status: **revised to the owner's D-18 wording of 2026-12-03 evening**. Supersedes the earlier draft of the same day (git history, commit `5c8d22a`), which used a three-value `booking_mode` (NONE/OPTIONAL/REQUIRED) and ten combinations.

This file holds no DDL, DML or migration SQL. PAY-01 and PAY-02 (§7) are written by team members from it.

## 0. The approved model (D-18, owner's wording)

Three independent properties of a space:

| # | Property | Question it answers |
|---|---|---|
| P-A | **access fee** | Does physical access to the space require payment? (handled on site or externally; never by this app) |
| P-R | **reservable** | Does the space support reservations at all? |
| P-F | **reservation fee** | Does reserving require payment? Only meaningful when reservable |

Derived classifications (Java, not stored):

* **pay-to-play** (umbrella): access fee > 0 **or** reservation fee > 0.
* **pay-to-reserve**: reservable **and** reservation fee > 0.
* **walk-in**: not reservable.

The six supported cases (and only these):

| Case | Access | Reservable | Reservation | pay-to-play | pay-to-reserve |
|---|---|---|---|---|---|
| W1 | free | no | — | no | no |
| W2 | paid | no | — | yes | no |
| R1 | free | yes | free | no | no |
| R2 | paid | yes | free | yes | no |
| R3 | free | yes | paid | yes | yes |
| R4 | paid | yes | paid | yes | yes |

Rules that follow directly from the owner's wording (not open):

* **K-4:** a non-reservable space cannot have a reservation fee (fee = 0 when not reservable).
* **Billing gate:** confirming a reservation on a **paid-reservation** space (R3, R4) requires the existing simulated billing information (billing address and payment-method stub on USER). Nothing is charged; no card data is collected.
* **Access fee never gates booking:** a paid-access space with free reservations (R2) books exactly like R1; the access fee alone never makes the reservation workflow ask for billing.
* **Fee amounts are kept:** both amounts are stored and shown (FR-02 "prices when available", FR-05 labels with prices, FR-22 confirmation shows the reservation fee).
* The earlier OPTIONAL/REQUIRED distinction is **dropped**: the owner's wording has one yes/no property for "supports reservations". A space that is reservable can always also be used however its operator allows on site; the app does not model that.

## 1. Attributes (on SPACE)

| # | Attribute (proposed name) | MySQL type | Null | Default | Meaning |
|---|---|---|---|---|---|
| 1 | `access_fee` | DECIMAL(10,2) | NOT NULL | 0.00 | P-A: cost of physical access; 0 = free |
| 2 | `is_reservable` | BOOLEAN | NOT NULL | see D-P2 | P-R |
| 3 | `reservation_fee` | DECIMAL(10,2) | NOT NULL | 0.00 | P-F: mock cost per reserved slot (per slot, not per hour) |
| 4 | `payment_notes` | VARCHAR(255) | NULL | NULL | plain text, e.g. "Day pass at the front desk" |
| 5 | `info_url` | VARCHAR(500) | NULL | NULL | informational link to the operator; never a payment path |

* DECIMAL(10,2) is the type of today's `price`, so amounts move over without rounding.
* BOOLEAN follows the existing `is_active` columns.

## 2. Constraints

| ID | Rule | Where |
|---|---|---|
| K-1 | `access_fee` ≥ 0 | CHECK |
| K-2 | `reservation_fee` ≥ 0 | CHECK |
| K-4 | `is_reservable` = FALSE implies `reservation_fee` = 0 | CHECK (single row) |
| K-5 | `info_url`, when present, starts with `http://` or `https://` | Java validation; CHECK optional (D-P3) |
| K-6 | notes and link are shown HTML-escaped | JSP `c:out` / `esc()` |
| K-7 | upper bound on fees (e.g. ≤ 10000.00) | Java form validation |

CV-01 demonstrations (each must fail): negative access fee, negative reservation fee, non-reservable with a reservation fee.

## 3. Replacement of `access_mode` and `price`

* **End state:** `access_mode`, its CHECK, and `price` are removed; nothing reads them.
* **Labels** are derived in Java from (access_fee, is_reservable, reservation_fee) — §6.
* **`TIME_SLOT.status = 'OPEN_PLAY'`** is unrelated (a scheduled drop-in period) and stays.

Migration (expand → switch → contract), unchanged in shape:

| Step | Who | What | App state |
|---|---|---|---|
| PAY-01a | human SQL | add the five columns with defaults and CHECKs; set values of the seed spaces (§5) | old columns still present; app unchanged |
| PAY-02 | human SQL + Java | dependent statements read/write the new columns; Java derives labels; booking gate uses `is_reservable`; billing gate uses `reservation_fee` | only the new set is read |
| PAY-01b | human SQL | drop `access_mode` (and its CHECK) and `price` | end state |
| seed | human SQL | `schema.sql` creates SPACE in the end state | fresh loads match |

## 4. Affected statements (re-authored by people in PAY-02)

Unchanged list from the earlier draft, with `booking_mode` read as `is_reservable`:

| Op | Location today | Change |
|---|---|---|
| FR-1..FR-6 (UJ-19..UJ-24) | `FunctionalRequirementServlet` | select the five attributes; FR-5 no longer computes a label in SQL; hide spaces of inactive facilities **and cities** (fixes B-27, B-NEW-1) |
| U-03, UJ-40 | `UserServlet` favorites, `JdbcGeneralUserService.getFavorites` | five attributes |
| B-04 | `BookingServlet.querySlots` | only reservable spaces; city active; outputs `reservation_fee` |
| R-03 | `ReservationServlet.requireBookableSlot` | adds `is_reservable`, `reservation_fee`, `city_active` to its output (the R-02 rev 2 billing columns are already read) |
| UJ-13, UJ-10 | admin insert/update space (`AdminServlet`, `AdminConsoleServlet`) | five attributes as parameters |
| UJ-04..08 | admin lists | five attributes |
| scripts | `schema.sql`, `workbench_setup.sql`, `functional_requirements.sql`, `general_user_functional_requirements.sql`, `constraint_tests.sql` | end-state DDL, seed and samples; K-demos |

Java (agent work after PAY-02, no SQL): `BookingServlet.requireReservableSpace` (`is_reservable`), `ReservationServlet.requireEligible` (billing only when `reservation_fee` > 0), `SpaceSearchServlet` filters, `MockGeneralUserService`, the explore/favorites/availability/reservations/admin pages.

## 5. Seed mapping

Default mapping of today's values (inferred, not a decision): OPEN_PLAY → W1; RESERVATION_ONLY p → R3 with reservation fee p; PAY_TO_PLAY p → W2 with access fee p. That alone yields W1, W2 and R3. R1, R2 and R4 need at least one seed space each to be testable and filterable; which spaces carry them is **D-P5**.

| Space | Today | Default | Suggested for full coverage (assumed values need the owner's yes) |
|---|---|---|---|
| 1 Indoor Court A | RES 15.00 | R3 0 / yes / 15.00 | R3 (unchanged; tests book here) |
| 2 Indoor Court B | RES 15.00 | R3 | **R4** access 5.00 / yes / 15.00 (access assumed) |
| 3 Field 1 | RES 25.00 | R3 | R3 |
| 4 Field 2 | OPEN | W1 | W1 |
| 5 Tennis Court 1 | RES 10.00 | R3 | R3 |
| 6 Multi-purpose Room | RES 20.00 | R3 | **R2** access 20.00 / yes / 0 (20.00 reread as access; assumed) |
| 7 Volleyball Sand 1 | OPEN | W1 | W1 |
| 8 Pickleball 1 | OPEN | W1 | **R1** 0 / yes / 0 (has a CONFIRMED seed reservation, so reservable fits the data) |
| 9 Baseball Diamond A | RES 30.00 | R3 | R3 |
| 10 Lap Pool Lane 1 | PAY 5.00 | W2 | W2 |
| 11 Fremont Court 1 | RES 12.00 | R3 | **R1** 0 / yes / 0 (fee dropped; assumed) |
| 12 Vasona Field 1 | OPEN | W1 | **R2** access 4.00 / yes / 0 (has AVAILABLE slots, so reservable fits; assumed) |

## 6. Acceptance cases

Setup: a space of the given case, active facility and city, one future AVAILABLE slot, and two reservation users — U-bill (has billing) and U-nobill (verified, 2FA, no billing).

| Case | Label (Java) | Availability page | Hold | Confirm by U-bill | Confirm by U-nobill | Confirm screen |
|---|---|---|---|---|---|---|
| W1 | Free · walk-in | "walk-in only", no times | 409 | — | — | — |
| W2 | $x access · walk-in | as W1, plus notes/link | 409 | — | — | — |
| R1 | Free · reservable (free) | times | allowed | 201 | **201** | $0.00 |
| R2 | $x access · free reservation | times | allowed | 201 | **201** (access fee never gates) | $0.00 reservation; access paid on site |
| R3 | $y to reserve | times + fee | allowed | 201 | **403 "billing required"** | $y, card stub shown, nothing charged |
| R4 | $x access · $y to reserve | times + fee | allowed | 201 | **403** | $y |

Negative cases: GENERAL_USER, unverified or no-2FA users refused as today; non-reservable with a fee cannot be stored (K-4); admin form refuses negative fees with 400.

Filters (search and map): access = any / free / paid; reservation = any / not reservable / free / paid. Each pair returns exactly the matching seed spaces.

Subfeatures (PENDING until PAY-02): FR01-f/g, FR02-b, FR03-c, FR05-d/e/f, FR06-e, FR18-c (new: billing only for paid reservations), FR22-c, FR28-d.

## 7. Open decisions (cannot be inferred from the owner's wording)

| ID | Question | Recommendation |
|---|---|---|
| D-P1 | Column names (`access_fee`, `is_reservable`, `reservation_fee`, `payment_notes`, `info_url`) | as proposed |
| D-P2 | Default `is_reservable` for a newly created space | FALSE (a space is never bookable by accident); today's admin form default is RESERVATION_ONLY, so the form should preselect "reservable" explicitly |
| D-P3 | `info_url` CHECK in the schema, or Java only | Java only |
| D-P4 | Three-step migration (§3) | approve |
| D-P5 | Which seed spaces carry R1, R2, R4 (§5) and the assumed amounts | §5 "suggested" column |
| D-P9 | **FR-18 wording vs D-18**: FR-18 lists billing as a general eligibility condition; D-18 requires billing only for paid reservations. Is billing still required to confirm a *free* reservation? | Not required (follows D-18 literally); FR18-b is retargeted to a paid-reservation space and the historical expectation is kept in the catalog note |
| D-P10 | Is billing checked at **hold** time for R3/R4 (fail early), or only at confirmation as the owner wrote? | Confirmation only (as written); the hold page shows a notice |

D-P6..D-P8 of the earlier draft (Lap Pool C8, walk-in slot status, placeholder amounts) are folded into D-P5.

## 8. Homework contracts

### PAY-01a — add the attributes and set the seed spaces (DDL + DML; human)
* **Statement 1 (DDL):** add the five columns of §1 with types, nullability, defaults, and K-1, K-2, K-4 (and K-5 if D-P3 says CHECK).
* **Statements 2+ (DML):** per-space values of §5 (by `space_id`).
* **Must not:** drop or change `access_mode`/`price`; touch other tables.
* **Acceptance:** DESCRIBE shows the five columns; the three CV-01 demos fail; the read-only E2E suite passes unchanged.

### PAY-01b — remove the old attributes (DDL; human)
* **Precondition:** PAY-02 integrated and green; no read of `access_mode`/`price` remains.
* **Acceptance:** full regression; a fresh load of the rewritten `schema.sql` gives the same SPACE shape.

### PAY-02 — dependent statements (human)
One statement per row of §4, keeping inputs and output labels except that `access_mode`/`price` become the five attributes; catalog reads hide spaces of inactive facilities and cities; R-03 outputs `is_reservable` and `reservation_fee`; admin insert/update take the five attributes in a stated order.
**Acceptance:** §6 plus the existing FR-01..06, 13, 18..22, 28, 29 tests.
