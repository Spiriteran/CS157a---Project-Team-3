# Test manifest

Generated from `e2e/results/runs/20261203_203130_e957d30_e61c09984f25.json` (2026-12-03T20:40:54) by `audit/tools/make_test_manifest.py`.

* Build: git `e957d30` + uncommitted src changes, WAR sha256 `e61c09984f256e8b56854a499b8b8d3dac1b180af7ddbdcc04943f8337556f8b`
* Selection: `-m full` .
* Deployment: http://localhost:8083/spaces-navigator/; effective database reported by `/api/health/db`: `city_recreation_remed` as `<redacted>` (fail-closed: True)
* Data-changing tests ran against the owner's dev DB (opt-in, approved in chat): True; backup `<private>/remed_baseline.sql` sha256 `bb4af070b51ceeca5063f81cec81b8c43a4a95b5fc07b9431904579d38209707`

Rule: an FR is PASS only when every subfeature passed. XFAIL, BLOCKED_* and NOT_RUN never count as passes.

## Requirements

| FR | Status | Subfeatures |
|---|---|---|
| FR01 | **PARTIAL** | a PASS, b PASS, c PASS, d PASS, e PASS, f BLOCKED_SQL, g BLOCKED_SQL |
| FR02 | **PARTIAL** | a PASS, b BLOCKED_SQL |
| FR03 | **PARTIAL** | a PASS, b PASS, c BLOCKED_SQL |
| FR04 | **PASS** | a PASS |
| FR05 | **PARTIAL** | a PASS, b PASS, c PASS, d BLOCKED_SQL, e BLOCKED_SQL, f BLOCKED_SQL |
| FR06 | **PARTIAL** | a PASS, b PASS, c PASS, d PASS, e BLOCKED_SQL |
| FR07 | **PASS** | a PASS, b PASS, c PASS, d PASS, e PASS, f PASS |
| FR08 | **PASS** | a PASS, b PASS |
| FR09 | **PASS** | a PASS, b PASS, c PASS, d PASS, e PASS, f PASS |
| FR10 | **PASS** | a PASS, b PASS, c PASS |
| FR11 | **PASS** | a PASS, b PASS |
| FR12 | **PASS** | a PASS, b PASS |
| FR13 | **PASS** | a PASS, b PASS, c PASS |
| FR14 | **PASS** | a PASS, b PASS, c PASS |
| FR15 | **PASS** | a PASS, b PASS, c PASS |
| FR16 | **PASS** | a PASS, b PASS |
| FR17 | **PASS** | a PASS, b PASS, c PASS |
| FR18 | **PARTIAL** | a PASS, b PASS, c BLOCKED_SQL |
| FR19 | **PASS** | a PASS, b PASS |
| FR20 | **PASS** | a PASS, b PASS |
| FR21 | **PASS** | a PASS, b PASS |
| FR22 | **PARTIAL** | a PASS, b PASS, c BLOCKED_SQL, d PASS |
| FR23 | **PASS** | a PASS |
| FR24 | **PASS** | a PASS, b PASS, c PASS |
| FR25 | **PASS** | a PASS, b PASS, c PASS, d PASS |
| FR26 | **PASS** | a PASS, b PASS, c PASS, d PASS, e PASS, f PASS |
| FR27 | **PASS** | a PASS, b PASS, c PASS, d PASS |
| FR28 | **PARTIAL** | a PASS, b PASS, c PASS, d BLOCKED_SQL, e PASS, f PASS |
| FR29 | **PASS** | a PASS, b PASS, c PASS, d PASS |
| FR30 | **PASS** | a PASS |
| FR31 | **PASS** | a PASS, b PASS, c PASS, d PASS, e PASS, f PASS, g PASS, h PASS, i PASS |
| FR32 | **PASS** | a PASS, b PASS, c PASS, d PASS, e PASS |

FR totals: PARTIAL 8, PASS 24

## Subfeatures

