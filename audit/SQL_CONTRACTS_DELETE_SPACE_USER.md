# Contracts for deleting a space and removing a user account (not yet supplied; no SQL here)

Date: 2026-12-03. Raised after the demo: admins cannot delete a space (only deactivate/reactivate, N-07..N-09) and cannot delete an account (roles are only GENERAL_USER, RESERVATION_USER, ADMIN; no "no account" role and no account status). Neither exists in the schema, the received SQL (R4/R4b) or the Java. Round 4 is not edited; this is a new file.

**First a decision, not code.** Neither is clearly required:
* FR-28 reads "Admin CRUD cities, facilities, spaces (**deactivate**)". The parenthesis suggests deactivation is the intended delete.
* FR-31 reads "assigns/revokes roles, manages users". The audit bundle already notes there is no suspend (`USER.account_status` absent; a schema change, D-10 needs approval).
* `db_model_design.md` (lines 185–195): never delete a user who has reservations; a "safely deleted" user's preferences vanish; deleting a structural layer deletes its children; a city is not deleted while it has active facilities.
Instructor question 7 (partial FRs) applies if the team chooses not to build them.

Everything below is conditional on the team approving. Each statement is written by a team member and handed in with an `Author:` line, as for earlier rounds. Schema: `schema.sql` at `5e71f0c`; there is no `ON DELETE CASCADE` anywhere, so children must be removed in order inside one transaction.

## D-SPACE: delete one space

**Dependents of SPACE** (all must be gone or the delete is refused): TIME_SLOT (→ RESERVATION → EVENT → EVENT_PARTICIPANT, COMMENT → IMAGE; SLOT_LOCK), USER_FAVORITE, PREFERENCE (default space, if any: set to none rather than delete the user's row).

**Rule options for the team (pick one):**
1. *Refuse unless unused:* succeed only if the space has no reservation of any status; otherwise answer 409 and suggest deactivate. Simplest, keeps history intact.
2. *Delete with history:* delete everything above. This destroys booking history and logs of other users' reservations; needs cancellation of CONFIRMED future reservations first (compare DEM-01) and removal of event images (N-04a/b, N-01 order).
Recommended: option 1.

**One transaction, in this order:** lock the space row (as A-08) → check for reservations (option 1) → delete SLOT_LOCK rows of its slots → delete USER_FAVORITE rows → clear PREFERENCE references → delete TIME_SLOT rows → delete the SPACE row → log an admin action (A-07). Rollback on any failure.

**Inputs:** space_id. **Outputs:** rows deleted per step; 0 rows at the space step = 404. Must not touch other spaces.
**Validate with:** admin deletes an unused space → gone from search, map, admin; deleting one with a reservation → 409 and nothing changed; two admins deleting the same space at once → one succeeds; favorites of other users are removed without error; CHECKSUM of unrelated tables unchanged.

## D-USER: remove an account

**Dependents of USER:** RESERVATION (history), SLOT_LOCK, EVENT (via reservation), EVENT_PARTICIPANT (their RSVPs and invitations), COMMENT and IMAGE (their uploads), USER_FAVORITE, PREFERENCE (weak entity), SYSTEM_LOG (actor).

**Options for the team (pick one):**
1. *Deactivate instead of delete (recommended).* Needs an approved schema change: an account-status attribute on USER (human-authored). A deactivated user cannot sign in, hold, book or comment; history stays. This is the "no account" behavior with no data loss and fits "never delete a user who has reservations".
2. *Delete only users with no reservations:* refuse otherwise (409). Then remove SLOT_LOCK, EVENT_PARTICIPANT, comments (and their images), favorites, preference, and decide what to do with SYSTEM_LOG rows (keep with a null or placeholder actor needs a schema decision; the column is probably NOT NULL).
3. *Full delete after demotion cleanup:* run DEM-01/DEM-02 (cancel outstanding bookings, release holds), then delete as in 2. Also needs a rule for completed bookings (they block deletion by design).

**Guards (any option):** an admin cannot remove themselves; the last ADMIN cannot be removed (lock both users with R-02 rev 2, lower `user_id` first, as in the M-ADM-2 rule); the session of the removed user must stop working on the next request (`Authz.currentUser` already reloads per request).
**Transaction order (option 2/3):** lock user (R-02 rev 2) → demotion cleanup (option 3) → delete locks, RSVPs, comment images, comments, favorites, preference → delete USER → log (A-07; the log row must survive and cannot reference the deleted user unless the schema allows it).
**Validate with:** a fresh user with no activity can be removed; a user with a reservation is refused (option 1/2) or fully cleaned (option 3); removed users cannot sign in; no orphan rows (counts per child table); the last admin and self-removal are refused; a booking racing the removal ends cancelled or refused, never CONFIRMED.

## Application work after the SQL exists (agent can do, once authorship is recorded)
Admin buttons with a confirmation dialog, 404/409 mapping, test cases for each validation above, FR28/FR31 catalog entries (new subfeatures FR28-g "delete space", FR31-i "deactivate or remove account") so the manifest counts them. No new functional requirement is created: these only complete FR-28 and FR-31 if the team reads them as including delete.
