# Human SQL intake, round 3 (batches 1–4)

Date: 2026-12-03. Base: `bradley-dev` at `9f5f52f`. Contracts: `HUMAN_SQL_ASSIGNMENT.md` revision 2 (§0.4 amendments win over the original §4 entries).

This file contains no SQL. It records which statements arrived, what each one is checked against, and what goes back to the author.

## 1. Intake status

**No statement text has been received yet.** The request that announced 49 candidate statements did not include them. They are not in `audit/answers/` (git-ignored, absent) or anywhere else in the working tree.

So nothing is integrated and nothing goes into the ledger this round. Every operation stays **Pending receipt** until its text arrives in an answer file with an author line.

**Count check.** Batches 1–4 hold exactly 50 operation IDs. A-08 has no statement yet, which leaves 49:

| Batch | IDs | Count |
|---|---|---|
| 1 | R-01, R-02, R-03, R-04, R-05, R-06, R-07, R-08, R-09, R-10, R-11, B-01, B-02, B-03, B-04, A-07 | 16 |
| 2 | E-01, E-02, E-03, E-04, E-05, E-06, N-04a, N-04b, N-01, A-06, DEM-01, DEM-02, N-10 | 13 |
| 3 | N-03, N-05a, N-05b, N-06, N-13 | 5 |
| 4 | U-01, U-03, N-02, A-01, A-02, A-04, A-05, **A-08 (missing)**, N-07a, N-07b, N-07c, N-07d, N-08a, N-08b, N-09, N-11 | 16 (15 received) |
| | | **50 IDs, 49 statements** |

**How to hand them in.** Use one answer file per author, `audit/answers/<name>.md`, from `HUMAN_SQL_ANSWERS_TEMPLATE.md`. Each slot needs the operation ID, its `Author:` line and the statement text.

**Authorship rule.** A statement goes into the ledger (`audit/sql_authorship.json`) only when its author line names a team member **and** that person confirms in writing that they wrote it in Workbench without the generated text. Receiving a statement does not establish authorship. A slot with no author line, or with an author who has not confirmed, is recorded as **Pending authorship confirmation**.

## 2. Pre-classification from the owner's review notes (not yet verified here)

The owner's notes give a disposition for some statements. These cannot be checked until the text arrives; the table records what each one is checked against.

