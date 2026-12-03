# Test manifest

Generated from `e2e/results/manifest.json` (2026-12-02T23:44:55) by `audit/tools/make_test_manifest.py`.

* Build: git `b6f18f4` + uncommitted src changes, WAR sha256 `473da7ea11cc419d2c721f189b772cfb11d52fec2a6780dd12b7fd6312021b85`
* Selection: `-m full` .
* Deployment: http://localhost:8080/spaces-navigator/; effective database reported by `/api/health/db`: `city_recreation` as `root@localhost` (fail-closed: True)
* Data-changing tests ran against the owner's dev DB (opt-in, approved in chat): True; backup `/Users/bradleyharaguchi/cs157a-backups/city_recreation_20261202_232751_pre_devrun.sql` sha256 `4e973825bf14ce4c96678a895d5163fef0e1a0fcd4b37633fb9384b9f2562b8d`

Rule: an FR is PASS only when every subfeature passed. XFAIL, BLOCKED_* and NOT_RUN never count as passes.

## Requirements

| FR | Status | Subfeatures |
|---|---|---|
| FR01 | **PASS** | a PASS, b PASS, c PASS, d PASS, e PASS |
| FR02 | **PASS** | a PASS |
| FR03 | **PASS** | a PASS, b PASS |
| FR04 | **PASS** | a PASS |
| FR05 | **PASS** | a PASS, b PASS, c PASS |
| FR06 | **PASS** | a PASS, b PASS, c PASS, d PASS |
| FR07 | **PASS** | a PASS, b PASS, c PASS, d PASS, e PASS |
| FR08 | **PASS** | a PASS, b PASS |
| FR09 | **PASS** | a PASS, b PASS, c PASS, d PASS, e PASS, f PASS |
| FR10 | **PASS** | a PASS, b PASS, c PASS |
| FR11 | **PARTIAL** | a PASS, b BLOCKED_SQL |
| FR12 | **PASS** | a PASS, b PASS |
| FR13 | **PASS** | a PASS, b PASS, c PASS |
| FR14 | **PASS** | a PASS, b PASS, c PASS |
| FR15 | **PASS** | a PASS, b PASS, c PASS |
| FR16 | **PASS** | a PASS, b PASS |
| FR17 | **PASS** | a PASS, b PASS, c PASS |
| FR18 | **PASS** | a PASS, b PASS |
| FR19 | **PASS** | a PASS, b PASS |
| FR20 | **PASS** | a PASS, b PASS |
| FR21 | **PASS** | a PASS, b PASS |
| FR22 | **PASS** | a PASS, b PASS |
| FR23 | **PASS** | a PASS |
| FR24 | **PARTIAL** | a PASS, b PASS, c BLOCKED_ENVIRONMENT |
| FR25 | **PARTIAL** | a PASS, b PASS, c BLOCKED_SQL, d PASS |
| FR26 | **PASS** | a PASS, b PASS, c PASS, d PASS, e PASS, f PASS |
| FR27 | **PARTIAL** | a PASS, b BLOCKED_SQL, c PASS |
| FR28 | **PARTIAL** | a PASS, b BLOCKED_SQL, c PASS |
| FR29 | **PASS** | a PASS, b PASS, c PASS |
| FR30 | **PASS** | a PASS |
| FR31 | **PASS** | a PASS, b PASS, c PASS |
| FR32 | **PARTIAL** | a PASS, b PASS, c BLOCKED_SQL, d BLOCKED_SQL |

FR totals: PARTIAL 6, PASS 26

## Subfeatures

