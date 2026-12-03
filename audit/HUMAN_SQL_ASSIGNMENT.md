# Human SQL assignment (homework packet)

**Checkpoint:** `bradley-dev` at `74c71ab`, deployed WAR `473da7ea…`, database `city_recreation` (clean rehearsal baseline). Inventory taken 2026-12-03 from the live tree.

This packet holds no SQL. There are no answer templates, no pseudo-SQL and no fragments of the generated statements. Every task states the behavior, data in and data out; a team member writes the statement in MySQL Workbench using the course slides. Write the answers in `HUMAN_SQL_ANSWERS_TEMPLATE.md` (copy it, keep it local until reviewed).

**Rules for this assignment**

1. **Write each statement yourself** in Workbench against a backup-protected copy of the data. Do not open the old generated text (git history, `audit/evidence/`) while solving. The old statements are undone, not reviewed.
2. **Answer by operation ID**, one statement per answer slot, in parameter order. Use `?` placeholders for every JDBC input; never paste user values into the text.
3. **Integration.** The agent copies your text verbatim into a named constant next to the Java that calls it, then fixes the Java (bindings, labels, transaction) and runs the tests listed under *Acceptance*.
   * If the statement needs any change, the agent returns it to you as a new task; it does not edit it.
   * If your parameter order differs from the one listed, say so in the answer: the Java binding order changes, not your SQL.
4. **Ledger.** After integration, `audit/sql_authorship.json` records the author, date and replacement commit; `audit/tools/sql_provenance.py --strict` must then show the generated hash gone. A replacement whose text is identical to the generated text is reported, not accepted.
5. **Data safety.** Do not run delete or update statements against the clean rehearsal DB without a fresh backup (`audit/handoff/RESTORE_PROCEDURE.md`).


---

## 0. Revision 2 (2026-12-03): approved decisions and contract amendments

Approved today: **D-17a–g** (demotion) and **P1** (paid access; `PAYMENT_DEMOTION_PROPOSAL.md`). Operation IDs are unchanged.

* A contract below marked **"Amended (rev 2)"** is replaced field by field by its entry in this section. Fields not mentioned stay as written.
* Contracts not marked are unchanged. An answer already written for them stays valid.

### 0.1 One lock order for every booking, move, cancel and demotion transaction

Every transaction that changes bookings takes its row locks in this order, and never in the reverse:

1. **The user's row** (USER), using R-02;
2. **the reservation row(s)** (RESERVATION), using B-02, R-11 or DEM-01;
3. **the slot row(s)** (TIME_SLOT), using R-03. When two slots are involved, lock the lower slot_id first;
4. **the hold row** (SLOT_LOCK), using R-06..R-09.

Consequences:

* **Booking and demotion serialize on the same user row.** A confirm that started first finishes, and its reservation is then found by DEM-01 and cancelled. A confirm that starts second waits, then reads GENERAL_USER in R-02 and is refused (403). A booking can never survive a demotion that committed before it.
* **Admin cancel** does not know the owner before reading the reservation. It reads the owner without a lock, then locks that user (R-02), then locks the reservation (R-11), and re-checks that the owner is unchanged. If the owner changed, it refuses with 409.
* **Integration (Java, agent):** each transaction calls the statements in this order and keeps auto-commit off until the final commit.

### 0.2 Batch order and parallel authoring

* Statements can be **written in parallel** by different people. Only *integration* follows the order below, and no author waits for another batch's E2E run before writing.
* **New batch 0 (PAY-00)** comes first because catalog and booking queries depend on the new attribute names.

| Batch | Can be written now | Waits for |
|---|---|---|
| 0 | **PAY-00** physical design for P1 (names, types, constraints, seed mapping): a design write-up, then PAY-01 (DDL and seed migration) | nothing |
| 1 | R-01, **R-02**, R-04, R-05, R-06, R-07, R-08, R-09, R-10, R-11, B-01, B-02, B-03, A-07 | nothing (independent of P1) |
| 1-P | **R-03, B-04** | PAY-00 attribute names (booking mode) |
| 2 | E-01..E-06, N-04a/b, N-01, A-06, DEM-01, DEM-02, N-10 | nothing |
| 3 | N-03, N-05a/b, N-06, N-13 | nothing |
| 4 | U-01, N-02, A-01, A-02, A-04, A-05, **A-08**, N-07a..d, N-08a/b, N-09, N-11 | nothing |
| 4-P | **U-03**, PAY-02 (catalog/search reads UJ-19..UJ-24, admin space create/update UJ-13/UJ-10, admin lists UJ-04..UJ-08) | PAY-00 |
| 5 | S-01..S-06, C-01, C-02, F-01, SD-07..SD-10, FX-01 | S-03/S-06 wait for PAY-01 (space rows carry the new attributes) |

### 0.3 Removed today (no SQL to write)

The callers were checked (pages, e2e, other servlets) and the functionality survives elsewhere:

* **U-05, U-06:** handlers deleted. `/api/user/register` and `/api/user/login` still answer 410.
* **R-12:** GET `/api/reservations` deleted; it now answers 405. The booking page uses `/api/booking`.
* **R-13 + UJ-32:** `/api/reservations/event` deleted; it now answers 404. Event creation is in My Events (UJ-27).

### 0.4 Amended contracts

**R-02 (rev 2): read *and lock* booking eligibility.**
* **Transaction:** the **first** statement of every booking, move, confirm, owner-cancel and demotion transaction. **Locks the user's row until commit** (lock order 0.1).
* **Demotion:** calls it for the *target* user before DEM-01.
* Inputs and outputs are unchanged.
* **Acceptance adds:** FR31-h (pending), where a confirm racing with a demotion either is cancelled by the demotion or is refused afterwards, never left CONFIRMED.

**DEM-01 (rev 2):**
* **Transaction:** starts with R-02 on the target user, then DEM-01 locks that user's outstanding reservations, then their slots in ascending slot_id. Outstanding means CONFIRMED and the slot **has not ended** (D-17b approved).
* **R-10 releases only RESERVED slots.** CLOSED and OPEN_PLAY states are preserved (D-17c approved).
* RSVPs of events the user only attends are untouched (D-17d).
* Self-demotion stays refused (D-17e). The new role applies on the next request (D-17f). CANCELLED history is kept (D-17g).

**R-03 (rev 2):**
* **Outputs:** `status`, `is_future`, `space_active`, `facility_active`, **`city_active`** (BOOLEAN), and **the space's booking mode** (label per PAY-00).
* **Refusals:**
  * city inactive → 409;
  * booking mode "none" (walk-in only) → 409;
  * the admission fee never decides bookability.
* **Transaction:** runs after R-02 (and after B-02 when moving). Locks the slot row.
* **Depends on** PAY-00.

**B-04 (rev 2):**
* Lists a slot only if its space, facility **and city** are active **and** the space's booking mode is not "none". The other rules are unchanged.
* **Outputs add** the booking fee (label per PAY-00), so the picker can show it.
* **Depends on** PAY-00.

**B-01 (rev 2):**
* A **lookup only**: it finds the slot of the given hold. It may run before the locks.
* It is no longer the authority on whether the hold is valid; R-08 is, after the locks.

**R-08 (rev 2):**
* Runs **after** R-02 and R-03 have locked the user and the slot, so it re-checks the caller's live hold on the locked slot.
* A hold that expired while the transaction waited for a lock → 409, and nothing is written.
* Used by both confirm routes (`/api/reservations` POST and `/api/booking` confirm).

**B-03 (rev 2):**
* **Transaction (move):**
  1. R-02 locks the user;
  2. B-02 locks the reservation and gives the **old slot id**;
  3. R-03, R-04, R-05 and R-08 run on the new slot (R-03 locks it);
  4. B-03 points the reservation at the new slot;
  5. R-10 runs on the **old slot** (a legacy RESERVED status goes back to AVAILABLE);
  6. R-09 removes the hold on the new slot;
  7. A-07 logs it, then commit.
* Any failure rolls back everything: the reservation stays on its old slot and the hold is kept.
* **Acceptance adds:** the old slot is bookable by someone else right after the move (`J:test_j07_move_then_old_slot_rebooked`).

**R-07 (rev 2):** one hold length. The two routes used 10 and 5 minutes; the Java now passes a single constant, `ReservationServlet.HOLD_MINUTES = 5`, matching the page text "held for five minutes". The contract (minutes as parameter 3) is unchanged.

**N-05a / N-05b (rev 2):**
* The cap must hold under concurrency **even when the parent has no images yet**. Locking only existing IMAGE rows cannot serialize the first two uploads, so the statement must serialize on something that always exists for that parent.
* Say in your answer what it locks.
* **Acceptance adds:** two simultaneous first uploads to an empty event or comment both succeed only if the cap allows two; at the cap, exactly one succeeds.

**A-04 / A-05 (rev 2), and new A-08:**
* **Problem:** two admins adding overlapping slots to the same space at the same time could both pass A-04.
* **A-08 (NEW):** read and lock one space row. Input space_id (`int`, INT). Output 0 or 1 row, label `space_id`; 0 rows → 404.
* **Transaction:** A-08, then A-04, then A-05, then A-07, in **one** transaction. Today the check and the insert run with auto-commit; the Java will change.
* **Acceptance adds:** two concurrent overlapping creates → exactly one succeeds, the other gets 409.

**A-07 (rev 2), acceptance split:**
* **Integration test:** the action that writes the log succeeds and a rollback writes nothing. The author checks the rows in Workbench and records the result in the answer file; the agent writes no verification query.
* **Final verification:** in the log viewer, after **N-11** is integrated (FR32-c/d).

