# Requirements and roles

## Roles

| Role | Can |
|---|---|
| Guest | search and view spaces, availability, the map and public events and discussions |
| General user | the above, plus account and preferences, favorites, RSVP and comments |
| Reservation user | the above, plus hold, confirm, move and cancel reservations, run an event on a reservation, upload images. Needs a verified e-mail and two-factor sign-in; a paid reservation also needs a billing address and payment placeholder |
| Administrator | manage users, roles, cities, facilities, spaces, slots, reservations, events, comments and images; read the system log |

Paid access: access fee, reservability and reservation fee are independent. A reservation is paid when its fee is above 0. Payment is simulated; nothing is charged. A non-reservable space cannot have a reservation fee.

## Functional requirements

The team's proposal is the source of record. Each line lists the behavior the automated tests check.

| Requirement | Checked behavior |
|---|---|
| FR-01 Search and filter spaces | partial name match; city filter; type filter; availability/date filter; past date and bad date handled; entry-fee filter (D-18); booking filter: not bookable / free / paid (D-18) |
| FR-02 View space details | details modal: type, category, fees, facility; fee details: access fee, reservability, reservation fee, description (D-18) |
| FR-03 View availability by time slot | only future slots listed; closed/occupied slots not reservable; walk-in spaces show no booking times (D-18) |
| FR-04 View public events | exactly the public events listed |
| FR-05 Access and reservation categories | access labels; walk-in: no booking UI; walk-in: booking API refuses; paid walk-in (W2) refuses booking (D-18 rev); free reservable spaces (R1, R2) book without billing (D-18 rev); paid reservation (R3, R4) shows the fee and needs billing (D-18 rev) |
| FR-06 Interactive map | pins link to availability; city select incl. empty city; Fremont marker; event links to public events; map fee filters (D-18) |
| FR-07 Guest restrictions | private event 404 for guests; no e-mails/ids to guests; no RSVP/comment controls for guests; signed-in stranger gets 404; member pages require sign-in; private-event images hidden from outsiders (H-14) |
| FR-08 Register with e-mail verification | new accounts start GENERAL_USER; duplicate e-mail and bad phone refused |
| FR-09 Sign in and sign out | legacy auth routes disabled; session id renewed at sign-in; sign-out ends session; off-site next rejected; same-site next kept; contexts independent |
| FR-10 Two-factor upgrade | upgrade with phone code; wrong code / other phone refused; 2FA asked at later sign-in |
| FR-11 Manage account | profile shows role and 2FA; phone change after registration |
| FR-12 Preferences | preferences persist; invalid preferences refused |
| FR-13 Favorites | add, list, remove; no duplicates; no cross-account change |
| FR-14 RSVP | RSVP to public event; RSVP transitions; private RSVP needs invitation |
| FR-15 Comments | post comment; length limit; comments always enabled (hosts cannot disable) |
| FR-16 Delete own comment | delete own comment; others' comment refused |
| FR-17 General users cannot reserve | signed-out booking refused; general user refused on both routes; no booking UI for general users |
| FR-18 Reservation eligibility | seeded ineligible users refused; missing billing refused, then allowed; billing required only for paid reservations; access fee alone never asks for it (D-18 rev) |
| FR-19 Billing and payment placeholder | billing validation; setup form then reserve |
| FR-20 Temporary slot hold | hold a slot; past and closed slots refused |
| FR-21 No double booking | held slot refused to others; race: exactly one wins |
| FR-22 Confirm reservation | confirm and persist; someone else's lock refused; confirm shows the booking fee and charges nothing (D-18); re-holding one's own live hold is refused and the original hold still confirms (R-08a path; M-HOLD-2 window shown in REMEDIATION_R5 §3) |
| FR-23 Reservation history | history lists own reservations |
| FR-24 Move own reservation | move with space/date/time picker; others' reservation refused; started reservation cannot move |
| FR-25 Cancel reservation | cancel removes event, comments, RSVPs and frees slot; cancel warning dialog; cancel with event images; intruder cannot cancel |
| FR-26 One event per reservation | create public/private event; one event per reservation; edit visibility; invite by exact e-mail; invite errors: duplicate, self, unknown; invitee sees and RSVPs |
| FR-27 Event and comment images | endpoint gated: sign-in, reservation role, host/author only; unknown event 404; upload, list, retrieve, delete; file validation; concurrent first uploads respect the cap (N-05) |
| FR-28 Admin: cities, facilities, spaces | facility and space create persist; city management; deactivated space hidden; edit space fee attributes (D-18); facility edit, deactivate, reactivate (H-16); space reactivate (H-17) |
| FR-29 Admin: time slots | slot create validation and overlap; RESERVED not writable by admin; admin changes slot status; concurrent overlapping slot creates: exactly one succeeds (A-08) |
| FR-30 Admin: reservations | admin cancel frees slot; admin moves another user's reservation |
| FR-31 Admin: users and roles | role change takes effect; self-demotion refused; non-admins refused; demotion preserves CONFIRMED reservations (D-17 rev); demotion neither releases nor extends holds; they expire normally (D-17 rev); demoted user cannot confirm a hold; regained eligibility before expiry can (D-17 rev); restoring the role restores access to preserved reservations (D-17 rev); demotion and a concurrent confirm serialize on the user row (R-02 rev 2); two admins demoting each other concurrently: one admin always remains (M-ADM-2) |
| FR-32 Admin: moderation and logs | admin deletes comment; stored script never runs; log viewer; bookings and admin changes logged; admin deletes an event; the reservation survives (H-18) |

## Administrator capabilities

| Area | View | Create | Edit | Deactivate / remove | Limit |
|---|---|---|---|---|---|
| Accounts | yes | self-registration | email, phone | deactivate, reactivate | no password access; no permanent deletion (D-20) |
| Roles | yes | | yes | revoke | |
| Cities | yes | yes | yes | yes | |
| Facilities | yes | yes | yes | yes | |
| Spaces, access and fees | yes | yes | all columns | deactivate, reactivate | |
| Availability and slots | yes | yes | status | CLOSED | slots are not retimed or deleted (D-9) |
| Reservations | yes | own bookings | move any | cancel | no booking on another user's behalf (D-8) |
| Events | yes | own | yes | delete | |
| Comments | yes | own | yes | delete | |
| Images | on event pages | | | remove | |
| System log | yes, filtered | automatic | never | never | |

## Comment and image moderation

| Action | Who can |
|---|---|
| Delete a comment | its author; an administrator |
| Edit a comment | an administrator |
| Attach an image to a comment | its author, with a reservation or administrator account, after posting |
| Remove an image | its uploader; the event's host; an administrator |

An event's host can remove any image on their event, including images on other people's comments, but cannot delete those comments.

## Out of scope

- Users editing their own comments.
- Attaching an image while writing a comment (it is added after posting).
- Hosts deleting other people's comments.