| Subfeature | What | Status | Tests |
|---|---|---|---|
| FR01-a | partial name match | PASS | 1 |
| FR01-b | city filter | PASS | 1 |
| FR01-c | type filter | PASS | 1 |
| FR01-d | availability/date filter | PASS | 1 |
| FR01-e | past date and bad date handled | PASS | 1 |
| FR02-a | details modal: type, access, price, facility | PASS | 1 |
| FR03-a | only future slots listed | PASS | 1 |
| FR03-b | closed/occupied slots not reservable | PASS | 1 |
| FR04-a | exactly the public events listed | PASS | 1 |
| FR05-a | access-mode labels | PASS | 1 |
| FR05-b | OPEN_PLAY: no booking UI | PASS | 1 |
| FR05-c | OPEN_PLAY: booking API refuses | PASS | 1 |
| FR06-a | pins link to availability | PASS | 1 |
| FR06-b | city select incl. empty city | PASS | 1 |
| FR06-c | Fremont marker | PASS | 1 |
| FR06-d | event links to public events | PASS | 1 |
| FR07-a | private event 404 for guests | PASS | 1 |
| FR07-b | no e-mails/ids to guests | PASS | 1 |
| FR07-c | no RSVP/comment controls for guests | PASS | 1 |
| FR07-d | signed-in stranger gets 404 | PASS | 1 |
| FR07-e | member pages require sign-in | PASS | 4 |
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
| FR11-b | phone change after registration | BLOCKED_SQL | 1 |
| FR12-a | preferences persist | PASS | 1 |
| FR12-b | invalid preferences refused | PASS | 1 |
| FR13-a | add, list, remove | PASS | 1 |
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
| FR17-b | general user refused on both routes | PASS | 1 |
| FR17-c | no booking UI for general users | PASS | 1 |
| FR18-a | seeded ineligible users refused | PASS | 2 |
| FR18-b | missing billing refused, then allowed | PASS | 1 |
| FR19-a | billing validation | PASS | 1 |
| FR19-b | setup form then reserve | PASS | 1 |
| FR20-a | hold a slot | PASS | 1 |
| FR20-b | past and closed slots refused | PASS | 1 |
| FR21-a | held slot refused to others | PASS | 1 |
| FR21-b | race: exactly one wins | PASS | 1 |
| FR22-a | confirm and persist | PASS | 1 |
| FR22-b | someone else's lock refused | PASS | 1 |
| FR23-a | history lists own reservations | PASS | 1 |
| FR24-a | move with space/date/time picker | PASS | 1 |
| FR24-b | others' reservation refused | PASS | 1 |
| FR24-c | started reservation cannot move | BLOCKED_ENVIRONMENT | 1 |
| FR25-a | cancel removes event, comments, RSVPs and frees slot | PASS | 1 |
| FR25-b | cancel warning dialog | PASS | 1 |
| FR25-c | cancel with event images | BLOCKED_SQL | 1 |
| FR25-d | intruder cannot cancel | PASS | 1 |
| FR26-a | create public/private event | PASS | 1 |
| FR26-b | one event per reservation | PASS | 1 |
| FR26-c | edit visibility | PASS | 1 |
| FR26-d | invite by exact e-mail | PASS | 1 |
| FR26-e | invite errors: duplicate, self, unknown | PASS | 1 |
| FR26-f | invitee sees and RSVPs | PASS | 1 |
| FR27-a | endpoint gated and reports pending SQL | PASS | 1 |
| FR27-b | upload, list, retrieve, delete | BLOCKED_SQL | 1 |
| FR27-c | file validation | PASS | 1 |
| FR28-a | facility and space create persist | PASS | 1 |
| FR28-b | city management | BLOCKED_SQL | 1 |
| FR28-c | deactivated space hidden | PASS | 1 |
| FR29-a | slot create validation and overlap | PASS | 1 |
| FR29-b | RESERVED not writable by admin | PASS | 1 |
| FR29-c | admin changes slot status | PASS | 1 |
| FR30-a | admin cancel frees slot | PASS | 1 |
| FR31-a | role change takes effect | PASS | 1 |
| FR31-b | self-demotion refused | PASS | 1 |
| FR31-c | non-admins refused | PASS | 9 |
| FR32-a | admin deletes comment | PASS | 1 |
| FR32-b | stored script never runs | PASS | 3 |
| FR32-c | log viewer | BLOCKED_SQL | 1 |
| FR32-d | bookings and admin changes logged | BLOCKED_SQL | 1 |

Subfeatures with no test in this run: none

## Every case (106: BLOCKED_DECISION 1, BLOCKED_ENVIRONMENT 1, BLOCKED_SQL 6, PASS 98)

