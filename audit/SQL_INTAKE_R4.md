# Human SQL intake, round 4 (batches 1–4 received)

**Received:** 2026-12-03 13:40 PST, pasted in chat.

* **Verbatim copy:** `audit/answers/SQL_R4_SUPPLIED_20261203.sql`. This folder is git-ignored, so the copy is local only. Only a two-line header was added.
* **Contracts:** `HUMAN_SQL_ASSIGNMENT.md` rev 2, plus the corrections in `SQL_INTAKE_R3.md` §3.
* **Contents:** this file contains no SQL. It gives operation IDs, line numbers in the answer file, hashes and dispositions.
* **Status:** nothing has been integrated into the application yet.

## 1. What was checked (no statement was executed)

| Check | Result |
|---|---|
| Count | 49 statements, which match the 49 IDs of R3 §1 in order. A-08, E-01i and R-08a were not included |
| Parse and names | Each statement was sent to `PREPARE` on `city_recreation` (MySQL 26.7.0), then `DEALLOCATE`. **All 49 prepare without error**: syntax, tables and columns all resolve. `PREPARE` runs nothing and changes nothing. The check itself was tested: a wrong column, a wrong table and a syntax error are each rejected |
| Identity with agent-generated text | Normalized and compared (whitespace and case ignored) with every statement in `src/main/java`. **12 are text-identical to statements that `sql_provenance.py` classes GENERATED** (see §3) |
| Authorship lines | **None.** The paste has no per-statement `Author:` line |

## 2. Dispositions

Key:

* **Accept** means the statement meets its contract and can be integrated verbatim.
* **Ledger** is the column for the authorship record. Every statement is "Pending authorship confirmation" until a named author confirms (R3 §1 rule).

| ID | Line | Disposition | Note |
|---|---|---|---|
| R-02 | 7 | **Needs human revision** | It does not lock the user row, which rev 2 (R3 §3.1) requires. It works as the old read-only form, but the demotion race guard (§3.8) and FR31-h still wait |
| R-03 | 17 | Accept for today's schema; **pending PAY-00** | `FOR UPDATE OF ts` locks the slot row only, which is enough. City active and booking mode are added after PAY-00 |
| R-04 | 28 | Accept | |
| R-05 | 35 | Accept | |
| R-06 | 43 | Accept | Text-identical to GENERATED |
| R-07 | 48 | Accept | Text-identical to GENERATED |
| R-08 | 52 | Accept for `/api/reservations` only | The confirm path still needs **R-08a with lock_id** (R3 §3.4), which was not received |
| R-09 | 60 | Accept | Text-identical to GENERATED (3 call sites) |
| R-10 | 65 | Accept | Text-identical to GENERATED. 0 rows is legitimate |
| R-11 | 71 | Accept | Text-identical to GENERATED |
| B-01 | 78 | Accept | Text-identical to GENERATED. It is a lookup with no lock, as rev 2 says |
| B-02 | 85 | Accept | `FOR UPDATE OF r` |
| B-03 | 95 | Accept, **with an ordering condition** | It has no `status = 'CONFIRMED'` condition. It is safe only because B-02 has locked that CONFIRMED row in the same transaction; Java must keep B-02 before B-03 and require exactly 1 affected row. Text-identical to GENERATED |
| B-04 | 100 | Accept for today's schema; **pending PAY-00** | Same rules as the current `querySlots`. City active and fee come after PAY-00 |
| R-01 | 124 | Accept | Text-identical to GENERATED |
| A-07 | 131 | Accept | |
| E-01 | 137 | Accept for RSVP only | **E-01i was not received**, so invitations keep their current code. E-01 for an invite would reset an existing RSVP (R3 §3.7). Uses `AS incoming`, which this server accepts |
| E-02 | 144 | Accept | |
| E-03 | 148 | Accept | 0 rows is legitimate |
| E-04 | 155 | Accept | Text-identical to GENERATED. 0 rows → 403 and roll back |
| E-05 | 160 | Accept | |
| E-06 | 170 | Accept | |
| N-04a | 182 | Accept | |
| N-04b | 188 | Accept | |
| N-01 | 194 | Accept | This unblocks cancelling the seed events that have images (H-1, FR25-c) |
| A-06 | 198 | Accept | Text-identical to GENERATED. The two-admin guard still waits on the R-02 revision |
| DEM-01 | 203 | Accept | Uses D-17b "slot has not ended" (`end_time > NOW()`) |
| DEM-02 | 212 | Accept | |
| N-10 | 216 | Accept | There is no cascade on EVENT. Java must first delete comment images, comments and participants (existing statements, not human-authored) and run N-01, as N-10's contract orders |
| N-03 | 222 | Accept | |
| N-05a | 226 | **Pending verification** | It locks the EVENT row, which always exists, so empty events are covered. The count is a non-locking subquery. Under the server default REPEATABLE READ, a read earlier in the same transaction would make the count stale, so the upload transaction must use READ COMMITTED (Java). R3 §3.6 asks for the two-session Workbench experiment; it is not attached. Test M-IMG-1 needs authorization |
| N-05b | 236 | **Pending verification** | Same as N-05a, on the COMMENT row |
| N-06 | 246 | Accept | |
| N-13 | 250 | Accept | |
| U-01 | 265 | Accept | |
| U-03 | 286 | Accept for today's schema; **pending PAY-00** | It uses `access_mode` and `price`, which PAY-00 renames |
| N-02 | 302 | Accept | This unblocks FR11-b |
| A-01 | 307 | Accept | |
| A-02 | 318 | Accept | Text-identical to GENERATED |
| A-04 | 322 | Accept | Text-identical to GENERATED. Bind 2 = new end, 3 = new start. **A-08 is still missing**, so concurrent overlapping creates can both succeed |
| A-05 | 329 | Accept | Text-identical to GENERATED |
| N-07a | 333 | Accept | |
| N-07b | 337 | Accept | |
| N-07c | 343 | Accept | |
| N-07d | 348 | Accept | |
| N-08a | 353 | Accept | This can also carry the SD-11 coordinate fixes, as data the team enters |
| N-08b | 362 | Accept | |
| N-09 | 367 | Accept | |
| N-11 | 372 | Accept | Five placeholders: 1 = prefix, 2 = prefix, 3 = user_id, 4 = user_id, 5 = limit (clamped to 1–500 in Java) |