**U-03 (rev 2) and the other catalog reads (UJ-19..UJ-24, UJ-13, UJ-10, UJ-04..UJ-08):**
* The labels `access_mode` and `price` are replaced by the P1 attributes (names from PAY-00): entry fee, booking mode, booking fee, notes, info link.
* They are written after PAY-00. The other U-03 rules are unchanged.

### 0.5 New: PAY-00 / PAY-01 (batch 0, approved P1)

**PAY-00: design write-up (no statement yet).**

* **Physical design:**
  * attribute names and MySQL types for the five P1 attributes on SPACE;
  * nullability and defaults;
  * CHECK rules: fees ≥ 0; booking fee 0 when the mode is "none"; mode ∈ {none, optional, required};
  * whether `access_mode` and `price` are dropped in the same change.
* **Seed mapping:**
  * one row per existing space (ids 1–12) with its new values. The Lap Pool and other PAY_TO_PLAY spaces need an explicit choice;
  * coverage of all ten valid combinations in `PAYMENT_DEMOTION_PROPOSAL.md` §3.
* **ERD update.**
* **Output:** a short table in the answer file. Integration starts after review.

**PAY-01 (statements):** the DDL change and the seed migration for the 12 spaces, written by a person from PAY-00.

**Acceptance:**
* a fresh load and the CV-01 constraint checks;
* every combination is visible and filterable;
* booking is refused for "none" and allowed for "optional" and "required".

---

## 1. Inventory and count reconciliation

Source: `audit/tools/sql_provenance.py` run on `74c71ab` (output unchanged from `b6f18f4`; `audit/sql_provenance.json`).

| Inventory | What it counts | Value |
|---|---|---|
| Checker GENERATED | statement **occurrences** introduced by `a9c5cdc`, `b9a5ae1`, `2edff67`, `d87a824` | **56** = 35 Java + 21 script |
| Checker UNESTABLISHED | occurrences present before `2392e99` or merged from `main@000e250`; no authorship record | **175** = 56 Java + 119 script |
| H-21 checklist "36 Java statements" | checklist **IDs**: R-01..R-13, B-01..B-04, E-01..E-06, U-01..U-06, A-01..A-07 | 36 |
| Seed "5 groups" (brief D-01..D-05) | seed **groups** in the setup scripts | see §7 crosswalk |

**How 36 becomes 35:**

* 36 checklist IDs − 3 IDs whose text predates the agent (A-03, U-02, U-04 → UNESTABLISHED) = **33 distinct generated Java texts**.
* R-09 has one text at 3 call sites (ReservationServlet 129 and 137, BookingServlet 111): 33 + 2 = **35 occurrences**.
* U-05 and U-06 are unreachable (route answers 410) and are deleted, not rewritten: **31 active generated Java operations**.
* Correction: the earlier remediation queue said "32 distinct"; the count is 33. It also omitted **U-03** (favorites list, `UserServlet.java:338`, GENERATED `a9c5cdc`), which is included here.

**How 21 script occurrences split:**

* 8 seed statements in `schema.sql` (lines 213, 226, 227, 228, 267, 271, 284, 290), each copied into `workbench_setup.sql` = 16.
* 4 in `constraint_tests.sql` (26 and 27 are the same text; 28; 35) = 3 distinct.
* 1 in `functional_requirements.sql` (44).
* That makes 21 occurrences and **12 distinct texts**, grouped into **9 operations** (S-01..S-06, C-01, C-02, F-01).

**Unestablished:** 118 distinct texts (49 Java, 71 script; 2 texts appear in both). These go through the **authorship review** in §6, not definite replacement.

**Other findings**

* **Teammate edit.** `origin/main` gained `c1f4a17` (Rishil), which edits the FR-6 map query (UJ-24). It is not in `bradley-dev`. Rishil should record authorship of that edit when it is merged.
* **R-12 and R-13 have no page caller.** `availability.html` only POSTs to `/api/reservations`; `reservations.html` uses `/api/booking`. R-12 and R-13 are classified as *remove obsolete* (G-01), pending the team's confirmation.
* **`/api/images` has no UI caller** (it answers 501 until H-14).
* **`/api/fr` returns each query's text** in its JSON (`"sql": …`). This is noted for the Servlet/JSP migration (`ROUTE_MIGRATION_PLAN.md`).

### Classification used in this packet

| Type | Meaning | Count |
|---|---|---|
| **REPLACE** | generated text; write an independent statement for the same contract | 31 Java ops + 9 script ops |
| **REMOVE** | unreachable or obsolete code; delete the Java and the generated text, write nothing | U-05, U-06; R-12, R-13 + UJ-32 (if G-01 agreed) |
| **NEW** | no statement exists yet | H-1, H-4, H-14, H-15..H-19, H-20 (optional), DEMOTE-01, FX-01 |
| **REVIEW** | unestablished authorship; the original author confirms in the ledger, or a person replaces it | 118 distinct texts (§6) |
| **REUSE** | a confirmed human statement serves the contract unchanged | none yet; candidates marked "reuse candidate" |
| **PENDING DESIGN** | cannot be assigned until a design decision is approved | PAY-01, PAY-02, optional constraints |

---

## 2. Schema and data dictionary (from `schema.sql`, 15 tables)

Foreign keys have **no ON DELETE clause**, so every FK is **RESTRICT**: a parent row cannot be deleted while children exist. `~/Downloads/DB_Model_Design_Document.md` claims CASCADE and SET NULL in places; the DDL does not do that. Deletes must remove children first.

| Table | Columns (type, null, default) | Keys and checks | Cardinality |
|---|---|---|---|
| CITY | city_id INT AI; name VARCHAR(100) NN; state CHAR(2) NN; is_active BOOLEAN NN default TRUE | PK city_id | 1 city : N facilities |
| FACILITY | facility_id INT AI; city_id INT NN; name VARCHAR(150) NN; address VARCHAR(255); latitude DECIMAL(9,6); longitude DECIMAL(9,6); is_active BOOLEAN NN TRUE | FK city_id → CITY | 1 facility : N spaces |
| SPACE | space_id INT AI; facility_id INT NN; name VARCHAR(150) NN; space_type VARCHAR(100); access_mode VARCHAR(30) NN; price DECIMAL(10,2) NN 0.00; is_active BOOLEAN NN TRUE | FK facility_id; CHECK access_mode ∈ {OPEN_PLAY, PAY_TO_PLAY, RESERVATION_ONLY} | 1 space : N slots, N favorites |
| TIME_SLOT | slot_id INT AI; space_id INT NN; start_time DATETIME NN; end_time DATETIME NN; status VARCHAR(30) NN 'AVAILABLE' | FK space_id; CHECK end > start; CHECK status ∈ {AVAILABLE, RESERVED, OPEN_PLAY, CLOSED}; UNIQUE (space_id, start_time, end_time) | 1 slot : 0..1 lock, N reservations (≤1 CONFIRMED) |
| ROLE | role_id INT AI; role_name VARCHAR(50) NN UNIQUE | CHECK role_name ∈ {GENERAL_USER, RESERVATION_USER, ADMIN} | 1 role : N users |
| USER | user_id INT AI; role_id INT NN; email VARCHAR(255) NN UNIQUE; password_hash VARCHAR(255) NN; phone_num VARCHAR(30); email_verified BOOLEAN NN FALSE; twofa_enabled BOOLEAN NN FALSE; billing_address VARCHAR(255); payment_method_stub VARCHAR(100) | FK role_id | exactly 1 role each |
| PREFERENCE | user_id INT PK; default_city_id INT null; default_sport VARCHAR(100); map_radius INT NN 10; notify_pref VARCHAR(30) NN 'EMAIL'; calendar_view VARCHAR(20) NN 'MONTH' | PK = FK user_id; FK default_city_id → CITY | user 1 : 0..1 preference |
| SLOT_LOCK | lock_id INT AI; user_id INT NN; slot_id INT NN **UNIQUE**; created_at DATETIME NN now; expires_at DATETIME NN | FK user_id, slot_id | at most one lock row per slot (live or expired) |
| RESERVATION | reservation_id INT AI; user_id INT NN; slot_id INT NN; status VARCHAR(30) NN 'CONFIRMED'; active_slot_id INT **generated, stored** (= slot_id when CONFIRMED, else NULL); created_at DATETIME NN now | FK user_id, slot_id; CHECK status ∈ {CONFIRMED, CANCELLED}; UNIQUE active_slot_id | ≤1 CONFIRMED per slot; unlimited CANCELLED history |
| EVENT | event_id INT AI; reservation_id INT NN **UNIQUE**; title VARCHAR(150) NN; description TEXT; visibility VARCHAR(20) NN 'PUBLIC' | FK reservation_id; CHECK visibility ∈ {PUBLIC, PRIVATE} | reservation 1 : 0..1 event |
| EVENT_PARTICIPANT | user_id INT NN; event_id INT NN; joined_time DATETIME; status VARCHAR(30) NN 'GOING' | PK (user_id, event_id); CHECK status ∈ {GOING, MAYBE, DECLINED, INVITED} | M:N user–event |
| COMMENT | comment_id INT AI; event_id INT NN; user_id INT NN; body TEXT NN; created_time DATETIME NN now | FK event_id, user_id | event 1 : N comments |
| IMAGE | image_id INT AI; user_id INT NN; event_id INT null; comment_id INT null; file_path VARCHAR(500) NN; image_type VARCHAR(50); img_size INT | FK user_id, event_id, comment_id; CHECK exactly one of event_id / comment_id is set | event 1 : N images; comment 1 : N images |
| SYSTEM_LOG | log_id INT AI; user_id INT null; action VARCHAR(255) NN; logged_at DATETIME NN now | FK user_id | user 1 : N log rows |
| USER_FAVORITE | user_id INT NN; space_id INT NN; created_at DATETIME NN now | PK (user_id, space_id) | M:N user–space |