| ID | Disposition (owner's note) | Checked against (rev 2) | Returned to author |
|---|---|---|---|
| R-02 | Needs human revision | §0.4 R-02: the **first** statement of every booking, move, confirm, owner-cancel and demotion transaction; **locks the user's row until commit**; same outputs | §3.1 |
| R-03 | Pending payment schema | §0.4 R-03: adds `city_active` and the booking mode; refuses inactive city and mode "none"; locks the slot | after PAY-00 is reviewed (§3.10) |
| B-04 | Pending payment schema | §0.4 B-04: city active, booking mode ≠ none, outputs the booking fee | after PAY-00 (§3.10) |
| U-03 | Pending payment schema | §0.4 U-03: `access_mode`/`price` replaced by the P1 attribute labels | after PAY-00 (§3.10) |
| A-08 | Missing | §3.2 below | §3.2 |
| N-11 | Accept the SQL; change the Java | three logical inputs bound through five `?` | Java only (§3.3) |
| B-01, R-08 | Check: hold identity after locks | §0.4 B-01, R-08 | §3.4 |
| B-03 | Check: old slot and rollback | §0.4 B-03 | §3.5 |
| N-05a/b | Check: empty-parent concurrency | §0.4 N-05 | §3.6 |
| E-01 | Check: invitation over an RSVP | §4 E-01 + §3.7 | §3.7 |
| A-06 | Check: two admins demoting each other | §3.8 | Java guard only, unless R-02 does not lock |
| all writes | Check: affected-row counts | §3.9 | — |

The other 33 statements have no owner note. They are checked on arrival against their §4 contract and given one of these dispositions:

* Accepted for integration;
* Needs human revision;
* Pending payment schema;
* Pending transaction or dependency;
* Pending authorship confirmation.

**A blocked operation does not block the rest of its batch.** For example, E-01..E-06 can be integrated while N-10 waits for N-01.

## 3. Contract corrections and additions (for the authors)

### 3.1 R-02 — read *and lock* booking eligibility

* **Observed (owner's note):** the statement reads eligibility but does not lock the user's row.
* **Revised contract:** unchanged inputs (1 = user_id) and outputs (`role_name`, `email_verified`, `twofa_enabled`, `billing_address`, `payment_method_stub`; 0 rows → 404).
  * It must **hold a lock on that user's USER row until the transaction ends**, so that a second transaction that runs R-02 for the same user waits.
* **Why:** booking and demotion serialize on this row (§0.1). R-02 is also reused by the admin role-change guard (§3.8), which reads `role_name` under that lock.
* **Acceptance:**
  * FR31-h (a confirm racing a demotion ends cancelled or refused, never CONFIRMED);
  * §3.8 test M-ADM-2;
  * the J03 race still passes.

### 3.2 A-08 — read and lock one space row (new; homework contract)

* **FR:** FR-29. **Type:** NEW.
* **Target:**
  * the admin slot-create action (`AdminServlet.handleCreateSlot`, today auto-commit);
  * the JSP admin slot form after migration.
* **Schema:** SPACE (space_id PK, is_active).
* **Scenario:** two administrators add overlapping slots to the same space at the same moment. Each runs A-04 (overlap check), finds nothing, and inserts. Both slots get in. A-08 makes the second administrator wait until the first one commits, so the second A-04 sees the first slot.
* **Inputs:** 1 = space_id (Java `int`, SQL INT, never null).
* **Outputs:** 0 or 1 row with one label, `space_id` (INT). 0 rows → Java answers 404 "Space not found".
* **Locking:** the returned SPACE row stays locked until the transaction commits or rolls back. A concurrent A-08 on the same space waits. A-08 on a different space does not wait.
* **Transaction:** auto-commit off. Run in this order on one connection:
  1. A-08;
  2. A-04 (any row → 409, roll back);
  3. A-05;
  4. A-07;
  5. commit.

  Any exception rolls back and writes nothing, log row included.
* **Does not:** change the space, read slots, or check `is_active`. A slot may be added to an inactive space, as today; the active check stays in the booking path.
* **Examples:**
  * Space 3 exists → one row, `space_id` = 3.
  * Space 999 → no row.
  * Admin X runs A-08 on space 3 and has not committed. Admin Y runs A-08 on space 3: Y waits until X commits. Y's A-04 then finds X's slot if they overlap.
* **Acceptance:**
  * I:test_admin_slot_creation_validation_and_overlap (unchanged);
  * new M-SLOT-1: two concurrent overlapping creates on one space → exactly one 200 and one 409. Two concurrent creates on different spaces → both 200.
* **Dependencies:** A-04, A-05, A-07 (same transaction).

### 3.3 N-11 — read the system log: Java binding for five placeholders

* **Observed (owner's note):** the statement uses five `?` for the three logical inputs (action prefix, user_id, limit). An optional filter needs its value twice, once for the "is it null" test and once for the comparison.
* **Not an SQL change.** The Java binds by position from the statement's own order. When the text arrives, its `?` positions are written next to the constant as a comment, e.g.:
  * `1 = prefix, 2 = prefix, 3 = user_id, 4 = user_id, 5 = limit`
* **Java rules:**
  * `prefix` is `setString` or `setNull(VARCHAR)`;
  * `user_id` is `setInt` or `setNull(INTEGER)`;
  * `limit` is an `int` clamped to 1–500 **before** binding.
* **Acceptance:** I:test_log_viewer covers:
  * all rows;
  * prefix only;
  * user only;
  * both;
  * limit 1;
  * a guest and a general user are refused.

### 3.4 B-01 and R-08 — keep the intended hold after the locks

* **Rule (rev 2):** B-01 only maps lock_id → slot_id before any lock. After R-02 and R-03 have locked the user and the slot, R-08 re-checks that a live hold exists on the locked slot.
* **Gap to check in the text:** R-08's contract checks "a live hold of this user on this slot", not "**this** hold". Between B-01 and the locks, the hold the user confirmed could expire and be replaced by a new hold of the same user on the same slot. The new hold could come from another tab, through R-06 and then R-07. R-08 would then accept a different lock row.
* **Revised contract for the confirm path (`/api/booking` confirm):**
  * R-08 receives the **lock_id** as an extra input;
  * it returns a row only if that lock row still exists, belongs to the user, is on the locked slot, and has not expired.
  * The `/api/reservations` POST path has no lock_id. It keeps the slot + user form.
  * The author may write one statement with an optional lock_id input, or two statements (R-08a with lock_id, R-08b without). The answer must say which.
* **Acceptance:**
  * a confirm whose hold expired while it waited for the slot lock → 409, nothing written;
  * a confirm naming an old lock_id after the same user re-held the slot → 409;
  * the normal confirm → 201.
  * These are mutation tests M-HOLD-1/2 (§5).

### 3.5 B-03 — release the old slot and roll back on any failure

* **Rule (rev 2):**
  1. R-02;
  2. B-02 (gives the old slot id, locks the reservation);
  3. R-03, R-04, R-05, R-08 on the new slot;
  4. B-03;
  5. R-10 on the **old** slot;
  6. R-09 on the new slot;
  7. A-07;
  8. commit.
* **What B-03 itself must guarantee:**
  * it changes exactly the one reservation named by reservation_id;
  * it changes it only while that reservation is still CONFIRMED;
  * a duplicate-key failure (the new slot already has a CONFIRMED reservation) raises an error and is not silently ignored.
* **Java side (agent):**
  * B-03 must report exactly 1 affected row, otherwise roll back with 409;
  * R-10's count may be 0 (the old slot was AVAILABLE, not RESERVED), which is legitimate (§3.9);
  * every `SQLException` rolls back.
* **Acceptance:**
  * J:test_j07_move_then_old_slot_rebooked;
  * new M-MOVE-1: a move onto a slot that another user confirms first → 409, the reservation is still on the old slot and the hold is kept.

### 3.6 N-05a / N-05b — the cap under concurrency, including an empty collection

* **Rule (rev 2):** locking existing IMAGE rows cannot serialize the first uploads to a parent that has none. The statement must lock a row that always exists for that parent:
  * the EVENT row for N-05a;
  * the COMMENT row for N-05b.
  * The count is then read **after** that lock is granted.
* **Visibility check for the reviewer:** under READ COMMITTED, the count is read after the lock. It then sees every image committed by the transaction that held the lock before. The second uploader therefore counts the first one's row.
  * If the author's text takes the lock and computes the count **in the same statement**, the count must be evaluated after the lock is granted. With some techniques it is evaluated before, and the second uploader then counts a stale value.
  * The answer must say what is locked and show the Workbench experiment with two sessions:
    1. session A locks and inserts, without committing;
    2. session B issues the count and waits;
    3. A commits;
    4. B returns the new count.
* **Acceptance:** M-IMG-1 (§5):
  * two simultaneous first uploads to an empty event with cap 1 (test override) → exactly one succeeds;
  * at cap 5 with 4 images → exactly one of two succeeds;
  * the same with a comment (cap 3).

### 3.7 E-01 — an invitation must not overwrite an existing RSVP

* **Observed (owner's note):** E-01 is "insert, or change the status if the pair exists". The invitation call site passes INVITED, so inviting someone who already answered GOING, MAYBE or DECLINED would reset their answer to INVITED.
* **Revised contract.** E-01 stays as is for `handleRsvp`. Invitations get their own operation:
  * **E-01i — invite a user (new):**
    * inputs: 1 = user_id, 2 = event_id (`int`, INT);
    * adds the pair with status INVITED and joined_time now **only if the pair does not exist**;
    * an existing row of any status is left unchanged;
    * affected rows: 1 = invited, 0 = already on the list.
  * Java answers 200 in both cases. On 0 it says the user is already invited or has answered, and it does not write a second A-07 row.
* **Acceptance:**
  * I:test_private_event_invite_flow;
  * new case: invite a user who RSVPed GOING → their status stays GOING;
  * inviting twice → one row.

### 3.8 Two administrators demoting each other

**Finding (code reading, `AdminServlet.java:101-124`; not yet run):**

1. `requireAdmin` reads the actor's role once at the start of the request, without a lock.
2. A-06 then runs with auto-commit.

With two administrators A and B, the steps can interleave:

1. A's request passes `requireAdmin`.
2. B's request passes `requireAdmin`.
3. A demotes B.
4. B demotes A.

Both updates commit and **no administrator is left**. The self-demotion refusal only stops A demoting A. A sequential attempt is already refused: once A's change commits, B's next request re-reads B's role and is refused (D-17f).

**Guard (Java plus R-02, no new SQL):**

* The role change runs with auto-commit off.
* It locks **both** user rows with R-02: first the lower user_id, then the higher (one lock order, no deadlock).
* After the locks, it checks the actor's `role_name` again. If the actor is no longer ADMIN → 403, roll back.
* The self-demotion refusal stays (D-17e).
* This depends on R-02 locking (§3.1). Until R-02 is integrated, the guard cannot be built without agent-written SQL, so it waits for R-02.

**Acceptance:** M-ADM-2 (§5): two admin sessions, each demoting the other at the same moment → exactly one succeeds and at least one ADMIN remains.

### 3.9 Affected-row assumptions

* The JDBC URL does not set `useAffectedRows`. MySQL Connector/J then returns **matched** rows, not changed rows.
* Updates that set a value equal to the current one therefore report 1 when the row exists. These legitimate no-ops include A-06 (same role), N-07c, N-08b and N-09 (same flag), and N-02 (same phone).
* Java must treat 0 as "not found" only for those statements. **If anyone adds `useAffectedRows=true`, these checks break**, so the URL stays as it is (note added to COMMANDS).

| Statement | 0 means | Java on 0 |
|---|---|---|
| A-06 | user not found | 404 (today the result is ignored and 200 is returned; fixed when A-06 is integrated) |
| N-02, N-07b/c, N-08a/b, N-09 | target not found | 404 |
| E-04 | not the owner, or gone | 403, roll back |
| B-03 | reservation no longer CONFIRMED | 409, roll back |
| R-06, R-09, R-10, DEM-02, E-03, N-01 | nothing to do | continue (legitimate) |
| N-06, N-10 | already deleted | 404 |
| E-01i | already invited or answered | 200, no log row |

### 3.10 Statements that wait for PAY-00

R-03, B-04 and U-03, and the PAY-02 set (UJ-10, UJ-13, UJ-19..UJ-24, UJ-04..UJ-08), use the attribute names fixed by `PAY00_SPEC.md`.

* Statements already written for them are held, not rejected.
* Once the owner approves the names in PAY-00 §2, each comes back with one change: use those names.

## 4. Integration rules for this round (unchanged)

* Verbatim copy into a named constant; the Java changes bindings, labels and transactions only.
* A ledger entry needs:
  * the author's confirmation;
  * the commit;
  * the passing acceptance run;
  * `sql_provenance.py --strict` showing the generated hash gone.
* No agent-written SQL anywhere: application, fixtures or tests.

## 5. Mutation-test plan (needs the owner's authorization before running)

* **Database:** `city_recreation` on `localhost:3306`, as reported by `/api/health/db`, with `require_explicit: true`. The run refuses to start on any other catalog.
* **Backup:**
  * take a fresh `mysqldump` of `city_recreation` before the run;
  * record its sha256 in the run record (the harness does this from `E2E_DEV_BACKUP`);
  * verify the backup by restoring it into a scratch schema, which also needs authorization, or at least by checking that it ends with the dump-completed line.
* **Restore after the run:** `audit/handoff/RESTORE_PROCEDURE.md`.

| Test | Operations | Expected DB change | Image storage |
|---|---|---|---|
| M-ADM-2 | R-02, A-06, A-07 | one role row changes; one SYSTEM_LOG row; the other request writes nothing | none |
| M-SLOT-1 | A-08, A-04, A-05, A-07 | one TIME_SLOT row + one log row per successful create | none |
| M-HOLD-1/2 | B-01, R-02, R-03, R-08, UJ-30, R-09, A-07 | refused confirm: nothing; normal confirm: one RESERVATION, one SLOT_LOCK deleted, one log row | none |
| M-MOVE-1 | R-02, B-02, R-03..R-05, R-08, B-03, R-10, R-09, A-07 | refused move: nothing (hold kept) | none |
| M-IMG-1 | N-05a/b, N-03 | one IMAGE row per accepted upload | one file per accepted upload under the image folder; refused uploads leave no file. Files from the run are listed and removed after the restore |
| M-IMG-2 | N-04a/b, N-13, N-06 | IMAGE row removed | file removed **after** commit; a rolled-back delete keeps the file |
| M-CLEAN-1 | N-04a, N-01, E-03, E-04, N-10 | event subtree removed; reservation kept (CONFIRMED for N-10, CANCELLED for cancel) | all files of that event and its comments removed after commit |
| M-DEM-1 | R-02, DEM-01, N-01, R-10, DEM-02, A-06, A-07 | outstanding reservations CANCELLED, events gone, holds gone, role GENERAL_USER; past bookings kept | event files removed after commit |
| M-PHONE-1 | N-02 | USER.phone_num of the session user only | none |

Nothing here runs until the statements are integrated and the owner authorizes the data-changing run.
