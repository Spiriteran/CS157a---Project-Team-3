# Remaining human SQL work: summary

This is a summary of `audit/SQL_REMEDIATION_QUEUE.md`. That file is authoritative for location, original commit, parameter order, transaction and test IDs. This page describes behavior only. It contains no SQL, and none was written for it.

Ledger: `audit/sql_authorship.json` is **empty**, so no statement has a recorded human author yet. The checker (`audit/tools/sql_provenance.py`) is change-control evidence only. It shows which commit introduced a statement's text, not who wrote it.

| Class | Count | Meaning |
|---|---|---|
| GENERATED | 56 occurrences: 32 distinct Java operations + 9 seed/script operations | introduced by agent commits `a9c5cdc`, `b9a5ae1`, `2edff67`, `d87a824` |
| UNESTABLISHED | 175 | present before the agent's first commit; authorship not shown by git |
| NEW_UNRECORDED | 0 | nothing added since |

## H-21: replace the generated statements (each person writes their own version from the behavior description)

**A1. Booking core.** This guards against double booking, so do it first.

| Ref | Behavior |
|---|---|
| R-02 | Read a user's eligibility facts: role, e-mail verified, 2FA, billing, payment stub |
| R-03 | Read and **lock** a slot's status, whether it is in the future, and whether its space and facility are active |
| R-04 | Does a confirmed reservation exist on the slot? |
| R-05 | Does someone else hold a live hold on the slot? |
| R-06 | Clear the user's own or an expired hold on the slot |
| R-07 | Create a timed hold and return its id |
| R-08 | Does the user hold a live hold on the slot? |
| R-09 | Remove the user's hold on the slot. One operation used at three call sites |
| R-10 | Return a RESERVED slot to AVAILABLE |
| R-11 | Read and **lock** a confirmed reservation's slot and owner |
| B-01 | Resolve a hold id to its slot, for this user, if not expired |
| B-02 | Read and **lock** the user's confirmed reservation: its slot and whether it is in the future |
| B-03 | Repoint a reservation to another slot |
| B-04 | List a space's bookable slots, earliest first |
| R-01 | Save a user's 2FA flag, billing address and payment stub |
| R-12 | List a user's reservations with place details, newest first |
| R-13 | Create the event for a reservation and return its id |

**A2. Events.**

| Ref | Behavior |
|---|---|
| E-01 | Set or replace a user's RSVP |
| E-02 | Add a comment |
| E-03 | Remove a comment's images, own comment only |
| E-04 | Remove own comment |
| E-05 | List an event's participants |
| E-06 | List an event's comments with their authors |

**A3. Accounts and admin.**

| Ref | Behavior |
|---|---|
| U-01 | Read a profile with preferences and default city |
| A-01 | List users with role and flags |
| A-02 | Add a facility |
| A-04 | Find an overlapping slot in a space |
| A-05 | Add a slot |
| A-06 | Change a user's role |
| A-07 | Write a system-log entry |
| U-05, U-06 | Unreachable (the route answers 410). **Delete them; do not rewrite** |

**B. Seed and script data (`2edff67`).** Each was written once and pasted into both setup files.

| Ref | Behavior |
|---|---|
| S-01 | Ten seed users with Java-made password hashes |
| S-02 | Billing for three seed users |
| S-03 | Fremont and Vasona spaces |
| S-04 | Ten future slots relative to the load day |
| S-05 | Past, closed and open test slots on space 1 |
| S-06 | Slots for the new spaces |
| C-01, C-02 | Constraint demo: reservations on one slot, and an event |
| F-01 | Relative date window in the FR-3 sample query |

For each item, the person records their name and the replacement commit in the ledger. The kind is `independent` if they wrote it from the behavior description, or `reviewed` if they kept the generated text after review. **The team and instructor must decide whether `reviewed` is acceptable at all** (see `OPEN_QUESTIONS.md`).

## New operations: no SQL exists yet

| Ref (handoff) | Behavior | Unblocks |
|---|---|---|
| N-04 (H-14) | List images of an event or a comment | FR-27 |
| N-01 (H-1) | Delete an event's images inside the cancel transaction (needs N-04 first, for file cleanup) | FR-25c |
| N-03, N-05, N-06 (H-14) | Add an image row (event XOR comment); count images under a lock so two uploads cannot both pass the limit; delete one image (uploader or admin) | FR-27b |
| N-02 (H-4) | Set the signed-in user's phone | FR-11b |
| N-07 (H-15) | Add or rename a city. Deactivation only if a schema change is approved | FR-28b |
| N-08 (H-16) | Update a facility; activate or deactivate it | FR-28 |
| N-09 (H-17) | Reactivate a space | FR-28 |
| N-10 (H-18) | Admin deletes an event, with the same cleanup as cancel | FR-32 |
| N-11 (H-19) | Read the system log with filters | FR-32c/d |
| N-12 (H-20, optional) | Availability that distinguishes held from reserved | FR-03 |

## Unestablished (175)

These are statements that predate the agent and whose author git cannot show, for example A-03, U-02 and U-04, which the agent moved without changing. They need **review or confirmation by their original authors**; they don't block under the current rule unless the instructor says otherwise.

## Order

1. Seed S-01/S-02, then S-03..S-06.
2. A1 booking core.
3. A2 and A3; delete U-05/U-06.
4. N-04 → N-01, then N-03/N-05/N-06.
5. N-02, then N-07..N-11, then N-12.
6. Run `sql_provenance.py --strict` and the full suite, and attach both to the PR.