**Delete order forced by RESTRICT** when an event goes away:

1. Images of its comments.
2. Its comments.
3. Its participants.
4. Its own images.
5. The event.
6. The reservation is then kept, with status CANCELLED.

**Time.** "Future" and "expired" are compared against the database server's current date-time, the same clock every existing check uses. Times arrive from Java as `yyyy-MM-dd HH:mm:ss` strings in local time.

**Booking transactions** (`ReservationServlet.beginBooking`): auto-commit off, READ COMMITTED. Statements marked *locks* must hold the row until commit.

---

## 3. Ordered assignment queue

Do the batches in order; within a batch, top to bottom. Each batch is integrated and tested before the next is handed in.

| Batch | Operations | Why first |
|---|---|---|
| **1. Booking integrity** | R-02, R-03, R-04, R-05, R-06, R-07, R-08, R-09, R-10, R-11, B-01, B-02, B-03, B-04, R-01, A-07; review UJ-30, UJ-31, UJ-15 | guards against double booking; FR-17..25 |
| **2. Events, cleanup, invites, demotion** | E-01..E-06; N-04a, N-04b, N-01; A-06; DEM-01, DEM-02; N-10; review UJ-01, UJ-02, UJ-18, UJ-26, UJ-29, UJ-03, UJ-22 | FR-14..16, 25, 26, 31, 32; needs batch 1 |
| **3. Image metadata** | N-03, N-05a, N-05b, N-06, N-13 | FR-27; needs N-04 from batch 2 |
| **4. User and admin** | U-01, U-03, N-02, A-01, A-02, A-04, A-05, N-07a..d, N-08a, N-08b, N-09, N-11; REMOVE U-05/U-06 (and R-12/R-13 if G-01 agreed) | FR-10..13, 28..32 |
| **5. Seed, fixtures, verification** | S-01..S-06, C-01, C-02, F-01, SD-07..SD-10, FX-01, INIT-01, CV-01, CT-01 | fresh-start quality; FR-24c |
| **6. After design approval** | PAY-01, PAY-02, N-12 (optional), OC-01 (optional constraints) | blocked on decisions in `PAYMENT_DEMOTION_PROPOSAL.md` |

---

## 4. Operation contracts

Common fields: every contract below also has these three blanks, filled in at integration time:

> **Human answer:** _(in the answer file, slot = Operation ID)_
> **Actual author/date:** ______
> **Integration commit/test result:** ______

Paths are under `src/main/java/com/cityrecreation/`. "RS" = `controller/ReservationServlet.java`, "BS" = `controller/BookingServlet.java`, "ES" = `controller/EventServlet.java`, "US" = `controller/UserServlet.java`, "AS" = `controller/AdminServlet.java`, "ACS" = `controller/AdminConsoleServlet.java`. Line numbers are at `74c71ab`. Test IDs: `R:` = `e2e/test_readonly.py`, `I:` = `e2e/test_isolated.py`, `J:` = `e2e/test_journeys.py`, `T:` = `e2e/test_restored.py`. Tests marked *to add (PENDING)* do not exist yet.

### Batch 1: booking integrity

#### R-02 — read booking eligibility
* **Amended (rev 2): see §0.4.**
* **FR:** FR-17, FR-18, FR-19. **Type:** REPLACE (generated `d87a824`).
* **Target:** RS `requireEligible` line 61 (statement), check at 60–78. Call sites: RS 117 (`/lock`), RS 357 (POST create); BS 72 (lock), BS 98 (update).
* **Schema:** USER (role_id, email_verified, twofa_enabled, billing_address, payment_method_stub) → ROLE (role_name).
* **Scenario:** before holding or moving a slot, the app checks that the signed-in user is a reservation-capable, verified, 2FA-enabled user with billing on file.
* **Inputs:** 1 = user_id (Java `int`, SQL INT, never null).
* **Outputs:** 0 or 1 row, labels `role_name` (VARCHAR), `email_verified` (BOOLEAN), `twofa_enabled` (BOOLEAN), `billing_address` (VARCHAR, may be null), `payment_method_stub` (VARCHAR, may be null). 0 rows → Java answers 404 "User not found".
* **Transaction:** inside the booking transaction (`beginBooking`), before R-03. No lock needed.
* **Example:** user 2 = RESERVATION_USER, verified, 2FA on, billing "1 Main St", stub "VISA-4242" → one row with those values. User 1 = GENERAL_USER → one row; Java answers 403 listing the missing role. user_id 9999 → no row.
* **Acceptance:** I:test_general_user_cannot_hold_or_book, T:test_seed_ineligible_user_refused, T:test_missing_billing_refused_then_setup_form_reserves, J:test_j10_demotion_blocks_booking; full regression unchanged.
* **Dependencies:** none.

#### R-03 — read and lock a slot for booking
* **Amended (rev 2): see §0.4.**
* **FR:** FR-03, FR-20, FR-21, FR-22. **Type:** REPLACE (`d87a824`).
* **Target:** RS `requireBookableSlot` lines 83–85 (statement), check 82–100. Call sites: RS 118, RS 358; BS 73, BS 108.
* **Schema:** TIME_SLOT (status, start_time, space_id) → SPACE (is_active, facility_id) → FACILITY (is_active).
* **Scenario:** the slot the user picked must still exist, be in the future, be AVAILABLE, and belong to an active space in an active facility. Two users racing for one slot must be serialized here.
* **Inputs:** 1 = slot_id (`int`, INT).
* **Outputs:** 0 or 1 row: `status` (VARCHAR), `is_future` (BOOLEAN: start_time is after now), `space_active` (BOOLEAN), `facility_active` (BOOLEAN).
  * 0 rows → 404.
  * `is_future` false → 409 "already started".
  * status ≠ AVAILABLE or either flag false → 409.
* **Transaction:** booking transaction; **locks the slot row until commit**, so a second booker waits. Runs after R-02, before R-04/R-05.
* **Example:**
  * A future AVAILABLE slot in an active space → (AVAILABLE, true, true, true).
  * A slot that started an hour ago → is_future false.
  * A slot in a space whose `is_active` is FALSE → space_active false.
* **Acceptance:** J:test_j03_two_users_race_one_slot (two sessions, one wins), T:test_closed_and_past_slots_refused, T:test_deactivated_space_hidden, R:test_availability_page_hides_past_slots.
* **Dependencies:** none.

#### R-04 — is the slot already reserved?
* **FR:** FR-21, FR-22. **Type:** REPLACE (`d87a824`).
* **Target:** RS 97, inside `requireBookableSlot` (inline string passed to `exists`). One call site (reached from all four R-03 call sites).
* **Schema:** RESERVATION (slot_id, status).
* **Inputs:** 1 = slot_id (`int`, INT).
* **Outputs:** existence only. Any row means a CONFIRMED reservation exists on the slot → 409 "no longer available". CANCELLED rows must not count.
* **Transaction:** booking transaction, after R-03's lock.
* **Example:** slot 5 has one CANCELLED and one CONFIRMED → at least one row. Slot 6 has only CANCELLED → no row.
* **Acceptance:** J:test_j03_two_users_race_one_slot, J:test_j06_cancel_reopens_slot_for_others; the constraint demo (C-01) still loads.
* **Dependencies:** R-03.

#### R-05 — does another user hold a live hold on the slot?
* **FR:** FR-20, FR-21. **Type:** REPLACE (`d87a824`).
* **Target:** RS 98, inline `exists`, same method as R-04.
* **Schema:** SLOT_LOCK (slot_id, user_id, expires_at).
* **Inputs:** 1 = slot_id (`int`, INT); 2 = user_id of the caller (`int`, INT).
* **Outputs:** existence. A row exists only if a lock on this slot belongs to **another** user **and** expires after now → 409. Expired locks and the caller's own lock do not count.
* **Transaction:** booking transaction.
* **Example:** user 4 holds slot 7 until 10 minutes from now; user 2 asks → row. Same lock but expired 1 minute ago → no row. User 4 asks about their own lock → no row.
* **Acceptance:** I:test_second_user_cannot_take_held_slot.
* **Dependencies:** R-03.

#### R-06 — clear the caller's own or an expired hold before re-holding
* **FR:** FR-20. **Type:** REPLACE (`d87a824`).
* **Target:** RS `holdSlot` line 105. Called from RS 117 path and BS 72 path through `holdSlot`.
* **Schema:** SLOT_LOCK (UNIQUE slot_id).
* **Inputs:** 1 = slot_id; 2 = user_id (both `int`, INT).
* **Outputs:** affected rows 0 or 1. Removes the slot's lock row only if it belongs to this user **or** has expired. A live lock of another user is left alone. (R-05 has already refused that case.)
* **Transaction:** booking transaction, immediately before R-07.
* **Example:** slot 7 lock by user 4 expired → deleted (1). Slot 7 lock by user 2 live, user 2 re-holds → deleted (1). No lock → 0.
* **Acceptance:** I:test_hold_confirm_and_list; *to add (PENDING):* re-hold by the same user, and takeover of an expired hold.
* **Dependencies:** R-05.

