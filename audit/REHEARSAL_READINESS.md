# Rehearsal readiness — Dec 3

**Demo build:** `9fd82be` on http://localhost:8080/spaces-navigator/ (Tomcat 11, dev DB). Restart with `~/cs157a-tomcat-dev/run.sh stop` then `start`.

## Safe to demo (verified on this build)
- Explore: search by partial name, city, type, date and "has open slots".
- Map: San Jose pins, popups linking to availability and public events, the empty-city message.
- Space details modal; availability page with past slots hidden; the OPEN_PLAY walk-up note.
- Events page as a guest: only public events, attendee display names without e-mails, no RSVP or comment controls.
- Security talking points: old sign-in route returns 410; private event ids return 404 to guests; off-site `next=` is rejected.

## Demo with care (implemented, not yet tested end to end)
Run each through once by hand before the rehearsal. They write to the dev DB, so take a fresh backup first (see below).
- **Register → upgrade:** use a real-format number such as 408-555-0123. Seeded phones cannot upgrade (B-18).
- **Booking:** use `user2@example.com` or `manager1@example.com`. `user3` and `user6` lack billing.
- **Reservation edit** with the picker; **cancel** with the warning dialog. Cancel only events that have **no event images**, otherwise it is refused (H-1). Seeded events 1, 2, 5 and 6 have event-level images, so cancelling their reservations is refused; book a fresh slot and create a new event to demo cancellation.
- **Private event** plus an invitation by e-mail; invitee RSVP.
- **Admin:** users and roles panel, add slot, add facility with coordinates.

## Exclude from the demo
- **Image upload** (FR-27): answers "waiting on database statements (H-14)". Do not show.
- **City management, facility edit and deactivate, space reactivate, log viewer, admin event delete**: not built (H-15..H-19).
- **Phone change** on Profile (H-4).
- **Comments enable/disable** (Q-8).

Invitations were attempted and built; images were attempted and stopped at the SQL boundary. Both are flagged as required in this file.

## Before the rehearsal: who does what
1. **H-21 (team):** review the agent-written SQL in `a9c5cdc`, `2edff67`, `b9a5ae1` and `d87a824`, and record the reviewer. This is a grading risk regardless of the demo.
2. **H-13 (Bradley):** create the test DB and restricted user, then run `python3 -m pytest e2e` with `E2E_DB_*` set, to turn the 37 BLOCKED_ENVIRONMENT cases into real results.
3. **Decide Q-2** (PAY_TO_PLAY) and **Q-6** (admin booking) so the demo script doesn't hit an open question.
4. Back up the dev DB again before any hands-on demo run. Restoring a backup changes shared data, so do it only with the team's agreement.

## Update 2026-12-02 (verification gate): build-specific

Verified on WAR sha256 `473da7ea11cc…` (b6f18f4 plus the working-tree changes in this commit). The deployment reported `city_recreation` as `root@localhost`, fail-closed.
Full run: **98 passed, 0 failed, 8 blocked** (6 BLOCKED_SQL, 1 BLOCKED_DECISION, 1 BLOCKED_ENVIRONMENT).
Result file: `e2e/results/runs/20261202_234455_b6f18f4_473da7ea11cc.json`. Screenshots: `audit/screenshots/01..10`.

**Rehearsal-ready (every subfeature PASS):** FR-01..10, 12..23, 26, 29, 30, 31.

**Demo with a caveat (PARTIAL):**

| FR | Caveat |
|---|---|
| FR-11 | Phone change is blocked by H-4 |
| FR-24 | Moving a started reservation is untestable on this DB |
| FR-25 | Cancelling with images is blocked by H-1 |
| FR-27 | Upload, list and delete are blocked by H-14; file validation passes |
| FR-28 | City management is blocked by H-15 |
| FR-32 | The log viewer and log contents are blocked by H-19 |

**Before a demo:** restore the clean baseline, the dump taken before the first data-changing test run, following `audit/handoff/RESTORE_PROCEDURE.md`. The later "pre-devrun" dump is **not** clean: it already holds test rows. Restored and accepted on 2026-12-03 together with `74c71ab` as the rehearsal checkpoint; runbook in `audit/handoff/REHEARSAL_RUNBOOK.md`.

**Compliance:** all of the above runs on SQL that is classified GENERATED or UNESTABLISHED (`audit/sql_provenance.json`). Passing tests does not make that SQL compliant; see `SQL_REMEDIATION_QUEUE.md`.