| Subfeature | What | Status | Tests |
|---|---|---|---|
| FR01-a | partial name match | PASS | 1 |
| FR01-b | city filter | PASS | 1 |
| FR01-c | type filter | PASS | 1 |
| FR01-d | availability/date filter | PASS | 1 |
| FR01-e | past date and bad date handled | PASS | 1 |
| FR01-f | entry-fee filter (D-18) | BLOCKED_SQL | 1 |
| FR01-g | booking filter: not bookable / free / paid (D-18) | BLOCKED_SQL | 1 |
| FR02-a | details modal: type, access, price, facility | PASS | 1 |
| FR02-b | fee details: entry fee, booking mode and fee, notes, info link (D-18) | BLOCKED_SQL | 1 |
| FR03-a | only future slots listed | PASS | 1 |
| FR03-b | closed/occupied slots not reservable | PASS | 1 |
| FR03-c | walk-in spaces show no booking times (D-18) | BLOCKED_SQL | 10 |
| FR04-a | exactly the public events listed | PASS | 1 |
| FR05-a | access-mode labels | PASS | 2 |
| FR05-b | OPEN_PLAY: no booking UI | PASS | 1 |
| FR05-c | OPEN_PLAY: booking API refuses | PASS | 1 |
| FR05-d | paid walk-in (W2) refuses booking (D-18 rev) | BLOCKED_SQL | 10 |
| FR05-e | free reservable spaces (R1, R2) book without billing (D-18 rev) | BLOCKED_SQL | 10 |
| FR05-f | paid reservation (R3, R4) shows the fee and needs billing (D-18 rev) | BLOCKED_SQL | 10 |
| FR06-a | pins link to availability | PASS | 1 |
| FR06-b | city select incl. empty city | PASS | 1 |
| FR06-c | Fremont marker | PASS | 1 |
| FR06-d | event links to public events | PASS | 1 |
| FR06-e | map fee filters (D-18) | BLOCKED_SQL | 1 |
| FR07-a | private event 404 for guests | PASS | 1 |
| FR07-b | no e-mails/ids to guests | PASS | 2 |
| FR07-c | no RSVP/comment controls for guests | PASS | 1 |
| FR07-d | signed-in stranger gets 404 | PASS | 1 |
| FR07-e | member pages require sign-in | PASS | 4 |
| FR07-f | private-event images hidden from outsiders (H-14) | PASS | 1 |
| FR08-a | new accounts start GENERAL_USER | PASS | 1 |
| FR08-b | duplicate e-mail and bad phone refused | PASS | 1 |
| FR09-a | legacy auth routes disabled | PASS | 2 |
| FR09-b | session id renewed at sign-in | PASS | 1 |
| FR09-c | sign-out ends session | PASS | 1 |
| FR09-d | off-site next rejected | PASS | 1 |
| FR09-e | same-site next kept | PASS | 1 |
| FR09-f | contexts independent | PASS | 1 |
| FR10-a | upgrade with phone code | PASS | 1 |
| FR10-b | wrong code / other phone refused | PASS | 1 |
| FR10-c | 2FA asked at later sign-in | PASS | 1 |
| FR11-a | profile shows role and 2FA | PASS | 1 |
| FR11-b | phone change after registration | PASS | 1 |
| FR12-a | preferences persist | PASS | 2 |
| FR12-b | invalid preferences refused | PASS | 1 |
| FR13-a | add, list, remove | PASS | 7 |
| FR13-b | no duplicates | PASS | 1 |
| FR13-c | no cross-account change | PASS | 1 |
| FR14-a | RSVP to public event | PASS | 1 |
| FR14-b | RSVP transitions | PASS | 1 |
| FR14-c | private RSVP needs invitation | PASS | 1 |
| FR15-a | post comment | PASS | 1 |
| FR15-b | length limit | PASS | 1 |
| FR15-c | comments always enabled (hosts cannot disable) | PASS | 1 |
| FR16-a | delete own comment | PASS | 1 |
| FR16-b | others' comment refused | PASS | 1 |
| FR17-a | signed-out booking refused | PASS | 7 |
| FR17-b | general user refused on both routes | PASS | 2 |
| FR17-c | no booking UI for general users | PASS | 2 |
| FR18-a | seeded ineligible users refused | PASS | 2 |
| FR18-b | missing billing refused, then allowed | PASS | 1 |
| FR18-c | billing required only for paid reservations; access fee alone never asks for it (D-18 rev) | BLOCKED_SQL | 1 |
| FR19-a | billing validation | PASS | 1 |
| FR19-b | setup form then reserve | PASS | 1 |
| FR20-a | hold a slot | PASS | 2 |
| FR20-b | past and closed slots refused | PASS | 1 |
| FR21-a | held slot refused to others | PASS | 1 |
| FR21-b | race: exactly one wins | PASS | 1 |
| FR22-a | confirm and persist | PASS | 2 |
| FR22-b | someone else's lock refused | PASS | 1 |
| FR22-c | confirm shows the booking fee and charges nothing (D-18) | BLOCKED_SQL | 1 |
| FR22-d | re-holding one's own live hold is refused and the original hold still confirms (R-08a path; M-HOLD-2 window shown in REMEDIATION_R5 §3) | PASS | 1 |
| FR23-a | history lists own reservations | PASS | 2 |
| FR24-a | move with space/date/time picker | PASS | 1 |
| FR24-b | others' reservation refused | PASS | 1 |
| FR24-c | started reservation cannot move | PASS | 1 |
| FR25-a | cancel removes event, comments, RSVPs and frees slot | PASS | 1 |
| FR25-b | cancel warning dialog | PASS | 1 |
| FR25-c | cancel with event images | PASS | 1 |
| FR25-d | intruder cannot cancel | PASS | 1 |
| FR26-a | create public/private event | PASS | 2 |
| FR26-b | one event per reservation | PASS | 1 |
| FR26-c | edit visibility | PASS | 2 |
| FR26-d | invite by exact e-mail | PASS | 1 |
| FR26-e | invite errors: duplicate, self, unknown | PASS | 1 |
| FR26-f | invitee sees and RSVPs | PASS | 1 |
| FR27-a | endpoint gated: sign-in, reservation role, host/author only; unknown event 404 | PASS | 2 |
| FR27-b | upload, list, retrieve, delete | PASS | 2 |
| FR27-c | file validation | PASS | 2 |
| FR27-d | concurrent first uploads respect the cap (N-05) | PASS | 1 |
| FR28-a | facility and space create persist | PASS | 1 |
| FR28-b | city management | PASS | 1 |
| FR28-c | deactivated space hidden | PASS | 1 |
| FR28-d | edit space fee attributes (D-18) | BLOCKED_SQL | 1 |
| FR28-e | facility edit, deactivate, reactivate (H-16) | PASS | 1 |
| FR28-f | space reactivate (H-17) | PASS | 1 |
| FR29-a | slot create validation and overlap | PASS | 1 |
| FR29-b | RESERVED not writable by admin | PASS | 1 |
| FR29-c | admin changes slot status | PASS | 1 |
| FR29-d | concurrent overlapping slot creates: exactly one succeeds (A-08) | PASS | 1 |
| FR30-a | admin cancel frees slot | PASS | 1 |
| FR31-a | role change takes effect | PASS | 1 |
| FR31-b | self-demotion refused | PASS | 1 |
| FR31-c | non-admins refused | PASS | 9 |
| FR31-d | demotion preserves CONFIRMED reservations (D-17 rev) | PASS | 1 |
| FR31-e | demotion neither releases nor extends holds; they expire normally (D-17 rev) | PASS | 1 |
| FR31-f | demoted user cannot confirm a hold; regained eligibility before expiry can (D-17 rev) | PASS | 1 |
| FR31-g | restoring the role restores access to preserved reservations (D-17 rev) | PASS | 1 |
| FR31-h | demotion and a concurrent confirm serialize on the user row (R-02 rev 2) | PASS | 1 |
| FR31-i | two admins demoting each other concurrently: one admin always remains (M-ADM-2) | PASS | 1 |
| FR32-a | admin deletes comment | PASS | 1 |
| FR32-b | stored script never runs | PASS | 3 |
| FR32-c | log viewer | PASS | 1 |
| FR32-d | bookings and admin changes logged | PASS | 1 |
| FR32-e | admin deletes an event; the reservation survives (H-18) | PASS | 1 |