#### R-07 — create a timed hold
* **Amended (rev 2): see §0.4.**
* **FR:** FR-20. **Type:** REPLACE (`d87a824`).
* **Target:** RS `holdSlot` line 107; bindings at 109. Minutes: 10 on `/api/reservations/lock`, 5 on `/api/booking`.
* **Schema:** SLOT_LOCK (user_id, slot_id, created_at default now, expires_at NN).
* **Inputs:** 1 = slot_id (`int`, INT); 2 = user_id (`int`, INT); 3 = minutes until expiry (`int`, INT, 1–60).
* **Outputs:** 1 row inserted; **generated key** `lock_id` returned to Java (read via `getGeneratedKeys`). `expires_at` = now + the given minutes. A second live lock on the same slot fails with a duplicate-key error (UNIQUE slot_id), which Java turns into 409.
* **Transaction:** booking transaction, after R-06; commit makes the hold visible.
* **Example:** (7, 2, 5) at 14:00:00 → new lock, expires 14:05:00, `lock_id` e.g. 31.
* **Acceptance:** I:test_hold_confirm_and_list, J:test_j03_two_users_race_one_slot.
* **Dependencies:** R-06.

#### R-08 — does the caller hold a live hold on the slot?
* **Amended (rev 2): see §0.4.**
* **FR:** FR-22. **Type:** REPLACE (`d87a824`).
* **Target:** RS `confirmHeldSlot` line 119 (inline `exists`). Called from RS POST create (357 path).
* **Schema:** SLOT_LOCK.
* **Inputs:** 1 = slot_id; 2 = user_id (`int`, INT).
* **Outputs:** existence. A row exists only if the lock is this user's and expires after now; otherwise → 409 "hold expired or never placed".
* **Transaction:** booking transaction, after R-02..R-05, before the reservation insert (UJ-30).
* **Example:** user 2's lock on slot 7 expires in 2 minutes → row. Expired 1 second ago → no row.
* **Acceptance:** I:test_hold_confirm_and_list; *to add (PENDING):* confirm after the hold expired is refused.
* **Dependencies:** R-07.

#### R-09 — remove the caller's hold on a slot (one operation, three call sites)
* **FR:** FR-22, FR-24. **Type:** REPLACE (`a9c5cdc`).
* **Target:** RS 129 (after confirm), RS 137 (`freeSlot`), BS 111 (after move).
* **Schema:** SLOT_LOCK.
* **Inputs:** 1 = slot_id; 2 = user_id (`int`, INT).
* **Outputs:** affected rows 0 or 1 (0 is fine: no hold).
* **Transaction:** the caller's booking or cancel transaction.
* **Example:** after user 2 confirms slot 7, their lock row is gone; a lock by user 4 on slot 7 is untouched.
* **Acceptance:** I:test_hold_confirm_and_list, J:test_j07_move_then_old_slot_rebooked.
* **Dependencies:** R-07.

#### R-10 — return a RESERVED slot to AVAILABLE
* **FR:** FR-25, FR-30. **Type:** REPLACE (`d87a824`).
* **Target:** RS `freeSlot` line 136. Called after every cancel (RS 401 path, BS 119 path, ACS 91 path).
* **Schema:** TIME_SLOT.status.
* **Inputs:** 1 = slot_id (`int`, INT).
* **Outputs:** affected rows 0 or 1. Changes only a slot whose status is RESERVED. CLOSED, OPEN_PLAY and AVAILABLE stay as they are.
  * Booking does not set RESERVED; seed and admin edits can. This keeps a cancelled slot reusable.
* **Transaction:** the cancel transaction, after the reservation is set CANCELLED.
* **Example:** slot 12 RESERVED → AVAILABLE (1). Slot 13 CLOSED → unchanged (0).
* **Acceptance:** I:test_cancel_deletes_event_and_restores_slot, I:test_admin_cancels_reservation.
* **Dependencies:** R-11.

#### R-11 — read and lock a confirmed reservation for cancellation
* **FR:** FR-25, FR-30. **Type:** REPLACE (`d87a824`).
* **Target:** RS `cancelAndFree` line 148. Call sites: RS 401 (owner cancel), BS 119 (owner cancel via booking page), ACS 91 (admin cancel). It is followed by UJ-31 at RS 158.
* **Schema:** RESERVATION (reservation_id, slot_id, user_id, status).
* **Inputs:** 1 = reservation_id (`int`, INT).
* **Outputs:** 0 or 1 row: `slot_id` (INT), `user_id` (INT), only for a CONFIRMED reservation. Java compares `user_id` with the caller (admin skips the comparison); a mismatch or 0 rows → 404 (the owner is not revealed).
* **Transaction:** cancel transaction; **locks the reservation row until commit**.
* **Example:** reservation 21 CONFIRMED for user 2 on slot 7 → (7, 2). Reservation 22 CANCELLED → no row.
* **Acceptance:** I:test_cancel_deletes_event_and_restores_slot, T:test_intruder_cannot_cancel, I:test_admin_cancels_reservation, J:test_j11_admin_cancels_reservation_with_event.
* **Dependencies:** none.

#### B-01 — resolve a hold id to its slot
* **Amended (rev 2): see §0.4.**
* **FR:** FR-22. **Type:** REPLACE (`d87a824`).
* **Target:** BS confirm path line 83 (bindings 84). Called from POST `/api/booking` action confirm.
* **Schema:** SLOT_LOCK.
* **Inputs:** 1 = lock_id; 2 = user_id (`int`, INT).
* **Outputs:** 0 or 1 row, label `slot_id`. A row is returned only if the lock belongs to the user and expires after now. 0 rows → 409.
* **Transaction:** booking transaction (`inTransaction`), before R-02/R-03.
* **Example:** lock 31 (user 2, slot 7, 3 minutes left) → 7. Asked by user 4 → no row.
* **Acceptance:** I:test_hold_confirm_and_list, J:test_j02_upgrade_then_book.
* **Dependencies:** R-07.