**Totals:**

* 41 Accept, 3 of them only for today's schema, pending PAY-00: R-03, B-04, U-03;
* 4 Accept with a stated limit: R-08, E-01, A-06, A-04;
* 1 Accept with an ordering condition: B-03;
* 2 Pending verification: N-05a and N-05b;
* 1 Needs human revision: R-02.

**Still not received:** A-08, E-01i, R-08a.

## 3. Authorship: the decision that belongs to the team

These 12 statements are text-identical to statements the agent wrote:

R-06, R-07, R-09, R-10, R-11, B-01, B-03, R-01, E-04, A-06, A-02, A-05.

* Identical text is **not proof of copying**: short statements over the same columns converge.
* It also **cannot be shown to be independent work**.
* `sql_provenance.py` identifies statements by hash, so these 12 stay classed GENERATED after integration. Only a ledger entry would change that, and it needs the named author's written confirmation (R3 §1).
* In the demo, say only this: "submitted by the team; authorship confirmation pending for statements identical to earlier generated text."

The other 37 are new text. They still need an author per statement before they go into the ledger.

## 4. Integration plan (not started)

1. **Batch 1:** R-03..R-11, B-01..B-04, R-01, A-07 go into `ReservationServlet`, `BookingServlet` and `AccountServlet`. They are copied verbatim into named constants, with bindings, labels and transactions as in R3 §3.4, §3.5 and §3.9. J-series and I-series booking tests follow.
2. **Batch 2:** E-01..E-06, N-04a/b, N-01 (unblocks cancel-with-images), N-10 and DEM-01/02 with A-06 (the DEMOTE-01 helper).
3. **Batch 3:** N-03, N-06, N-13, then N-05a/b after verification. `ImageServlet` stops answering 501.
4. **Batch 4:** U-01, U-03, N-02, A-01, A-02, A-04, A-05, N-07a–d, N-08a/b, N-09, N-11. New JSP admin forms: cities, facility edit, space reactivate, log viewer.
5. For each batch:
   * build;
   * run the read-only suite;
   * run the mutation tests of R3 §5, which **need a fresh authorization** for backup, run and restore;
   * check `sql_provenance.py --strict`.

## 5. Round 4b: the four missing statements (received about 14:06)

* **Verbatim copy:** `audit/answers/SQL_R4b_SUPPLIED_20261203.sql`.
* **Checks:** all 4 prepare without error (`PREPARE` / `DEALLOCATE` on `city_recreation_cand`; nothing was executed). None is text-identical to any statement in the code.
* **Authorship:** no `Author:` lines, so all 4 are pending confirmation.

| ID | Line | Disposition | Note |
|---|---|---|---|
| R-02 rev 2 | 5 | **Accept** | `FOR UPDATE OF u` locks the USER row only, not the shared ROLE rows, as the contract requires. Integration changes the start of every booking transaction and the role-change guard. It needs M-ADM-2, FR31-h and the J03 race rerun before any protection is claimed |
| A-08 | 16 | **Accept** | Locks one SPACE row; no other effect. Needs M-SLOT-1 (two concurrent overlapping creates) before the race fix is claimed |
| E-01i | 22 | **Accept, with a Java precondition** | `INSERT IGNORE` leaves an existing pair unchanged (0 rows), as required. It also downgrades *other* errors, such as a missing user or event (foreign key), to warnings with 0 rows. So Java must confirm the invited user and the event exist before calling it, or a bad id would be reported as "already on the list" |
| R-08a | 26 | **Accept** | Matches the contract: this lock_id, this user, this slot, not expired. Needs M-HOLD-1/2 |

All four of these statements are for concurrency or the booking path. Integration status is in `DEMO_RUNBOOK.md` §0a.
