# Four statements still needed (returned 2026-12-03, round 4)

Behavioral contracts only: no SQL is given here. Write each statement in Workbench yourself. Hand it in as `audit/answers/<name>.md` with an `Author:` line, and run the example shown.

Schema: `schema.sql` as deployed. The connection runs READ COMMITTED inside booking transactions; the server default is REPEATABLE READ.

---

## 1. R-02 (revision 2): read **and lock** booking eligibility

* **Replaces:** the received R-02 (answer file line 7). That version reads correctly but does not lock.
* **Used by:** the first statement of every booking, move, confirm, owner-cancel and demotion transaction; also the admin role-change guard.
* **Input:** 1 = `user_id` (INT, never null).
* **Output:** 0 or 1 row with these labels: `role_name`, `email_verified`, `twofa_enabled`, `billing_address`, `payment_method_stub`.
  * 0 rows → Java answers 404.
* **Locking (the new requirement):**
  * the USER row of that user stays locked until the transaction commits or rolls back;
  * a second transaction running R-02 for the **same** user waits;
  * a different user does not wait;
  * the ROLE row must not be locked: every user shares the same three ROLE rows, so locking them would make all bookings wait for each other.
* **Must not:** change any row.
* **Examples:**
  * user 2 → one row (RESERVATION_USER, 1, 1, an address, `visa-4242`);
  * user 999 → no row;
  * session A runs R-02(2) with auto-commit off and does not commit; session B runs R-02(2) and waits until A commits; session C runs R-02(3) and returns at once.
* **Acceptance:**
  * FR31-h: a confirm racing a demotion of the same user ends cancelled or refused, never CONFIRMED;
  * M-ADM-2: two admins demoting each other at once → exactly one succeeds and at least one ADMIN remains (the guard locks both users with R-02, lower `user_id` first);
  * the existing J03 double-booking race still passes.

## 2. A-08: read and lock one space row (new)

* **Used by:** admin slot creation. It runs first in one transaction:
  1. A-08;
  2. A-04 (overlap check; a row → 409, roll back);
  3. A-05 (insert);
  4. A-07 (log);
  5. commit.
* **Input:** 1 = `space_id` (INT, never null).
* **Output:** 0 or 1 row with one label, `space_id` (INT).
  * 0 rows → 404 "Space not found".
* **Locking:**
  * that SPACE row stays locked until commit or rollback;
  * a concurrent A-08 on the same space waits;
  * A-08 on a different space does not wait.
* **Must not:**
  * change the space, read slots, or check `is_active` (adding slots to an inactive space stays allowed);
  * lock any TIME_SLOT row.
* **Examples:**
  * space 3 → one row, `space_id` 3;
  * space 999 → no row;
  * admin X runs A-08(3) and has not committed; admin Y's A-08(3) waits; after X commits, Y's A-04 sees X's new slot.
* **Acceptance:**
  * M-SLOT-1: two concurrent overlapping creates on one space → exactly one 201 and one 409; two concurrent creates on different spaces → both 201;
  * the existing overlap test still passes.

## 3. E-01i: invite a user without overwriting their answer (new)

* **Used by:** a private event's host inviting a user. E-01 (received) stays for RSVPs only.
* **Inputs:** 1 = `user_id` (INT), 2 = `event_id` (INT).
* **Effect:**
  * if the (user, event) pair is **not** in EVENT_PARTICIPANT, add it with status `INVITED` and `joined_time` set to now;
  * if the pair already exists with **any** status (GOING, MAYBE, DECLINED, INVITED), leave that row unchanged.
* **Affected rows:**
  * 1 = invited;
  * 0 = already invited or already answered.
  * Java answers 200 in both cases. On 0 it says "already on the list" and writes no log row.
* **Must not:** raise an error for an existing pair, or change `status` or `joined_time` of an existing row.
* **Examples:**
  * invite user 6 to event 4 where user 6 is absent → 1 row, status INVITED;
  * the same call again → 0, still one row;
  * user 6 had RSVPed GOING, then the host invites them → 0, status stays GOING.
* **Acceptance:**
  * the private-event invite flow test;
  * new cases: inviting a GOING user keeps GOING; inviting twice leaves one row.

## 4. R-08a: check that **this** hold is still live (new; for the confirm step)

* **Used by:** `/api/booking` confirm. It runs after R-02 and R-03 have locked the user and the slot. The `/api/reservations` path keeps the received R-08 (slot + user).
* **Inputs:** 1 = `lock_id` (INT), 2 = `user_id` (INT), 3 = `slot_id` (INT; the slot already locked by R-03).
* **Output:** 0 or 1 row (any one column).
  * A row is returned **only if** the SLOT_LOCK row with that `lock_id` still exists, belongs to that user, is on that slot, and has not expired (`expires_at` later than now).
  * 0 rows → 409 "Your hold expired", roll back, nothing written.
* **Why:** between B-01 (lock_id → slot) and the locks, the hold the user confirmed can expire and be replaced by a new hold of the same user on the same slot, for example from another tab. The received R-08 would accept that other hold; R-08a must not.
* **Must not:** change or delete the hold. Deleting it is R-09, after the reservation is inserted.
* **Examples:**
  * a live hold 41 of user 2 on slot 17 → one row;
  * hold 41 expired a second ago → no row;
  * hold 41 was deleted and user 2 now holds slot 17 as hold 42; R-08a(41, 2, 17) → no row;
  * R-08a(41, 3, 17), wrong user → no row.
* **Acceptance:**
  * M-HOLD-1: a confirm whose hold expired while it waited for the slot lock → 409, nothing written;
  * M-HOLD-2: a confirm naming an old lock_id after the same user re-held the slot → 409;
  * the normal confirm → 201.