#### B-02 — read and lock the caller's reservation before a move
* **FR:** FR-24. **Type:** REPLACE (`d87a824`).
* **Target:** BS update path line 100 (bindings 101).
* **Schema:** RESERVATION → TIME_SLOT (start_time).
* **Inputs:** 1 = reservation_id; 2 = user_id (`int`, INT).
* **Outputs:** 0 or 1 row: `slot_id` (the current slot), `is_future` (BOOLEAN: the current slot's start is after now). Only CONFIRMED reservations owned by the user. 0 rows → 404; `is_future` false → 409 "already started cannot be moved".
* **Transaction:** booking transaction; **locks the reservation row**.
* **Example:** reservation 21 (user 2, slot 7 tomorrow) → (7, true). Started reservation (FX-01) → (slot, false).
* **Acceptance:** I:test_edit_reservation_by_space_date_time, I:test_cannot_move_someone_elses_reservation; T:test_started_reservation_cannot_move needs FX-01.
* **Dependencies:** FX-01 for the negative case.

#### B-03 — point a reservation at its new slot
* **Amended (rev 2): see §0.4.**
* **FR:** FR-24. **Type:** REPLACE (`d87a824`).
* **Target:** BS line 109.
* **Schema:** RESERVATION.slot_id (the generated active_slot_id follows it automatically).
* **Inputs:** 1 = new slot_id; 2 = reservation_id (`int`, INT).
* **Outputs:** affected rows 1. If the new slot already has a CONFIRMED reservation, the unique active-slot key fails and Java rolls back with 409.
* **Transaction:** booking transaction, after B-02, R-02, R-03, R-04, R-05 and R-08 on the new slot; then R-09.
* **Example:** reservation 21 moves from slot 7 to slot 8 → reservation 21 now on 8, slot 7 free.
* **Acceptance:** J:test_j07_move_then_old_slot_rebooked.
* **Dependencies:** B-02.

#### B-04 — list a space's bookable slots
* **Amended (rev 2): see §0.4.**
* **FR:** FR-03, FR-20, FR-24. **Type:** REPLACE (`d87a824`).
* **Target:** BS `querySlots` line 183. Call sites: `requireReservableSpace` (BS 168) and GET `/api/booking?space_id=`.
* **Schema:** TIME_SLOT → SPACE → FACILITY; RESERVATION; SLOT_LOCK.
* **Inputs:** 1 = space_id. The current helper binds it as a Java `String`; write it for an INT parameter, and the Java binding will be changed to `setInt`.
* **Outputs:** 0..N rows, labels `slot_id`, `start_time`, `end_time`, `status`, **earliest first**. A slot is listed only if all of these hold:
  * its status is AVAILABLE;
  * its start is after now;
  * its space and facility are active;
  * it has no CONFIRMED reservation;
  * it has no live lock by anyone.
* **Transaction:** read; no lock.
* **Example:** space 1 has slots A (tomorrow, AVAILABLE), B (yesterday), C (CLOSED), D (tomorrow, held by user 4 for 3 more minutes), E (tomorrow, CONFIRMED) → only A.
* **Acceptance:** R:test_availability_page_hides_past_slots, I:test_edit_reservation_by_space_date_time.
* **Dependencies:** none.

#### R-01 — save 2FA flag, billing address and payment stub
* **FR:** FR-10, FR-19. **Type:** REPLACE (`a9c5cdc`).
* **Target:** constant `UPDATE_ELIGIBILITY_SQL` RS lines 40–42. Call sites: RS 331 (`handleEligibility`), `controller/AccountServlet.java` 164 (upgrade verify) and 206 (billing save).
* **Schema:** USER (twofa_enabled, billing_address, payment_method_stub).
* **Inputs:**
  1. twofa_enabled (`boolean`, BOOLEAN)
  2. billing_address (`String`, VARCHAR(255), may be null)
  3. payment_method_stub (`String`, VARCHAR(100), may be null, e.g. `VISA-4242`; never a card number)
  4. user_id (`int`, INT)
* **Outputs:** affected rows 1.
* **Transaction:** AccountServlet 159–171 runs it together with A-06 and A-07 on one connection; the others are single statements.
* **Example:** (true, "1 Main St, San Jose", "VISA-4242", 7) → user 7 updated, other users unchanged.
* **Acceptance:** I:test_upgrade_to_reservation_user_persists_and_requires_2fa, I:test_billing_validation.
* **Dependencies:** none.

#### A-07 — write a system-log entry
* **Amended (rev 2): see §0.4.**
* **FR:** FR-32 (also FR-09 login logging, H-9). **Type:** REPLACE (`a9c5cdc`).
* **Target:** AS `logAction` line 285 (bindings 286–287).
  * Call sites: RS 130 and 405; BS 112 and 121; AS 122, 146, 172, 244 and 263; ACS 118; ES 337; `AuthServlet` 333; `AccountServlet` 171.
* **Schema:** SYSTEM_LOG (user_id null-able FK, action VARCHAR(255) NN, logged_at default now).
* **Inputs:** 1 = user_id (`int`, INT); 2 = action text (`String`, VARCHAR(255); Java cuts it to 255 characters).
* **Outputs:** affected rows 1; logged_at set by the database.
* **Transaction:** the caller's transaction, so a rolled-back booking leaves no log row.
* **Example:** (2, "RESERVATION_CREATE reservation_id=21") → one new row with the current time.
* **Acceptance:** T:test_bookings_and_admin_changes_logged; a refused booking leaves no log row.
* **Dependencies:** none.

#### Batch 1 review items (unestablished, same flow)

* **UJ-30** — insert CONFIRMED reservation (RS 124; inputs user_id, slot_id → generated key).
* **UJ-31** — set reservation CANCELLED (RS 158; input reservation_id → 1 row).
* **UJ-15** — the user's reservations for `reservations.html` (BS 188).

Their original author confirms in the ledger, or a person replaces them under the same contract (§6).

### Batch 2: events, cleanup, invitations, demotion

#### E-01 — set or replace a user's RSVP (also used for invitations)
* **FR:** FR-14, FR-26 (H-12 invitations). **Type:** REPLACE (`a9c5cdc`).
* **Target:** constant `UPSERT_RSVP_SQL` ES 47. Call sites: ES 279 (`handleRsvp`), ES 331 (`handleInvite`, status INVITED).
* **Schema:** EVENT_PARTICIPANT, PK (user_id, event_id); status ∈ {GOING, MAYBE, DECLINED, INVITED}; joined_time.
* **Inputs:** 1 = user_id; 2 = event_id (`int`, INT); 3 = status (`String`, VARCHAR(30), one of the four).
* **Outputs:** if the pair does not exist, add it; if it exists, change its status. Either way, set joined_time to now. Java does not read the affected-row count.
* **Transaction:** RSVP is single-statement. The invitation runs on the connection that also writes A-07.
* **Example:**
  * (5, 3, GOING) with no row → new row (5, 3, now, GOING).
  * Then (5, 3, MAYBE) → same row, status MAYBE, joined_time updated.
  * Host invites user 6 to private event 4 → (6, 4, now, INVITED).
* **Acceptance:** I:test_rsvp_comment_and_delete_own_only, T:test_rsvp_transitions, I:test_private_event_invite_flow, J:test_j05_private_event_with_invitation; no duplicate rows.
* **Dependencies:** none.
* **Note:** the service method `setRsvp` (UJ-44) only allows PUBLIC events with a CONFIRMED reservation, so it cannot serve invitations. It is **not** a reuse candidate.

#### E-02 — add a comment
* **FR:** FR-15. **Type:** REPLACE (`a9c5cdc`).
* **Target:** constant `INSERT_COMMENT_SQL` ES 50; call site ES 299.
* **Schema:** COMMENT (event_id, user_id, body TEXT NN, created_time default now).
* **Inputs:** 1 = event_id; 2 = user_id (`int`, INT); 3 = body (`String`, TEXT, trimmed, 1–2000 characters checked in Java).
* **Outputs:** 1 row; **generated key** comment_id.
* **Transaction:** single statement; Java checks access first (`EventAccess`).
* **Example:** (3, 5, "See you there") → comment 40, created now.
* **Acceptance:** I:test_rsvp_comment_and_delete_own_only, T:test_comments_always_enabled.
* **Dependencies:** none. UJ-46 and UJ-47 (`addComment`) are restricted to public events and are not reuse candidates.

#### E-03 — remove the images of the caller's own comment
* **FR:** FR-16, FR-27. **Type:** REPLACE (`a9c5cdc`).
* **Target:** ES 140 (bindings 142–143), in the comment-delete transaction (autocommit off at ES 137).
* **Schema:** IMAGE.comment_id → COMMENT (user_id).
* **Inputs:** 1 = comment_id; 2 = user_id of the caller (`int`, INT).
* **Outputs:** affected rows 0..N. Remove the image rows of that comment **only if the comment belongs to the caller**. Another user's comment → 0 rows, nothing removed.
* **Transaction:** same transaction as E-04, before it.
* **Example:** comment 40 (user 5) with 2 images; caller 5 → 2 removed. Caller 6 → 0.
* **Acceptance:** I:test_rsvp_comment_and_delete_own_only; with H-14 integrated, deleting a comment with images leaves no image rows.
* **Dependencies:** none. Reuse candidate: UJ-48 (`deleteComment`, line 477), if its authorship is confirmed and its contract matches.

#### E-04 — remove the caller's own comment
* **FR:** FR-16. **Type:** REPLACE (`a9c5cdc`).
* **Target:** ES 148 (bindings 149–150).
* **Inputs:** 1 = comment_id; 2 = user_id (`int`, INT).
* **Outputs:** affected rows 1 if the comment exists and belongs to the user; 0 otherwise. Java answers 403 on 0 and rolls back.
* **Transaction:** after E-03, same transaction.
* **Example:** (40, 5) → 1. (40, 6) → 0.
* **Acceptance:** I:test_rsvp_comment_and_delete_own_only.
* **Dependencies:** E-03. Reuse candidate: UJ-49.

#### E-05 — list an event's participants
* **FR:** FR-14, FR-26, FR-07 (privacy). **Type:** REPLACE (`a9c5cdc`).
* **Target:** ES 171 (binding 179). GET `/api/events/participants`.
* **Schema:** EVENT_PARTICIPANT → USER (email).
* **Inputs:** 1 = event_id (`int`, INT).
* **Outputs:** 0..N rows, labels `user_id` (INT), `user_email` (VARCHAR), `status` (VARCHAR), `joined_time` (DATETIME), earliest joined first. Java hides emails from anyone but the host or an admin.
* **Transaction:** read.
* **Example:** event 3 with users 5 (GOING, 10:00) and 6 (MAYBE, 09:00) → 6 first, then 5.
* **Acceptance:** I:test_private_event_invite_flow, J:test_j04_public_event_community (no email shown to guests).
* **Dependencies:** none. Reuse candidate: UJ-42 (`getEventParticipants`); check that the labels match.

#### E-06 — list an event's comments with authors
* **FR:** FR-15. **Type:** REPLACE (`a9c5cdc`).
* **Target:** ES 206 (binding 214). GET `/api/events/comments`.
* **Schema:** COMMENT → USER.
* **Inputs:** 1 = event_id (`int`, INT).
* **Outputs:** 0..N rows, labels `comment_id`, `event_id`, `user_id`, `user_email`, `body`, `created_time`, oldest first. Java maps the email to a display name.
* **Transaction:** read.
* **Example:** event 3 with comments at 09:00 (user 6) and 09:30 (user 5) → in that order.
* **Acceptance:** I:test_rsvp_comment_and_delete_own_only, J:test_j04_public_event_community.
* **Dependencies:** none. Reuse candidate: UJ-45 (`getEventComments`).

#### N-04a / N-04b — list images of an event / of a comment (H-14, needed by H-1)
* **FR:** FR-25, FR-27. **Type:** NEW.
* **Target:**
  * `controller/ImageServlet.java` `doGet` (line 47 answers 501 today).
  * RS `deleteEventOf` (around 180–195): file names for cleanup after commit.
  * `controller/EventServlet.java` comment delete (E-03), for file cleanup.
  * N-10 (admin event delete).
* **Schema:** IMAGE.
* **Inputs:** N-04a: 1 = event_id (`int`, INT). N-04b: 1 = comment_id (`int`, INT).
* **Outputs:** 0..N rows, labels `image_id`, `user_id`, `file_path`, `image_type`, `img_size`, in upload order (image_id ascending). N-04a returns only images attached directly to the event; N-04b only those of the comment.
* **Transaction:** read. In a delete flow it runs inside the delete transaction, before the deletes.
* **Example:** event 4 has images 1, 2 (event-level) and comment 41 has image 3 → N-04a(4) = 1, 2; N-04b(41) = 3.
* **Acceptance:** FR-27 list test (currently BLOCKED_SQL), I:test_cancel_with_event_images.
* **Dependencies:** none.

#### N-01 — delete an event's own images (H-1)
* **FR:** FR-25, FR-30, FR-32. **Type:** NEW.
* **Target:** RS `deleteEventOf` (lines 172–200), between the participant deletes and `DELETE_OWN_EVENT_SQL`. Also N-10 and DEM-01 flows.
* **Inputs:** 1 = event_id (`int`, INT).
* **Outputs:** affected rows 0..N (all IMAGE rows whose event_id is this event).
* **Transaction:** the cancel transaction. Order:
  1. N-04a to collect file names;
  2. comment images and comments;
  3. participants;
  4. N-01;
  5. the event;
  6. then the reservation is set CANCELLED.

  Files are deleted by Java **after** commit.
* **Example:** cancel reservation 18 whose event 4 has 2 images, 1 comment with 1 image and 3 participants:
  * afterwards the event, its comments, participants and all 3 image rows are gone;
  * reservation 18 is still there as CANCELLED;
  * its slot is free.
* **Acceptance:** I:test_cancel_with_event_images (BLOCKED_SQL today), FR-25c; a failure midway leaves everything unchanged.
* **Dependencies:** N-04a.

#### A-06 — change a user's role
* **FR:** FR-10 (upgrade), FR-31 (admin roles), DEMOTE-01. **Type:** REPLACE (`a9c5cdc`).
* **Target:** constant `UPDATE_USER_ROLE_SQL` AS 268. Call sites:
  * AS 117 (`handleUpdateUserRole`; refuses self-demotion);
  * `AccountServlet` 159 (upgrade, in a transaction with R-01 and A-07);
  * `AccountServlet` 183 (single statement).
* **Inputs:** 1 = role_id (`int`, INT; Java resolves it from the role name); 2 = user_id (`int`, INT).
* **Outputs:** affected rows 1; 0 → user not found.
* **Transaction:** for demotion it moves into the DEMOTE-01 transaction (Java change).
* **Example:** (2, 7) → user 7 becomes RESERVATION_USER.
* **Acceptance:** I:test_admin_role_change_refreshes_user_permissions, J:test_j09_promotion_takes_effect_without_relogin, J:test_j10_demotion_blocks_booking, I:test_upgrade_to_reservation_user_persists_and_requires_2fa.
* **Dependencies:** none.

#### DEM-01 — list and lock a user's outstanding reservations (DEMOTE-01)
* **Amended (rev 2): see §0.4.**
* **FR:** FR-31, FR-25. **Type:** NEW. The demotion rule is approved: cancel outstanding bookings, release holds, remove dependent events, change the role atomically, keep CANCELLED history. The exact definition of "outstanding" is decision **D-17b** in `PAYMENT_DEMOTION_PROPOSAL.md`; the recommended default below is "slot has not ended".
* **Target:** new Java helper `ReservationServlet.cancelAllOutstanding` (to be written), called from AS `handleUpdateUserRole` (117) and ACS when the new role is GENERAL_USER.
* **Schema:** RESERVATION → TIME_SLOT.
* **Inputs:** 1 = user_id (`int`, INT).
* **Outputs:** 0..N rows, labels `reservation_id`, `slot_id`. Only CONFIRMED reservations of that user whose slot **has not ended** (future and in-progress; recommended D-17b). **Locks those reservation rows.** Completed past and CANCELLED reservations are not returned. If the team picks the alternative D-17b ("not yet started"), this contract changes before you write it.
* **Transaction:** demotion transaction. Order:
  1. DEM-01.
  2. For each row: the event cleanup (as in N-01), the reservation set CANCELLED (UJ-31), and R-10.
  3. DEM-02.
  4. A-06.
  5. A-07.

  Commit once; any failure rolls back all of it.
* **Example:** user 7 has reservations 30 (tomorrow), 31 (next week, with event 9), 25 (last week, completed) and 26 (already CANCELLED) → returns 30 and 31 only. After demotion:
  * 30 and 31 are CANCELLED;
  * event 9 and its children are gone;
  * 25 and 26 are unchanged;
  * user 7 is GENERAL_USER.
* **Acceptance:** new test J-DEM-01 (multiple bookings, event with images and RSVPs, a live hold, a past booking kept, existing session refused, rollback on failure). It is PENDING until integrated.
* **Dependencies:** N-01, R-10, UJ-31, A-06, D-17b.

#### DEM-02 — release all holds of a user (DEMOTE-01)
* **FR:** FR-31, FR-20. **Type:** NEW.
* **Target:** same helper as DEM-01.
* **Inputs:** 1 = user_id (`int`, INT).
* **Outputs:** affected rows 0..N (every SLOT_LOCK row of that user, live or expired).
* **Transaction:** demotion transaction, after the cancellations.
* **Example:** user 7 holds slot 12 for 4 more minutes → removed; slot 12 can be held by others at once.
* **Acceptance:** J-DEM-01.
* **Dependencies:** none.

#### N-10 — admin deletes an event without cancelling the reservation (H-18)
* **FR:** FR-32. **Type:** NEW (one statement); the rest reuses batch-2 operations.
* **Target:** new ACS action (Java), reusing `deleteEventOf`'s order without the owner check.
* **Schema:** EVENT.
* **Inputs:** 1 = event_id (`int`, INT).
* **Outputs:** affected rows 0 or 1. Remove the event regardless of host. The existing own-event delete (UJ-26) requires the owner and cannot be reused for an admin.
* **Transaction:** admin transaction:
  1. N-04a and N-04b for file names;
  2. comment images and comments;
  3. participants;
  4. N-01;
  5. N-10;
  6. A-07;
  7. commit, then delete the files.

  The reservation stays CONFIRMED.
* **Example:** admin deletes event 9 (on reservation 31) → event 9 and its children gone; reservation 31 still CONFIRMED.
* **Acceptance:** *to add (PENDING):* admin deletes an event; reservation survives.
* **Dependencies:** N-01, N-04a, N-04b.

### Batch 3: image metadata (H-14)

The file side is done in `controller/ImageStore.java`: JPEG and PNG only, 5 MB, full decode, 40 MP pixel cap, random names. Per-parent caps are `MAX_PER_EVENT = 5` and `MAX_PER_COMMENT = 3`. `ImageServlet.doPost` checks the role and the XOR rule, then answers 501 (line 64).

#### N-03 — add an image row
* **FR:** FR-27. **Type:** NEW.
* **Target:** `ImageServlet.doPost` (replaces the 501 at line 64).
* **Schema:** IMAGE; CHECK exactly one parent.
* **Inputs:**
  1. user_id (`int`, INT)
  2. event_id (`Integer`, INT, **null when commenting**)
  3. comment_id (`Integer`, INT, **null for event images**)
  4. file_path (`String`, VARCHAR(500); the random stored name from `ImageStore.save`)
  5. image_type (`String`, VARCHAR(50): `image/jpeg` or `image/png`)
  6. img_size (`int`, INT bytes)
* **Outputs:** 1 row; **generated key** image_id. Both parents set or both null → the CHECK fails → Java 400.
* **Transaction:** after N-05 in the same transaction; on failure Java deletes the saved file.
* **Example:** (7, 4, null, "a1b2….jpg", "image/jpeg", 812345) → image 12.
* **Acceptance:** I:test_image_upload, FR-27 (BLOCKED_SQL today).
* **Dependencies:** N-05a, N-05b.

#### N-05a / N-05b — count images of an event / of a comment, serialized
* **Amended (rev 2): see §0.4.**
* **FR:** FR-27. **Type:** NEW.
* **Target:** `ImageServlet.doPost`, before N-03.
* **Inputs:** N-05a: 1 = event_id; N-05b: 1 = comment_id (`int`, INT).
* **Outputs:** 1 row, one label `image_count` (INT). Java refuses with 409 at the cap.
* **Transaction:** upload transaction. **Requirement:** two concurrent uploads to the same parent must not both pass the cap. Choose the technique from the course material on transactions and locking, and say in the answer which row(s) your statement locks.
* **Example:** event 4 has 5 images → 5, the upload is refused. Two simultaneous uploads to an event with 4 images → exactly one succeeds.
* **Acceptance:** *to add (PENDING):* concurrent uploads at the cap.
* **Dependencies:** none.

#### N-06 — delete one image row
* **FR:** FR-27, FR-32. **Type:** NEW.
* **Target:** new `ImageServlet.doPost` action `delete` (form POST; see the route plan).
* **Inputs:** 1 = image_id (`int`, INT).
* **Outputs:** affected rows 0 or 1. Java has already checked, using N-13, that the caller is the uploader or an admin.
* **Transaction:** single transaction; file removed after commit.
* **Example:** image 12 by user 7; user 7 deletes → 1; user 5 → refused in Java before this runs.
* **Acceptance:** *to add (PENDING):* delete by uploader, admin; refused for others.
* **Dependencies:** N-13.

#### N-13 — read one image with its owning event
* **FR:** FR-27, FR-07. **Type:** NEW.
* **Target:** `ImageServlet` (serve one image file; authorize delete).
* **Schema:** IMAGE → COMMENT (event_id for comment images).
* **Inputs:** 1 = image_id (`int`, INT).
* **Outputs:** 0 or 1 row, labels `image_id`, `user_id`, `event_id` (null for comment images), `comment_id` (null for event images), `file_path`, `image_type`, `img_size`, `owning_event_id` (the event itself, or the event of the comment). Java runs `EventAccess` on `owning_event_id`, so private-event images stay private.
* **Example:** image 3 on comment 41 of event 4 → owning_event_id 4.
* **Acceptance:** FR-27 private-image denial test (PENDING).
* **Dependencies:** none.

### Batch 4: user and admin

#### U-01 — read the signed-in user's profile
* **FR:** FR-11, FR-12. **Type:** REPLACE (`a9c5cdc`).
* **Target:** US `handleGetMe` line 230 (binding 240). GET `/api/user/me`.
* **Schema:** USER → ROLE; PREFERENCE (0..1) → CITY (default city, optional).
* **Inputs:** 1 = user_id (`int`, INT).
* **Outputs:** 0 or 1 row, labels:
  * from USER and ROLE: `user_id`, `email`, `role_name`, `phone_num`, `email_verified`, `twofa_enabled`, `billing_address`, `payment_method_stub`;
  * from PREFERENCE and CITY: `default_city_id`, `default_city_name`, `default_sport`, `map_radius`, `notify_pref`, `calendar_view`.

  A user with no PREFERENCE row still returns one row, with those preference labels null. Never return `password_hash`.
* **Example:** user 5 without preferences → the row with nulls for preferences. User 2 with default city San Jose → `default_city_name` "San Jose".
* **Acceptance:** I:test_upgrade_to_reservation_user_persists_and_requires_2fa, I:test_preferences_save_validate_and_persist.
* **Dependencies:** none.

#### U-03 — list the user's favorite spaces
* **Amended (rev 2): see §0.4.**
* **FR:** FR-13. **Type:** REPLACE (`a9c5cdc`; missing from the old queue).
* **Target:** US `handleGetFavorites` line 338. GET `/api/user/favorites` (explore.html, favorites.html).
* **Schema:** USER_FAVORITE → SPACE → FACILITY → CITY.
* **Inputs:** 1 = user_id (`int`, INT).
* **Outputs:** 0..N rows, labels `space_id`, `space_name`, `space_type`, `access_mode`, `price`, `facility_name`, `city_name`, `favorited_at` (the favorite's created_at), newest favorite first.
* **Example:** user 5 favorited space 3 yesterday and space 11 today → 11 first.
* **Acceptance:** I:test_favorites_add_view_remove_no_duplicates.
* **Dependencies:** none. Reuse candidate: UJ-40 (`getFavorites`), but it lacks `favorited_at`.

#### N-02 — save the user's phone number (H-4)
* **FR:** FR-11. **Type:** NEW.
* **Target:** `controller/AccountServlet.java` `start` lines 106–111 (refuses today) and the upgrade/phone-change verify step.
* **Schema:** USER.phone_num VARCHAR(30).
* **Inputs:** 1 = phone (`String`, VARCHAR(30), normalized by Java); 2 = user_id (`int`, INT).
* **Outputs:** affected rows 1.
* **Transaction:** Java calls it only **after** the code sent to the new number is verified. It does not change `twofa_enabled` or the role. Another user's id is never accepted: the id comes from the session.
* **Example:** user 7 with no phone verifies "408-555-0123" → stored. Reload shows it.
* **Acceptance:** I:test_phone_change_after_registration_blocked (BLOCKED_SQL today; becomes a positive test).
* **Dependencies:** none.

#### A-01 — list users for the admin
* **FR:** FR-31. **Type:** REPLACE (`a9c5cdc`).
* **Target:** AS line 51; GET `/api/admin/users` (admin.html).
* **Inputs:** none.
* **Outputs:** all users, labels `user_id`, `email`, `role_name`, `email_verified`, `twofa_enabled`, `phone_num`, ordered by user_id. Never `password_hash`, billing or the payment stub.
* **Acceptance:** I:test_admin_role_change_refreshes_user_permissions.

#### A-02 — add a facility
* **FR:** FR-28. **Type:** REPLACE (`a9c5cdc`).
* **Target:** AS line 131 (bindings 134–142); admin.html `adminApi('facilities')`; logs CREATE_FACILITY.
* **Inputs:**
  1. city_id (`int`, INT)
  2. name (`String`, VARCHAR(150))
  3. address (`String`, VARCHAR(255), may be null)
  4. latitude (`BigDecimal`, DECIMAL(9,6), may be null)
  5. longitude (`BigDecimal`, DECIMAL(9,6), may be null)
* **Outputs:** 1 row, **generated key** facility_id; is_active takes its default.
* **Example:** (1, "Lake Park", "1 Lake Rd", 37.3, −121.9) → facility 9, active.
* **Acceptance:** I:test_admin_creates_facility_and_space_that_persist.
* **Note:** UJ-09 (ACS 71) is a second facility insert without coordinates. Keep one.

#### A-04 — find an overlapping slot in a space
* **Amended (rev 2): see §0.4.**
* **FR:** FR-29. **Type:** REPLACE (`a9c5cdc`).
* **Target:** AS line 222 (bindings 224–226), before A-05.
* **Inputs:**
  1. space_id (`int`, INT)
  2. **new end** time (`String` `yyyy-MM-dd HH:mm:ss`, DATETIME)
  3. **new start** time (same type)

  The current Java order is end before start. Another order is fine; state it.
* **Outputs:** 0..N rows, label `slot_id`; any row → 409.
* **Examples:** existing 10:00–11:00.
  * A new 10:30–11:30 overlaps.
  * A new 11:00–12:00 does **not** overlap (touching ends are allowed).
  * A new 09:00–12:00 overlaps.
  * The same times in another space do not overlap.
* **Acceptance:** I:test_admin_slot_creation_validation_and_overlap.

#### A-05 — add a slot
* **Amended (rev 2): see §0.4.**
* **FR:** FR-29. **Type:** REPLACE (`a9c5cdc`).
* **Target:** AS line 235 (bindings 237–240).
* **Inputs:**
  1. space_id (`int`, INT)
  2. start (`String`, DATETIME)
  3. end (`String`, DATETIME)
  4. status (`String`; Java allows only the four values)
* **Outputs:** 1 row, **generated key** slot_id. An exact duplicate trips the unique key (409); end ≤ start trips the CHECK (Java checks first).
* **Acceptance:** I:test_admin_slot_creation_validation_and_overlap, J:test_j08_admin_adds_space_user_books_it.

#### N-07a..d — cities (H-15)
* **FR:** FR-28. **Type:** NEW. CITY already has `is_active`, so deactivation needs no schema change. This corrects the earlier note.
* **Target:** new admin actions (Java) in ACS; admin.html city panel (PENDING).
* **Operations:**

  | ID | Does | Inputs | Outputs |
  |---|---|---|---|
  | N-07a | create | name VARCHAR(100), state CHAR(2) | generated key city_id |
  | N-07b | rename | name, state, city_id | 1 row |
  | N-07c | set active | is_active BOOLEAN, city_id | 1 row |
  | N-07d | list all cities for the admin, inactive included | none | `city_id`, `name`, `state`, `is_active`, by name |

* **Example:** create ("Milpitas", "CA") → city 6, active. Deactivate 6 → admin list shows inactive.
* **Acceptance:** I:test_admin_city_management (BLOCKED_SQL today).
* **Dependency V-CITY:** guests must not see facilities of an inactive city. The search, map and FR queries (UJ-19..UJ-24) must be checked for this. Any that do not filter it need a human edit, recorded as a REVIEW → REPLACE task.

#### N-08a / N-08b — update a facility; set it active or inactive (H-16)
* **FR:** FR-28. **Type:** NEW.
* **N-08a inputs:**
  1. city_id
  2. name
  3. address (null ok)
  4. latitude (null ok)
  5. longitude (null ok)
  6. facility_id
* **N-08a outputs:** 1 row.
* **N-08b:** inputs is_active, facility_id → 1 row.
* **Example:** deactivate facility 2 → its spaces disappear from guest search; reactivate → they return.
* **Acceptance:** FR-28 facility edit tests (PENDING).

#### N-09 — set a space's active flag (H-17)
* **FR:** FR-28. **Type:** NEW. This also covers UJ-11, which only deactivates.
* **Inputs:** 1 = is_active (`boolean`); 2 = space_id (`int`).
* **Outputs:** 1 row.
* **Example:** reactivate space 4 → it is bookable again if its facility is active.
* **Acceptance:** FR-28 space reactivate test (PENDING).

#### N-11 — read the system log (H-19)
* **FR:** FR-32. **Type:** NEW.
* **Target:** new admin view (route plan phase 3).
* **Inputs:**
  1. action prefix (`String`, may be null = all)
  2. user_id (`Integer`, may be null = all)
  3. row limit (`int`, 1–500)
* **Outputs:** labels `log_id`, `user_id`, `user_email` (null if no user), `action`, `logged_at`, newest first, at most the limit.
* **Example:** prefix "ADMIN_" and user null → admin actions only, newest first.
* **Acceptance:** I:test_log_viewer (BLOCKED_SQL today); general users and guests refused in Java.

#### REMOVE U-05, U-06, R-12, R-13 + UJ-32 (done 2026-12-03; see §0.3)
* **U-05** (US 167, legacy register) and **U-06** (US 197, legacy login lookup) sit behind routes that answer 410. Delete the methods and their statements. No replacement SQL.
  * **Acceptance:** `/api/user/register` and `/api/user/login` still answer 410; the checker shows the hashes gone.
* **R-12** (RS 240, GET list) and **R-13** (RS 448, create event, with the ownership check UJ-32 at 436) have no page caller. Event creation lives in `MyEventsServlet` (UJ-27). If the team agrees (G-01), delete them. Otherwise they become REPLACE tasks with these contracts:
  * **R-12:** input user_id. Labels `reservation_id`, `reservation_status`, `created_at`, `slot_id`, `start_time`, `end_time`, `space_id`, `space_name`, `access_mode`, `price`, `facility_name`, `city_name`; newest start first.
  * **R-13:** inputs reservation_id, title, description (empty string if none), visibility → generated key event_id.

### Batch 5: seed, fixtures, verification

The 15-table design stays. Write each seed statement once and use the same text in `schema.sql` and `workbench_setup.sql` (see INIT-01).

| ID | Where now | Behavior to author | Acceptance |
|---|---|---|---|
| S-01 | schema/workbench 213 | Ten USER rows across the three roles. Password hashes are produced by a person running `PasswordUtil.hash` (Java helper) and pasted as data. At least two RESERVATION_USERs fully eligible (verified, 2FA, phone) | every seed account signs in (R: tests) |
| S-02 | 226–228 | Billing address and payment stub (form `VISA-4242`) for the eligible reservation users | booking with seed accounts |
| S-03 | 267 | Spaces 11–12 (Fremont, Vasona) on existing facilities | map/search shows them |
| S-04 | 271 | Ten future slots **relative to the load day** (fixes T-5: today's seed is fixed to Dec 9–11) | booking works on any later day |
| S-05 | 284 | On space 1: one past slot, one CLOSED, one open | R:test_availability_page_hides_past_slots |
| S-06 | 290 | Slots for spaces 11–12 | search "available" filter |
| C-01 | constraint_tests 26–28 | Demonstration rows proving one CONFIRMED + many CANCELLED on one slot is allowed and a second CONFIRMED is refused | CV-01 |
| C-02 | constraint_tests 35 | An event for the reservation just created, and a second event on it refused | CV-01 |
| F-01 | functional_requirements 44 | FR-3 sample with a relative date window | report screenshot |
| SD-07 | IMAGE seed (UNESTABLISHED lines) | Image rows whose files really exist in the image folder, uploaded only by RESERVATION_USER/ADMIN, on events you can still cancel after N-01 | images visible after H-14 |
| SD-08 | SLOT_LOCK seed | No expired holds that look live: either no seed locks, or locks dated relative to load time | no stale holds on demo |
| SD-09 | USER billing seed | Stub format consistent with the billing form | billing page round-trip |
| SD-10 | RESERVATION / EVENT seed | Every CONFIRMED reservation belongs to an eligible RESERVATION_USER; every event sits on a CONFIRMED reservation | admin console shows no orphan |
| FX-01 | new, seed or separate fixture file | **FR-24 started-reservation fixture:** one CONFIRMED reservation of an eligible demo user on a slot that started before load time (end may be later). The slot and reservation must satisfy all constraints | T:test_started_reservation_cannot_move turns from BLOCKED to PASS |
| INIT-01 | `schema.sql` vs `workbench_setup.sql` | Team decision: which file is canonical; the other is kept identical, or replaced by a pointer. No agent-made copy | `diff` of the two files is empty, or one file only |
| CV-01 | `constraint_tests.sql` | Make sure each constraint test really runs (not commented out) and record the observed error for each expected failure | screenshot per constraint in the report |
| CT-01 | Workbench | A person counts rows per table after a fresh load and records them. Current state (H-11): 13 of 15 tables have ≥10 rows; ROLE has 3 and SLOT_LOCK 4. The literal reading of the slides may require ten in every table; decide with the instructor question list | count table in the final report |

### Batch 6: after design approval (not assignable yet)

* **PAY-01, PAY-02** — independent admission fee and booking fee. These need the proposal in `PAYMENT_DEMOTION_PROPOSAL.md` approved first; DDL and dependent statements are assigned afterwards.
* **N-12 (H-20, optional)** — availability that tells HELD from RESERVED. Input space_id; per slot, a state of AVAILABLE, HELD, RESERVED or CLOSED. Assign only if wanted.
* **OC-01 (optional)** — added constraints (preference values, non-negative prices, lock expiry after creation). These need approval as DDL changes.

---

## 5. Recheck of earlier items H-2, H-5..H-10, H-12 (live code, `74c71ab`)

| Item | What it needed | Statements serving it now | Status |
|---|---|---|---|
| H-2 private-event authorization | who may see an event | `EventAccess`: FR-4 (UJ-22), all-events (UJ-03), the user's reservations (UJ-29), RSVP lookup (UJ-43) | no new SQL; all REVIEW |
| H-4 phone | save phone | none | **NEW N-02** |
| H-5 partial search | name/city/type search | `SpaceSearchServlet`: FR-5 (UJ-23), FR-2 (UJ-20), FR-3 (UJ-21), filtering in Java | no new SQL; REVIEW; PAY changes filters |
| H-6 future slots | hide past slots | B-04 (REPLACE); FR-3 + Java filter | covered by B-04 |
| H-7 admin catalog | facility, space, slot admin | A-02, A-04, A-05 (REPLACE); UJ-09..UJ-14 (REVIEW) | gaps are H-15..H-17 → N-07..N-09 |
| H-8 roles | role list and change | A-01, A-06 (REPLACE) | demotion adds DEM-01/02 |
| H-9 login logging | log sign-ins | A-07 via `AuthServlet` 333 (REPLACE) | covered by A-07 |
| H-10 preference constraints | valid values | checked in Java (`UserServlet.preferenceProblem`); save is UJ-34 (REVIEW) | optional OC-01 |
| H-12 invitations | invite by email | lookup by email (UJ-36), RSVP check (UJ-43), E-01 (REPLACE) | covered by E-01 |
| H-13 isolated DB | — | — | no longer required |

---

## 6. Unknown-authorship review (REVIEW)

These are not definite replacements. For each row, a teammate either confirms authorship in the ledger (`kind: confirmed`) or rewrites it under the same contract (`kind: independent`). Instructor question 2 in `audit/handoff/OPEN_QUESTIONS.md` decides whether confirmation is enough.

### Java (56 occurrences, 49 distinct texts)

| ID | Location(s) | Purpose | Note |
|---|---|---|---|
| UJ-01 | ACS:31, JdbcGeneralUserService:478 | delete images of a comment (by comment) | used by cancel cleanup |
| UJ-02 | ACS:32 | delete a comment by id (admin) | cancel cleanup |
| UJ-03 | ACS:33 | list all events | `EventAccess` |
| UJ-04..08 | ACS:38 | admin console lists (facilities, spaces, reservations, events, slots, comments) | 5 texts |
| UJ-09 | ACS:71 | create facility (no coordinates) | duplicate of A-02's purpose |
| UJ-10 | ACS:81 | update space | |
| UJ-11 | ACS:86 | deactivate space | superseded by N-09 if adopted |
| UJ-12 | ACS:106 | update event | |
| UJ-13 | AS:161, ACS:76 | insert space (A-03) | moved by agent, not written |
| UJ-14 | AS:258, ACS:112 | update slot status | |
| UJ-15 | BS:188 | user's reservations (booking page) | batch 1 |
| UJ-16, 17 | DiscussionServlet:42, 57 | discussion list and detail | |
| UJ-18 | ES:46, JdbcGeneralUserService:357 | delete an RSVP | cancel cleanup |
| UJ-19..24 | FunctionalRequirementServlet:42, 54, 64, 75, 87, 104 | FR-1..FR-6 (FR-3 from `main@000e250`; FR-6 edited again in `c1f4a17`) | V-CITY check |
| UJ-25 | HomeServlet:51 | home page | |
| UJ-26..29 | MyEventsServlet:28, 55, 60, 69 (`main@000e250`) | delete own event, create, update, user's reservations with events | |
| UJ-30, 31 | RS:124, 158 | insert CONFIRMED reservation; set CANCELLED | batch 1 |
| UJ-32 | RS:436 | reservation ownership check for R-13 | REMOVE with R-13 |
| UJ-33..35 | US:141/277, 311/195, 380/261 | favorite remove, preferences save (U-02), favorite add (U-04) | |
| UJ-36..49 | JdbcGeneralUserService:31, 60, 103, 161, 226, 291, 307, 336, 375, 395, 423, 448, 477, 479 | user lookup, register, verify email, preferences, favorites, is-favorite, participants, my RSVP, RSVP (public), comments, add comment (2), delete own comment (2) | E-05, E-06, E-03, E-04 reuse candidates |

Hashes for each are in `audit/sql_provenance.json` (class `UNESTABLISHED`).

### Script files (119 occurrences, 71 distinct texts)

| File | Occurrences | Distinct | Lines |
|---|---|---|---|
| `schema.sql` | 45 | 45 | DDL and seed (9–27, 32–194, 205–370) |
| `workbench_setup.sql` | 45 | same 45 | identical copy (INIT-01) |
| `general_user_functional_requirements.sql` | 14 | 14 | 1, 4, 17, 21, 33, 43, 59, 63, 67, 77, 84, 96, 100, 104 |
| `constraint_tests.sql` | 9 | 9 | 1, 5, 6, 7, 13, 19, 20, 34, 36 (CV-01) |
| `functional_requirements.sql` | 6 | 6 | 7, 10, 27, 66, 83, 104 |

---

## 7. Crosswalk to the brief

| Brief | This packet |
|---|---|
| A. Booking R-01..R-13, B-01..B-04 | batch 1; R-12/R-13 → REMOVE or REPLACE (G-01) |
| B. Events E-01..E-06 | batch 2 |
| C. User U-01..U-04 | U-01, U-03 REPLACE; U-02, U-04 REVIEW (UJ-34, UJ-35) |
| D. Admin A-01..A-07 | A-01, A-02, A-04..A-07 REPLACE; A-03 REVIEW (UJ-13) |
| E. Obsolete U-05/U-06 | REMOVE |
| F. Seed D-01..D-05 | D-01 users = S-01, S-02, SD-09 · D-02 spaces = S-03 · D-03 slots = S-04, S-05, S-06, FX-01 · D-04 constraint demo = C-01, C-02, CV-01 · D-05 script sample = F-01; plus SD-07, SD-08, SD-10, INIT-01, CT-01 |
| H-1, H-4, H-14..H-20, H-11 | N-01, N-02, N-03..N-06 + N-13, N-07..N-11, N-12, SD-07..SD-10 |
| NEW DEMOTE-01 | DEM-01, DEM-02 (+ A-06, N-01, UJ-31, R-10) |
| NEW PAY-01/02 | batch 6 (PENDING DESIGN) |
