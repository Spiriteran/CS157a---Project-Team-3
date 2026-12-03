# Rehearsal runbook (checkpoint `74c71ab` + clean seed)

The data below was read from the restored database through the app's guest endpoints on 2026-12-03.
Restore before every rehearsal (`RESTORE_PROCEDURE.md`): each demo run books and creates data.

**Hard deadline: every seed slot is between 2026-12-09 and 2026-12-11.** Rehearse and demo on or before
2026-12-09 08:00, or have the admin add slots first (step 9).

## Demo accounts (seed)

Passwords are the seed fixture values. They are not repeated here; see `SEED` in `e2e/conftest.py`, and `INELIGIBLE_SEED` in `e2e/test_restored.py` for user3 and user6. They are demo-only and must not be used anywhere else.

| Account | Role | Notes for the demo |
|---|---|---|
| user1@example.com | GENERAL_USER | 2FA on, so sign-in shows the simulated code. Can RSVP and comment; cannot book |
| user5@example.com | GENERAL_USER | second general user (comments, RSVP, privacy contrast) |
| user2@example.com | RESERVATION_USER | billing on file; **main booking account** |
| manager1@example.com | RESERVATION_USER | billing + 2FA; second booker (race, intruder) |
| user3@example.com / user6@example.com | RESERVATION_USER | **no billing**, so they are refused with an explanation (eligibility demo) |
| admin1@example.com | ADMIN | admin console, roles, slots, moderation |
| user4, organizer1 (GENERAL), mod1 (ADMIN) | — | unused in the script |

A newly registered account (any `@example.test` address, U.S. phone `408-555-01xx`) shows registration, the simulated e-mail code, and the upgrade with the simulated SMS code.

## Spaces and future slots

| Space (id) | City | Mode | Future slots (seed) |
|---|---|---|---|
| Indoor Court A (1) | San Jose | RESERVATION_ONLY $15 | **#2 Dec 9 09:00 open**, #13 Dec 11 14:00 open, #1 Dec 9 08:00 occupied, #12 Dec 10 12:00 CLOSED |
| Fremont Court 1 (11) | Fremont | RESERVATION_ONLY $12 | **#14 Dec 9 10:00 open**, #15 Dec 10 10:00 open |
| Tennis Court 1 (5) | Santa Clara | RESERVATION_ONLY $10 | #5 Dec 10 15:00 open |
| Lap Pool Lane 1 (10) | Milpitas | PAY_TO_PLAY $5 | #10 Dec 11 06:00 open; **avoid it: policy Q-2 is undecided** |
| Indoor Court B (2), Field 1 (3), Multi-purpose Room (6), Baseball Diamond A (9) | various | RESERVATION_ONLY | one occupied slot each |
| Field 2 (4), Pickleball 1 (8), Volleyball Sand 1 (7), Vasona Field 1 (12) | various | OPEN_PLAY (free) | no booking UI: "drop in" note |

**Budget:** 5 bookable non-PAY_TO_PLAY slots (#2, #13, #14, #15, #5). The script below uses #2, #13 and #14. The move frees #2 and the cancel frees #13; #14 stays booked by whoever wins the race.

Public events: Morning 5v5 Basketball (Court A, Dec 9), Youth Soccer Scrimmage (Court B, Dec 9), Little League Match (Diamond A, Dec 11), Pickleball Tournament (Pickleball 1, Dec 11).

## Script: each step is verified by the full regression on build `473da7ea…`

| # | Who | Workflow | FR | Verified by |
|---|---|---|---|---|
| 1 | guest | Explore: search "court", city/type filters, open details, map (pick Fremont, pin, popup link), public events, discussions with names and no e-mails; member pages send guests to sign in | 01–07 | readonly suite; screenshots 01–05 |
| 2 | new user | Register, then the e-mail code, then sign in. Role is GENERAL even with the reservation box ticked | 08–09 | J01, test_register_* |
| 3 | new user | Profile → upgrade: phone + SMS code, then billing. The next sign-in asks for 2FA | 10, 11, 19 | J02, test_upgrade_* |
| 4 | user1 | Availability on Court A shows the upgrade note and no Reserve buttons; RSVP and comment on Morning 5v5; delete own comment | 14–17 | test_general_user_cannot…, test_rsvp_comment… |
| 5 | user3 | Reserve → refused, with the missing items listed and the setup form shown | 18 | test_seed_ineligible_user_refused |
| 6 | user2 | Court A **#2**: hold, then confirm; it appears in Reservations | 20, 22, 23 | test_hold_confirm_and_list; screenshot 07 |
| 7 | user2 | Edit #2 → move to **#13** (space/date/time picker); #2 reopens | 24 | test_edit_reservation… |
| 8 | user2 + manager1 | Both try Fremont **#14**: one wins, the other is told it's taken | 21 | J03 |
| 9 | user2 | My events: create a PRIVATE event on the reservation, invite user5 by exact e-mail; user5 sees and RSVPs; manager1 gets 404 | 07, 26 | test_private_event_invite_flow |
| 10 | user2 | Cancel → warning dialog → event, RSVPs and comments gone, slot reopens | 25 | test_cancel_deletes_event… |
| 11 | admin1 | Admin: add a facility and space, add a future slot (overlap refused), close a slot, cancel a reservation, change a user's role (self-demotion refused), delete a comment | 28–32 | test_admin_*, J08, J09, J11, J12 |

**Do not demo (blocked):**

| Feature | FR | Blocked by |
|---|---|---|
| Image upload / list / delete | FR-27 | H-14 (file validation does work) |
| Cancel with images | FR-25c | H-1 |
| Phone change | FR-11b | H-4 |
| City management | FR-28b | H-15 |
| Log viewer | FR-32c/d | H-19 |
| PAY_TO_PLAY booking | — | decision Q-2 |
| Moving a started reservation | FR-24c | no seed case |

Say so plainly if asked: these wait on human-written SQL or a team decision.

**Compliance caveat for the audience:** the workflows run on SQL classified as agent-generated or of unestablished authorship. A passing test is not evidence that the SQL complies (`SQL_REMEDIATION_QUEUE.md`).
