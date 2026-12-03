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