| Test | Subfeatures | Kind | Status | Case |
|---|---|---|---|---|
| `test_aggregation.py::test_subfeature_needs_a_test_and_every_test_passing` | - | readonly | PASS |  |
| `test_aggregation.py::test_fr_passes_only_when_every_subfeature_passes` | - | readonly | PASS |  |
| `test_aggregation.py::test_no_non_pass_status_counts_as_pass[XFAIL]` | - | readonly | PASS |  |
| `test_aggregation.py::test_no_non_pass_status_counts_as_pass[BLOCKED_SQL]` | - | readonly | PASS |  |
| `test_aggregation.py::test_no_non_pass_status_counts_as_pass[BLOCKED_DECISION]` | - | readonly | PASS |  |
| `test_aggregation.py::test_no_non_pass_status_counts_as_pass[BLOCKED_ENVIRONMENT]` | - | readonly | PASS |  |
| `test_aggregation.py::test_no_non_pass_status_counts_as_pass[NOT_RUN]` | - | readonly | PASS |  |
| `test_aggregation.py::test_manifest_tool_counts_untested_subfeature_as_not_run` | - | readonly | PASS |  |
| `test_aggregation.py::test_catalog_ids_are_unique_and_well_formed` | - | readonly | PASS |  |
| `test_isolated.py::test_register_starts_general_even_when_reservation_wanted` | FR08-a | isolated smoke | PASS | New accounts are GENERAL_USER, including when the reservation box is ticked. |
| `test_isolated.py::test_register_rejects_duplicate_and_bad_phone` | FR08-b | isolated | PASS | Duplicate e-mail is refused (409); a non-U.S. phone is refused (400); neither signs in. |
| `test_isolated.py::test_sign_in_renews_session_and_sign_out_ends_it` | FR09-b FR09-c | isolated | PASS | Session id changes at sign-in; after sign-out /me is anonymous. |
| `test_isolated.py::test_login_rejects_offsite_next` | FR09-d | isolated | PASS | login.html?next=https://evil.example stays on this site after sign-in. |
| `test_isolated.py::test_upgrade_to_reservation_user_persists_and_requires_2fa` | FR10-a FR10-c FR11-a | isolated | PASS | Phone + code upgrade sets RESERVATION_USER and 2FA; a later sign-in asks for the 2FA code. |
| `test_isolated.py::test_upgrade_rejects_wrong_code_and_other_phone` | FR10-b | isolated | PASS | Wrong code and a phone that is not on file are refused; role stays GENERAL_USER. |
| `test_isolated.py::test_phone_change_after_registration_blocked` | FR11-b | isolated | BLOCKED_SQL | Adding or changing a phone after registration needs a new UPDATE statement. |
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
| `test_isolated.py::test_cancel_with_event_images` | FR25-c | isolated | BLOCKED_SQL | Cancelling an event that has event-level images needs an IMAGE delete statement. |
| `test_isolated.py::test_private_event_invite_flow` | FR07-d FR14-c FR26-d FR26-e FR26-f | isolated | PASS | Host invites by exact e-mail; invitee sees it and RSVPs; a stranger gets 404. |
| `test_isolated.py::test_rsvp_comment_and_delete_own_only` | FR14-a FR15-a FR15-b FR16-a FR16-b | isolated | PASS | RSVP to a public event, comment, delete own comment; another user's delete is refused. |
| `test_isolated.py::test_image_upload` | FR27-b | isolated | BLOCKED_SQL | Upload JPEG/PNG/WebP up to 5 MB, 5 per event and 3 per comment. |
| `test_isolated.py::test_admin_creates_facility_and_space_that_persist` | FR28-a | isolated | PASS | Admin creates a facility with coordinates and a space; both appear after reload. |
| `test_isolated.py::test_admin_city_management` | FR28-b | isolated | BLOCKED_SQL | Create, rename and deactivate cities. |
| `test_isolated.py::test_admin_slot_creation_validation_and_overlap` | FR29-a | isolated | PASS | Admin adds a future slot; past, reversed and overlapping slots are refused. |
| `test_isolated.py::test_admin_cancels_reservation` | FR30-a | isolated | PASS | Admin cancels a user's reservation; the user sees it cancelled. |
| `test_isolated.py::test_admin_role_change_refreshes_user_permissions` | FR31-a FR31-b | isolated | PASS | Admin promotes a user from the Users panel; the user's next request uses the new role. |
| `test_isolated.py::test_admin_moderates_comment` | FR32-a | isolated | PASS | Admin deletes another user's comment from the console. |
| `test_isolated.py::test_log_viewer` | FR32-c | isolated | BLOCKED_SQL | Admin reads LOGIN, BOOKING and admin-change log entries. |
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
| `test_readonly.py::test_images_endpoint_reports_pending_sql` | FR27-a | readonly | PASS | Image listing for a public event answers 501 BLOCKED_SQL until IMAGE statements exist (H-14). |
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
| `test_restored.py::test_started_reservation_cannot_move` | FR24-c | isolated | BLOCKED_ENVIRONMENT | Legacy test_started_reservation_cannot_move, using a past reservation already in the seed. |
| `test_restored.py::test_intruder_cannot_cancel` | FR25-d | isolated | PASS | Another reservation user cannot cancel someone's reservation on either route. |
| `test_restored.py::test_one_event_per_reservation_and_edit_visibility` | FR26-b FR26-c | isolated | PASS | Legacy test_a10: second event on the same reservation refused; visibility edit persists. |
| `test_restored.py::test_deactivated_space_hidden` | FR28-c | isolated | PASS | Admin creates then deactivates a space; it disappears from search and cannot be booked. |
| `test_restored.py::test_reserved_status_cannot_be_written` | FR29-b | isolated | PASS | Legacy test_reserved_status_cannot_be_written: RESERVED refused on both admin routes and on create. |
| `test_restored.py::test_non_admins_refused_admin_routes[general]` | FR31-c | isolated | PASS | Legacy test_a11 permission matrix: non-admins get 403 on every admin route. |
| `test_restored.py::test_non_admins_refused_admin_routes[reserver]` | FR31-c | isolated | PASS | Legacy test_a11 permission matrix: non-admins get 403 on every admin route. |
| `test_restored.py::test_stored_script_never_runs[');window.__xss=1;//]` | FR32-b | isolated | PASS | Legacy test_admin_edit_does_not_run_stored_script, extended to every page that shows the title. |
| `test_restored.py::test_stored_script_never_runs[<img src=x onerror="window.__xss=1">]` | FR32-b | isolated | PASS | Legacy test_admin_edit_does_not_run_stored_script, extended to every page that shows the title. |
| `test_restored.py::test_stored_script_never_runs[&#39;);window.__xss=1;//]` | FR32-b | isolated | PASS | Legacy test_admin_edit_does_not_run_stored_script, extended to every page that shows the title. |
| `test_restored.py::test_bookings_and_admin_changes_logged` | FR32-d | isolated | BLOCKED_SQL | Legacy test_system_log_records_*: needs a human-written statement that reads SYSTEM_LOG. |