Subfeatures with no test in this run: none

## Every case (149: BLOCKED_DECISION 1, BLOCKED_SQL 15, NOT_RUN 2, PASS 131)

| Test | Subfeatures | Kind | Status | Case |
|---|---|---|---|---|
| `test_admin_r4.py::test_admin_city_management` | FR28-b | isolated | PASS | Create a city, rename it, deactivate and reactivate it; invalid input and non-admins are refused. |
| `test_admin_r4.py::test_admin_facility_edit_and_reactivate` | FR28-e | isolated | PASS | Edit a facility's name and address; deactivate it (its spaces leave guest search); reactivate it. |
| `test_admin_r4.py::test_admin_space_reactivate` | FR28-f | isolated | PASS | Deactivate a space (it leaves guest search) and reactivate it (it is back). |
| `test_admin_r4.py::test_log_viewer` | FR32-c FR32-d | isolated | PASS | Admin changes are logged and visible in the log viewer; prefix, user and limit filters work; |
| `test_admin_r4.py::test_admin_deletes_event_reservation_survives` | FR32-e | isolated | PASS | Admin deletes a seed event that has images and RSVPs from the console; it leaves the events page, |
| `test_admin_r4.py::test_concurrent_overlapping_slot_creates` | FR29-d | isolated | PASS | M-SLOT-1 (team SQL A-08): two simultaneous overlapping creates on one space give exactly one 201 |
| `test_aggregation.py::test_subfeature_needs_a_test_and_every_test_passing` | - | readonly | PASS |  |
| `test_aggregation.py::test_fr_passes_only_when_every_subfeature_passes` | - | readonly | PASS |  |
| `test_aggregation.py::test_no_non_pass_status_counts_as_pass[XFAIL]` | - | readonly | PASS |  |
| `test_aggregation.py::test_no_non_pass_status_counts_as_pass[BLOCKED_SQL]` | - | readonly | PASS |  |
| `test_aggregation.py::test_no_non_pass_status_counts_as_pass[BLOCKED_DECISION]` | - | readonly | PASS |  |
| `test_aggregation.py::test_no_non_pass_status_counts_as_pass[BLOCKED_ENVIRONMENT]` | - | readonly | PASS |  |
| `test_aggregation.py::test_no_non_pass_status_counts_as_pass[NOT_RUN]` | - | readonly | PASS |  |
| `test_aggregation.py::test_manifest_tool_counts_untested_subfeature_as_not_run` | - | readonly | PASS |  |
| `test_aggregation.py::test_catalog_ids_are_unique_and_well_formed` | - | readonly | PASS |  |
| `test_d17_concurrency.py::test_demotion_preserves_reservation_and_hold_and_restore_restores_access` | FR31-d FR31-e FR31-f FR31-g | isolated | PASS |  |
| `test_d17_concurrency.py::test_rehold_refused_and_original_hold_confirms` | FR22-d | isolated | PASS | The space check (B-04) hides held slots, so a second hold on one's own live hold is refused and the |
| `test_d17_concurrency.py::test_demotion_and_confirm_race_is_consistent` | FR31-h | isolated | PASS | Confirm and demotion at the same moment: either the confirm wins and the reservation is kept, |
| `test_d17_concurrency.py::test_two_admins_demoting_each_other_leave_one_admin` | FR31-i | isolated | PASS | M-ADM-2: two admins demote each other at the same moment; the lock order on the USER rows means |
| `test_favorites.py::test_guest_has_no_favorite_button_and_api_refuses` | - | isolated | PASS |  |
| `test_favorites.py::test_signed_in_user_can_favorite_and_unfavorite[general]` | FR13-a | isolated | PASS |  |
| `test_favorites.py::test_signed_in_user_can_favorite_and_unfavorite[general2]` | FR13-a | isolated | PASS |  |
| `test_favorites.py::test_signed_in_user_can_favorite_and_unfavorite[reserver]` | FR13-a | isolated | PASS |  |
| `test_favorites.py::test_signed_in_user_can_favorite_and_unfavorite[reserver2]` | FR13-a | isolated | PASS |  |
| `test_favorites.py::test_signed_in_user_can_favorite_and_unfavorite[admin]` | FR13-a | isolated | PASS |  |
| `test_favorites.py::test_pages_and_scripts_are_revalidated` | - | isolated | PASS | Redeploys must reach the browser: no stale explore.html / auth.js from the heuristic cache. |
| `test_favorites.py::test_favorites_page_is_server_rendered_and_removes_by_form` | FR13-a | isolated | PASS | favorites.html is rendered by FavoritesPageServlet (JSP): the list comes with the page, and |
| `test_images.py::test_image_endpoint_gating` | FR27-a | isolated | PASS | Guests and general users cannot upload; a reservation user cannot add to someone else's event; |
| `test_images.py::test_upload_list_retrieve_delete_through_the_page` | FR27-b | isolated | PASS | Host adds an image on the Events page; it is listed, served as image/png, survives a reload, |
| `test_images.py::test_comment_image_by_author_only_and_delete_rights` | FR27-b | isolated | PASS | A comment's author attaches an image to their comment; another user cannot remove it; the host can. |
| `test_images.py::test_concurrent_first_uploads_respect_the_event_cap` | FR27-d | isolated | PASS | Eight simultaneous uploads to an event with no images: exactly 5 stored (N-05a serializes on the |
| `test_images.py::test_private_event_images_hidden_from_outsiders` | FR07-f | isolated | PASS |  |
| `test_images.py::test_upload_refuses_non_images_and_leaves_no_row` | FR27-c | isolated | PASS | A renamed text file and a truncated PNG are refused (415) and no IMAGE row appears. |
| `test_isolated.py::test_register_starts_general_even_when_reservation_wanted` | FR08-a | isolated smoke | PASS | New accounts are GENERAL_USER, including when the reservation box is ticked. |
| `test_isolated.py::test_register_rejects_duplicate_and_bad_phone` | FR08-b | isolated | PASS | Duplicate e-mail is refused (409); a non-U.S. phone is refused (400); neither signs in. |
| `test_isolated.py::test_sign_in_renews_session_and_sign_out_ends_it` | FR09-b FR09-c | isolated | PASS | Session id changes at sign-in; after sign-out /me is anonymous. |
| `test_isolated.py::test_login_rejects_offsite_next` | FR09-d | isolated | PASS | login.html?next=https://evil.example stays on this site after sign-in. |
| `test_isolated.py::test_upgrade_to_reservation_user_persists_and_requires_2fa` | FR10-a FR10-c FR11-a | isolated | PASS | Phone + code upgrade sets RESERVATION_USER and 2FA; a later sign-in asks for the 2FA code. |
| `test_isolated.py::test_upgrade_rejects_wrong_code_and_other_phone` | FR10-b | isolated | PASS | Wrong code and a phone that is not on file are refused; role stays GENERAL_USER. |
| `test_isolated.py::test_phone_change_after_registration` | FR11-b | isolated | PASS | Change the phone on the profile: code goes to the new number; wrong code, a non-U.S. number and |
| `test_isolated.py::test_billing_validation` | FR19-a | isolated | PASS | Billing needs 5-255 characters and a stub like VISA-4242; full card numbers are refused. |
| `test_isolated.py::test_preferences_save_validate_and_persist` | FR12-a FR12-b | isolated | PASS | Saved preferences survive a reload; out-of-range radius and unknown values are refused. |
| `test_isolated.py::test_favorites_add_view_remove_no_duplicates` | FR13-a FR13-b FR13-c | isolated | PASS | Favorite from Explore, see it on Favorites, adding again adds nothing, then remove it. |
| `test_isolated.py::test_general_user_cannot_hold_or_book` | FR17-b FR17-c | isolated | PASS | A general user gets 403 from both booking routes and no Reserve buttons. |
| `test_isolated.py::test_hold_confirm_and_list` | FR20-a FR22-a FR23-a | isolated | PASS | Hold, confirm, and see the reservation in history after reload; slot leaves the open list. |
| `test_isolated.py::test_second_user_cannot_take_held_slot` | FR21-a FR22-b | isolated | PASS | While A holds a slot, B's hold and confirm are refused (409). |
| `test_isolated.py::test_open_play_space_cannot_be_booked` | FR05-c | isolated | PASS | Booking an OPEN_PLAY space is refused on both routes. |
| `test_isolated.py::test_pay_to_play_policy` | - | isolated | BLOCKED_DECISION | Whether PAY_TO_PLAY spaces are reservable is undecided. |
| `test_isolated.py::test_edit_reservation_by_space_date_time` | FR24-a | isolated | PASS | Move a reservation with the space/date/time picker; the old slot reopens. |
| `test_isolated.py::test_cannot_move_someone_elses_reservation` | FR24-b | isolated | PASS | Moving another user's reservation id answers 404. |
| `test_isolated.py::test_cancel_deletes_event_and_restores_slot` | FR25-a FR25-b | isolated | PASS | Cancelling (after the confirm dialog) frees the slot and removes the event, RSVPs and comments. |
| `test_isolated.py::test_cancel_with_event_images` | FR25-c | isolated | PASS | Cancelling a reservation whose event has images removes the event, its images, comments and |
| `test_isolated.py::test_private_event_invite_flow` | FR07-d FR14-c FR26-d FR26-e FR26-f | isolated | PASS | Host invites by exact e-mail; invitee sees it and RSVPs; a stranger gets 404. |
| `test_isolated.py::test_rsvp_comment_and_delete_own_only` | FR14-a FR15-a FR15-b FR16-a FR16-b | isolated | PASS | RSVP to a public event, comment, delete own comment; another user's delete is refused. |
| `test_isolated.py::test_admin_creates_facility_and_space_that_persist` | FR28-a | isolated | PASS | Admin creates a facility with coordinates and a space; both appear after reload. |
| `test_isolated.py::test_admin_slot_creation_validation_and_overlap` | FR29-a | isolated | PASS | Admin adds a future slot; past, reversed and overlapping slots are refused. |
| `test_isolated.py::test_admin_cancels_reservation` | FR30-a | isolated | PASS | Admin cancels a user's reservation; the user sees it cancelled. |
| `test_isolated.py::test_admin_role_change_refreshes_user_permissions` | FR31-a FR31-b | isolated | PASS | Admin promotes a user from the Users panel; the user's next request uses the new role. |
| `test_isolated.py::test_admin_moderates_comment` | FR32-a | isolated | PASS | Admin deletes another user's comment from the console. |
| `test_journeys.py::test_j01_guest_to_member` | - | isolated workflow | PASS | J01: guest searches, registers, favorites a found space and saves preferences. |
| `test_journeys.py::test_j02_upgrade_then_book` | - | isolated workflow | PASS | J02: register wanting reservations, upgrade with phone code, add billing, book, see it listed. |
| `test_journeys.py::test_j03_two_users_race_one_slot` | FR21-b | isolated workflow | PASS | J03: two reservation users try the same slot; exactly one reservation results. |
| `test_journeys.py::test_j04_public_event_community` | - | isolated workflow | PASS | J04: host publishes an event; member RSVPs and comments; guest sees counts but no e-mails. |
| `test_journeys.py::test_j05_private_event_with_invitation` | FR26-a | isolated workflow | PASS | J05: private event; invitee RSVPs and comments; stranger and guest see nothing. |
| `test_journeys.py::test_j06_cancel_reopens_slot_for_others` | - | isolated workflow | PASS | J06: host cancels; the invitee loses the event; another user books the freed slot. |
| `test_journeys.py::test_j07_move_then_old_slot_rebooked` | - | isolated workflow | PASS | J07: a reservation is moved; someone else books the slot it left. |
| `test_journeys.py::test_j08_admin_adds_space_user_books_it` | - | isolated workflow | PASS | J08: admin adds facility, space and slot; a reservation user finds it by search and books it. |
| `test_journeys.py::test_j09_promotion_takes_effect_without_relogin` | - | isolated workflow | PASS | J09: admin promotes a signed-in general user; their next page shows reservation features. |
| `test_journeys.py::test_j10_demotion_blocks_booking` | - | isolated workflow | PASS | J10: admin demotes a reservation user; their next booking attempt is refused. |
| `test_journeys.py::test_j11_admin_cancels_reservation_with_event` | - | isolated workflow | PASS | J11: admin cancels a reservation that has an event; the event is gone for everyone. |
| `test_journeys.py::test_j12_moderation` | - | isolated workflow | PASS | J12: member comments; admin removes it; the member no longer sees it after reload. |
| `test_journeys.py::test_j13_sessions_are_independent_and_end_on_sign_out` | FR09-f | isolated workflow | PASS | J13: the same account in two contexts; signing out in one leaves the other signed in. |
| `test_journeys.py::test_j14_open_play_walk_up` | - | isolated workflow | PASS | J14: from a map pin to an OPEN_PLAY space: walk-up note, no Reserve button, booking refused. |
| `test_pages_jsp.py::test_my_events_create_edit_invite_by_form` | FR26-a FR26-c | isolated | PASS |  |
| `test_pages_jsp.py::test_reservations_hold_confirm_move_cancel_by_form` | FR20-a FR22-a FR23-a | isolated | PASS |  |
| `test_pages_jsp.py::test_reservations_page_offers_general_user_no_booking_and_server_refuses` | FR17-b FR17-c | isolated | PASS | FR17-c on this page too: a general user sees an upgrade note and no Hold buttons (the old static page |
| `test_pages_jsp.py::test_profile_is_server_rendered_and_refuses_forged_forms` | FR12-a | isolated | PASS | profile.html is rendered by ProfilePageServlet: the account and saved preferences come with the page, |
| `test_pending.py::test_fee_filters` | FR01-f FR01-g FR06-e | readonly | BLOCKED_SQL | Entry-fee and booking filters on search and map (scenarios S1-S5). |
| `test_pending.py::test_fee_details` | FR02-b | readonly | BLOCKED_SQL | Details show entry fee, booking mode and fee, notes and the informational link. |
| `test_pending.py::test_bookability_from_booking_mode[free-none--]` | FR03-c FR05-d FR05-e FR05-f | readonly | BLOCKED_SQL | Each valid combination shows entry and booking independently; booking refused only for mode none. |
| `test_pending.py::test_bookability_from_booking_mode[paid-none--]` | FR03-c FR05-d FR05-e FR05-f | readonly | BLOCKED_SQL | Each valid combination shows entry and booking independently; booking refused only for mode none. |
| `test_pending.py::test_bookability_from_booking_mode[free-optional-free]` | FR03-c FR05-d FR05-e FR05-f | readonly | BLOCKED_SQL | Each valid combination shows entry and booking independently; booking refused only for mode none. |
| `test_pending.py::test_bookability_from_booking_mode[free-optional-paid]` | FR03-c FR05-d FR05-e FR05-f | readonly | BLOCKED_SQL | Each valid combination shows entry and booking independently; booking refused only for mode none. |
| `test_pending.py::test_bookability_from_booking_mode[free-required-free]` | FR03-c FR05-d FR05-e FR05-f | readonly | BLOCKED_SQL | Each valid combination shows entry and booking independently; booking refused only for mode none. |
| `test_pending.py::test_bookability_from_booking_mode[free-required-paid]` | FR03-c FR05-d FR05-e FR05-f | readonly | BLOCKED_SQL | Each valid combination shows entry and booking independently; booking refused only for mode none. |
| `test_pending.py::test_bookability_from_booking_mode[paid-optional-free]` | FR03-c FR05-d FR05-e FR05-f | readonly | BLOCKED_SQL | Each valid combination shows entry and booking independently; booking refused only for mode none. |
| `test_pending.py::test_bookability_from_booking_mode[paid-optional-paid]` | FR03-c FR05-d FR05-e FR05-f | readonly | BLOCKED_SQL | Each valid combination shows entry and booking independently; booking refused only for mode none. |
| `test_pending.py::test_bookability_from_booking_mode[paid-required-free]` | FR03-c FR05-d FR05-e FR05-f | readonly | BLOCKED_SQL | Each valid combination shows entry and booking independently; booking refused only for mode none. |
| `test_pending.py::test_bookability_from_booking_mode[paid-required-paid]` | FR03-c FR05-d FR05-e FR05-f | readonly | BLOCKED_SQL | Each valid combination shows entry and booking independently; booking refused only for mode none. |
| `test_pending.py::test_confirm_shows_mock_fee` | FR22-c | readonly | BLOCKED_SQL | Confirm step shows the booking fee and the saved card stub, and charges nothing. |
| `test_pending.py::test_admin_edits_fee_attributes` | FR28-d | readonly | BLOCKED_SQL | Admin sets entry fee, booking mode and booking fee with validation. |
| `test_pending.py::test_pages_navigate_without_json_api` | - | readonly | NOT_RUN | Every page works through server-rendered JSP and form posts; no page calls /api/* with fetch. |
| `test_pending.py::test_fresh_seed_meets_course_minimums` | - | readonly | NOT_RUN | A fresh load gives valid demo data: row counts per table, eligible owners, real image files, |
| `test_pending.py::test_billing_only_for_paid_reservations` | FR18-c | readonly | BLOCKED_SQL | D-18 rev: a free reservation (R1, R2) confirms without billing; a paid one (R3, R4) needs it; an access |
| `test_readonly.py::test_public_pages_load[home]` | - | readonly smoke | PASS | Public page renders without script errors. |
| `test_readonly.py::test_public_pages_load[explore]` | - | readonly smoke | PASS | Public page renders without script errors. |
| `test_readonly.py::test_public_pages_load[events]` | - | readonly smoke | PASS | Public page renders without script errors. |
| `test_readonly.py::test_public_pages_load[discussions]` | - | readonly smoke | PASS | Public page renders without script errors. |
| `test_readonly.py::test_public_pages_load[login]` | - | readonly smoke | PASS | Public page renders without script errors. |
| `test_readonly.py::test_public_pages_load[register]` | - | readonly smoke | PASS | Public page renders without script errors. |
| `test_readonly.py::test_public_pages_load[availability.html?space_id=1]` | - | readonly smoke | PASS | Public page renders without script errors. |
| `test_readonly.py::test_insecure_legacy_auth_routes_disabled[api/user/register]` | FR09-a | readonly smoke | PASS | The old plain sign-up/sign-in routes answer 410 and create nothing. |
| `test_readonly.py::test_insecure_legacy_auth_routes_disabled[api/user/login]` | FR09-a | readonly smoke | PASS | The old plain sign-up/sign-in routes answer 410 and create nothing. |
| `test_readonly.py::test_signed_out_requests_refused[post-api/booking]` | FR17-a FR31-c | readonly smoke | PASS | Protected endpoints refuse a guest (401/403) instead of acting. |
| `test_readonly.py::test_signed_out_requests_refused[post-api/reservations/lock]` | FR17-a FR31-c | readonly smoke | PASS | Protected endpoints refuse a guest (401/403) instead of acting. |
| `test_readonly.py::test_signed_out_requests_refused[post-api/account/upgrade/start]` | FR17-a FR31-c | readonly smoke | PASS | Protected endpoints refuse a guest (401/403) instead of acting. |
| `test_readonly.py::test_signed_out_requests_refused[get-api/admin/users]` | FR17-a FR31-c | readonly smoke | PASS | Protected endpoints refuse a guest (401/403) instead of acting. |
| `test_readonly.py::test_signed_out_requests_refused[get-api/admin-console]` | FR17-a FR31-c | readonly smoke | PASS | Protected endpoints refuse a guest (401/403) instead of acting. |
| `test_readonly.py::test_signed_out_requests_refused[get-api/events/mine]` | FR17-a FR31-c | readonly smoke | PASS | Protected endpoints refuse a guest (401/403) instead of acting. |
| `test_readonly.py::test_signed_out_requests_refused[post-api/images?event_id=1]` | FR17-a FR31-c | readonly smoke | PASS | Protected endpoints refuse a guest (401/403) instead of acting. |
| `test_readonly.py::test_search_partial_name_case_insensitive` | FR01-a | readonly | PASS | Typing part of a name in any case narrows results to names containing it. |
| `test_readonly.py::test_search_city_and_type_filters` | FR01-b FR01-c | readonly | PASS | City and type filters return only matching spaces; an unmatched combination is empty. |
| `test_readonly.py::test_search_availability_rejects_past_and_open_play` | FR01-d FR01-e | readonly | PASS | 'Has open slots' keeps only reservable spaces with future AVAILABLE slots; past dates find none. |
| `test_readonly.py::test_space_details_show_type_access_and_price` | FR02-a FR05-a | readonly | PASS | A space's details include its type, access mode and price. |
| `test_readonly.py::test_availability_page_hides_past_slots` | FR03-a | readonly | PASS | The availability page lists no slot that has already started. |
| `test_readonly.py::test_open_play_space_offers_no_reserve_button` | FR05-b | readonly | PASS | An OPEN_PLAY space says it is walk-up only and shows no Reserve button. |
| `test_readonly.py::test_public_events_listed` | FR04-a | readonly | PASS | Events page shows exactly the public events (FR-4 query). |
| `test_readonly.py::test_guest_cannot_read_private_event_data` | FR07-a | readonly | PASS | Every non-public event id answers 404 on details, participants and comments for a guest. |
| `test_readonly.py::test_public_participants_hide_emails_from_guests` | FR07-b | readonly | PASS | Public attendee lists give display names only: no e-mail addresses or user ids. |
| `test_readonly.py::test_guest_sees_no_rsvp_or_comment_controls` | FR07-c | readonly | PASS | A guest gets no RSVP buttons and no comment form. |
| `test_readonly.py::test_map_pins_link_to_spaces` | FR06-a | readonly | PASS | Map shows San Jose pins whose popups link to a space page. |
| `test_readonly.py::test_map_city_without_spaces_says_so` | FR06-b | readonly | PASS | Choosing a city with no mapped spaces shows an explanatory message, not an error. |
| `test_readonly.py::test_images_endpoint_lists_public_and_hides_unknown` | FR27-a | readonly | PASS | Image listing for a public event answers 200 with a list; an unknown event is 404. |
| `test_readonly.py::test_discussions_page_is_server_rendered_without_emails` | FR07-b | readonly | PASS | The JSP discussions board renders on the server: no /api calls, no e-mail addresses, every public |
| `test_readonly.py::test_fr_api_no_longer_returns_statement_text` | FR05-a | readonly | PASS | The FR data route no longer sends query text to the browser, and no page offers 'Show SQL'. |
| `test_restored.py::test_fremont_map_marker` | FR06-c | readonly | PASS | Legacy test_fremont_map_marker: Fremont shows a pin that links to a space. |
| `test_restored.py::test_map_event_links_go_to_public_events` | FR06-d | readonly | PASS | Map popups that list events link only to public events. |
| `test_restored.py::test_member_pages_send_guests_to_sign_in[reservations.html]` | FR07-e | readonly | PASS | A guest opening a member page is sent to login.html (same-site next) or shown only a |
| `test_restored.py::test_member_pages_send_guests_to_sign_in[my-events.html]` | FR07-e | readonly | PASS | A guest opening a member page is sent to login.html (same-site next) or shown only a |
| `test_restored.py::test_member_pages_send_guests_to_sign_in[favorites.html]` | FR07-e | readonly | PASS | A guest opening a member page is sent to login.html (same-site next) or shown only a |
| `test_restored.py::test_member_pages_send_guests_to_sign_in[profile.html]` | FR07-e | readonly | PASS | A guest opening a member page is sent to login.html (same-site next) or shown only a |
| `test_restored.py::test_image_file_validation` | FR27-c | readonly | PASS | ImageStore: real decoding (JPEG/PNG), WebP refused, 5 MB and pixel limits, path safety, cleanup. |
| `test_restored.py::test_login_keeps_safe_next` | FR09-e | isolated | PASS | Legacy test_login_keeps_safe_next. |
| `test_restored.py::test_rsvp_transitions` | FR14-b | isolated | PASS | GOING -> MAYBE -> DECLINED -> NONE, each read back; an unknown status is refused. |
| `test_restored.py::test_comments_always_enabled` | FR15-c | isolated | PASS | Decision Q-8: hosts cannot disable comments. No disable control exists; comments post. |
| `test_restored.py::test_seed_ineligible_user_refused[user3]` | FR18-a | isolated | PASS | Legacy test_seed_ineligible_user_denied + reservations page explains: 403 on all routes. |
| `test_restored.py::test_seed_ineligible_user_refused[user6]` | FR18-a | isolated | PASS | Legacy test_seed_ineligible_user_denied + reservations page explains: 403 on all routes. |
| `test_restored.py::test_missing_billing_refused_then_setup_form_reserves` | FR18-b FR19-b | isolated | PASS | Legacy test_availability_setup_form_then_reserve: upgraded but no billing -> 403 and the |
| `test_restored.py::test_closed_and_past_slots_refused` | FR03-b FR20-b FR29-c | isolated | PASS | Legacy test_unbookable_slot_refused / seed slots 11 and 12: admin closes a fresh slot; it |
| `test_restored.py::test_started_reservation_cannot_move` | FR24-c | isolated | PASS | A reservation whose slot has started cannot be moved. Deterministic since 2026-12-03: the test makes its |
| `test_restored.py::test_intruder_cannot_cancel` | FR25-d | isolated | PASS | Another reservation user cannot cancel someone's reservation on either route. |
| `test_restored.py::test_one_event_per_reservation_and_edit_visibility` | FR26-b FR26-c | isolated | PASS | Legacy test_a10: second event on the same reservation refused; visibility edit persists. |
| `test_restored.py::test_deactivated_space_hidden` | FR28-c | isolated | PASS | Admin creates then deactivates a space; it disappears from search and cannot be booked. |
| `test_restored.py::test_reserved_status_cannot_be_written` | FR29-b | isolated | PASS | Legacy test_reserved_status_cannot_be_written: RESERVED refused on both admin routes and on create. |
| `test_restored.py::test_non_admins_refused_admin_routes[general]` | FR31-c | isolated | PASS | Legacy test_a11 permission matrix: non-admins get 403 on every admin route. |
| `test_restored.py::test_non_admins_refused_admin_routes[reserver]` | FR31-c | isolated | PASS | Legacy test_a11 permission matrix: non-admins get 403 on every admin route. |
| `test_restored.py::test_stored_script_never_runs[');window.__xss=1;//]` | FR32-b | isolated | PASS | Legacy test_admin_edit_does_not_run_stored_script, extended to every page that shows the title. |
| `test_restored.py::test_stored_script_never_runs[<img src=x onerror="window.__xss=1">]` | FR32-b | isolated | PASS | Legacy test_admin_edit_does_not_run_stored_script, extended to every page that shows the title. |
| `test_restored.py::test_stored_script_never_runs[&#39;);window.__xss=1;//]` | FR32-b | isolated | PASS | Legacy test_admin_edit_does_not_run_stored_script, extended to every page that shows the title. |
