# Test manifest

Generated from `e2e/results/manifest.json` (2026-12-02T23:03:07) by `audit/tools/make_test_manifest.py`.

Build under test: git `9fd82be`, WAR sha256 `8b6cdfe6d5c75bfd6e395d7cdaf372514ad0540af15f136594d8e48f362b4dbe`, read-only target http://localhost:8080/spaces-navigator/. Isolated DB: none (handoff H-13).

PASS means the test ran and passed. A BLOCKED_* status means it did not run; skips are never counted as passes. No test is xfail or mocked.

## Per requirement

| FR | PASS | BLOCKED_ENVIRONMENT | BLOCKED_SQL | BLOCKED_DECISION | FAIL |
|---|---|---|---|---|---|
| (no FR: page smoke) | 7 | 0 | 0 | 0 | 0 |
| FR01 | 3 | 2 | 0 | 0 | 0 |
| FR02 | 1 | 0 | 0 | 0 | 0 |
| FR03 | 2 | 0 | 0 | 0 | 0 |
| FR04 | 1 | 1 | 0 | 0 | 0 |
| FR05 | 2 | 2 | 0 | 0 | 0 |
| FR06 | 2 | 1 | 0 | 0 | 0 |
| FR07 | 3 | 3 | 0 | 0 | 0 |
| FR08 | 0 | 4 | 0 | 0 | 0 |
| FR09 | 2 | 4 | 0 | 0 | 0 |
| FR10 | 0 | 4 | 0 | 0 | 0 |
| FR11 | 0 | 1 | 1 | 0 | 0 |
| FR12 | 0 | 2 | 0 | 0 | 0 |
| FR13 | 0 | 2 | 0 | 0 | 0 |
| FR14 | 1 | 4 | 0 | 0 | 0 |
| FR15 | 1 | 4 | 0 | 1 | 0 |
| FR16 | 0 | 1 | 0 | 0 | 0 |
| FR17 | 7 | 3 | 0 | 0 | 0 |
| FR18 | 0 | 1 | 0 | 0 | 0 |
| FR19 | 0 | 3 | 0 | 0 | 0 |
| FR20 | 0 | 4 | 0 | 1 | 0 |
| FR21 | 0 | 2 | 0 | 0 | 0 |
| FR22 | 0 | 7 | 0 | 0 | 0 |
| FR23 | 0 | 2 | 0 | 0 | 0 |
| FR24 | 0 | 3 | 0 | 0 | 0 |
| FR25 | 0 | 3 | 1 | 0 | 0 |
| FR26 | 0 | 5 | 0 | 0 | 0 |
| FR27 | 1 | 0 | 1 | 0 | 0 |
| FR28 | 0 | 2 | 1 | 0 | 0 |
| FR29 | 0 | 2 | 0 | 0 | 0 |
| FR30 | 0 | 2 | 0 | 0 | 0 |
| FR31 | 7 | 3 | 0 | 0 | 0 |
| FR32 | 0 | 2 | 1 | 0 | 0 |

Totals over 73 cases: BLOCKED_DECISION 2, BLOCKED_ENVIRONMENT 37, BLOCKED_SQL 5, PASS 29

## Every case

| Test | FRs | Kind | Status | Case |
|---|---|---|---|---|
| `test_register_starts_general_even_when_reservation_wanted` | FR08 | isolated smoke | BLOCKED_ENVIRONMENT | New accounts are GENERAL_USER, including when the reservation box is ticked. |
| `test_register_rejects_duplicate_and_bad_phone` | FR08 | isolated | BLOCKED_ENVIRONMENT | Duplicate e-mail is refused (409); a non-U.S. phone is refused (400); neither signs in. |
| `test_sign_in_renews_session_and_sign_out_ends_it` | FR09 | isolated | BLOCKED_ENVIRONMENT | Session id changes at sign-in; after sign-out /me is anonymous. |
| `test_login_rejects_offsite_next` | FR09 | isolated | BLOCKED_ENVIRONMENT | login.html?next=https://evil.example stays on this site after sign-in. |
| `test_upgrade_to_reservation_user_persists_and_requires_2fa` | FR10 FR11 FR18 FR19 | isolated | BLOCKED_ENVIRONMENT | Phone + code upgrade sets RESERVATION_USER and 2FA; a later sign-in asks for the 2FA code. |
| `test_upgrade_rejects_wrong_code_and_other_phone` | FR10 | isolated | BLOCKED_ENVIRONMENT | Wrong code and a phone that is not on file are refused; role stays GENERAL_USER. |
| `test_phone_change_after_registration_blocked` | FR11 | isolated | BLOCKED_SQL | Adding or changing a phone after registration needs a new UPDATE statement. |
| `test_billing_validation` | FR19 | isolated | BLOCKED_ENVIRONMENT | Billing needs 5-255 characters and a stub like VISA-4242; full card numbers are refused. |
| `test_preferences_save_validate_and_persist` | FR12 | isolated | BLOCKED_ENVIRONMENT | Saved preferences survive a reload; out-of-range radius and unknown values are refused. |
| `test_favorites_add_view_remove_no_duplicates` | FR13 | isolated | BLOCKED_ENVIRONMENT | Favorite from Explore, see it on Favorites, adding again adds nothing, then remove it. |
| `test_general_user_cannot_hold_or_book` | FR17 | isolated | BLOCKED_ENVIRONMENT | A general user gets 403 from both booking routes and no Reserve buttons. |
| `test_hold_confirm_and_list` | FR20 FR22 FR23 | isolated | BLOCKED_ENVIRONMENT | Hold, confirm, and see the reservation in history after reload; slot leaves the open list. |
| `test_second_user_cannot_take_held_slot` | FR20 FR21 | isolated | BLOCKED_ENVIRONMENT | While A holds a slot, B's hold and confirm are refused (409). |
| `test_open_play_space_cannot_be_booked` | FR05 FR20 | isolated | BLOCKED_ENVIRONMENT | Booking an OPEN_PLAY space is refused on both routes. |
| `test_pay_to_play_policy` | FR20 | isolated | BLOCKED_DECISION | Whether PAY_TO_PLAY spaces are reservable is undecided. |
| `test_edit_reservation_by_space_date_time` | FR24 | isolated | BLOCKED_ENVIRONMENT | Move a reservation with the space/date/time picker; the old slot reopens. |
| `test_cannot_move_someone_elses_reservation` | FR24 | isolated | BLOCKED_ENVIRONMENT | Moving another user's reservation id answers 404. |
| `test_cancel_deletes_event_and_restores_slot` | FR25 FR26 | isolated | BLOCKED_ENVIRONMENT | Cancelling (after the confirm dialog) frees the slot and removes the event, RSVPs and comments. |
| `test_cancel_with_event_images` | FR25 | isolated | BLOCKED_SQL | Cancelling an event that has event-level images needs an IMAGE delete statement. |
| `test_private_event_invite_flow` | FR07 FR14 FR26 | isolated | BLOCKED_ENVIRONMENT | Host invites by exact e-mail; invitee sees it and RSVPs; a stranger gets 404. |
| `test_rsvp_comment_and_delete_own_only` | FR14 FR15 FR16 | isolated | BLOCKED_ENVIRONMENT | RSVP to a public event, comment, delete own comment; another user's delete is refused. |
| `test_comments_enable_disable` | FR15 | isolated | BLOCKED_DECISION | 'Comments when enabled' needs a stored per-event setting the schema does not have. |
| `test_image_upload` | FR27 | isolated | BLOCKED_SQL | Upload JPEG/PNG/WebP up to 5 MB, 5 per event and 3 per comment. |
| `test_admin_creates_facility_and_space_that_persist` | FR28 | isolated | BLOCKED_ENVIRONMENT | Admin creates a facility with coordinates and a space; both appear after reload. |
| `test_admin_city_management` | FR28 | isolated | BLOCKED_SQL | Create, rename and deactivate cities. |
| `test_admin_slot_creation_validation_and_overlap` | FR29 | isolated | BLOCKED_ENVIRONMENT | Admin adds a future slot; past, reversed and overlapping slots are refused. |
| `test_admin_cancels_reservation` | FR30 | isolated | BLOCKED_ENVIRONMENT | Admin cancels a user's reservation; the user sees it cancelled. |
| `test_admin_role_change_refreshes_user_permissions` | FR31 | isolated | BLOCKED_ENVIRONMENT | Admin promotes a user from the Users panel; the user's next request uses the new role. |
| `test_admin_moderates_comment` | FR32 | isolated | BLOCKED_ENVIRONMENT | Admin deletes another user's comment from the console. |
| `test_log_viewer` | FR32 | isolated | BLOCKED_SQL | Admin reads LOGIN, BOOKING and admin-change log entries. |
| `test_j01_guest_to_member` | FR01 FR08 FR12 FR13 | isolated workflow | BLOCKED_ENVIRONMENT | J01: guest searches, registers, favorites a found space and saves preferences. |
| `test_j02_upgrade_then_book` | FR08 FR10 FR19 FR22 FR23 | isolated workflow | BLOCKED_ENVIRONMENT | J02: register wanting reservations, upgrade with phone code, add billing, book, see it listed. |
| `test_j03_two_users_race_one_slot` | FR20 FR21 FR22 | isolated workflow | BLOCKED_ENVIRONMENT | J03: two reservation users try the same slot; exactly one reservation results. |
| `test_j04_public_event_community` | FR04 FR07 FR14 FR15 FR26 | isolated workflow | BLOCKED_ENVIRONMENT | J04: host publishes an event; member RSVPs and comments; guest sees counts but no e-mails. |
| `test_j05_private_event_with_invitation` | FR07 FR14 FR15 FR26 | isolated workflow | BLOCKED_ENVIRONMENT | J05: private event; invitee RSVPs and comments; stranger and guest see nothing. |
| `test_j06_cancel_reopens_slot_for_others` | FR22 FR25 FR26 | isolated workflow | BLOCKED_ENVIRONMENT | J06: host cancels; the invitee loses the event; another user books the freed slot. |
| `test_j07_move_then_old_slot_rebooked` | FR22 FR24 | isolated workflow | BLOCKED_ENVIRONMENT | J07: a reservation is moved; someone else books the slot it left. |
| `test_j08_admin_adds_space_user_books_it` | FR01 FR22 FR28 FR29 | isolated workflow | BLOCKED_ENVIRONMENT | J08: admin adds facility, space and slot; a reservation user finds it by search and books it. |
| `test_j09_promotion_takes_effect_without_relogin` | FR09 FR22 FR31 | isolated workflow | BLOCKED_ENVIRONMENT | J09: admin promotes a signed-in general user; their next page shows reservation features. |
| `test_j10_demotion_blocks_booking` | FR17 FR31 | isolated workflow | BLOCKED_ENVIRONMENT | J10: admin demotes a reservation user; their next booking attempt is refused. |
| `test_j11_admin_cancels_reservation_with_event` | FR25 FR30 | isolated workflow | BLOCKED_ENVIRONMENT | J11: admin cancels a reservation that has an event; the event is gone for everyone. |
| `test_j12_moderation` | FR15 FR32 | isolated workflow | BLOCKED_ENVIRONMENT | J12: member comments; admin removes it; the member no longer sees it after reload. |
| `test_j13_sessions_are_independent_and_end_on_sign_out` | FR09 FR10 | isolated workflow | BLOCKED_ENVIRONMENT | J13: the same account in two contexts; signing out in one leaves the other signed in. |
| `test_j14_open_play_walk_up` | FR05 FR06 FR17 | isolated workflow | BLOCKED_ENVIRONMENT | J14: from a map pin to an OPEN_PLAY space: walk-up note, no Reserve button, booking refused. |
| `test_public_pages_load[home]` |  | readonly smoke | PASS | Public page renders without script errors. |
| `test_public_pages_load[explore]` |  | readonly smoke | PASS | Public page renders without script errors. |
| `test_public_pages_load[events]` |  | readonly smoke | PASS | Public page renders without script errors. |
| `test_public_pages_load[discussions]` |  | readonly smoke | PASS | Public page renders without script errors. |
| `test_public_pages_load[login]` |  | readonly smoke | PASS | Public page renders without script errors. |
| `test_public_pages_load[register]` |  | readonly smoke | PASS | Public page renders without script errors. |
| `test_public_pages_load[availability.html?space_id=1]` |  | readonly smoke | PASS | Public page renders without script errors. |
| `test_insecure_legacy_auth_routes_disabled[api/user/register]` | FR09 | readonly smoke | PASS | The old plain sign-up/sign-in routes answer 410 and create nothing. |
| `test_insecure_legacy_auth_routes_disabled[api/user/login]` | FR09 | readonly smoke | PASS | The old plain sign-up/sign-in routes answer 410 and create nothing. |
| `test_signed_out_requests_refused[post-api/booking]` | FR17 FR31 | readonly smoke | PASS | Protected endpoints refuse a guest (401/403) instead of acting. |
| `test_signed_out_requests_refused[post-api/reservations/lock]` | FR17 FR31 | readonly smoke | PASS | Protected endpoints refuse a guest (401/403) instead of acting. |
| `test_signed_out_requests_refused[post-api/account/upgrade/start]` | FR17 FR31 | readonly smoke | PASS | Protected endpoints refuse a guest (401/403) instead of acting. |
| `test_signed_out_requests_refused[get-api/admin/users]` | FR17 FR31 | readonly smoke | PASS | Protected endpoints refuse a guest (401/403) instead of acting. |
| `test_signed_out_requests_refused[get-api/admin-console]` | FR17 FR31 | readonly smoke | PASS | Protected endpoints refuse a guest (401/403) instead of acting. |
| `test_signed_out_requests_refused[get-api/events/mine]` | FR17 FR31 | readonly smoke | PASS | Protected endpoints refuse a guest (401/403) instead of acting. |
| `test_signed_out_requests_refused[post-api/images?event_id=1]` | FR17 FR31 | readonly smoke | PASS | Protected endpoints refuse a guest (401/403) instead of acting. |
| `test_search_partial_name_case_insensitive` | FR01 | readonly | PASS | Typing part of a name in any case narrows results to names containing it. |
| `test_search_city_and_type_filters` | FR01 | readonly | PASS | City and type filters return only matching spaces; an unmatched combination is empty. |
| `test_search_availability_rejects_past_and_open_play` | FR01 FR03 | readonly | PASS | 'Has open slots' keeps only reservable spaces with future AVAILABLE slots; past dates find none. |
| `test_space_details_show_type_access_and_price` | FR02 FR05 | readonly | PASS | A space's details include its type, access mode and price. |
| `test_availability_page_hides_past_slots` | FR03 | readonly | PASS | The availability page lists no slot that has already started. |
| `test_open_play_space_offers_no_reserve_button` | FR05 | readonly | PASS | An OPEN_PLAY space says it is walk-up only and shows no Reserve button. |
| `test_public_events_listed` | FR04 | readonly | PASS | Events page shows exactly the public events (FR-4 query). |
| `test_guest_cannot_read_private_event_data` | FR07 | readonly | PASS | Every non-public event id answers 404 on details, participants and comments for a guest. |
| `test_public_participants_hide_emails_from_guests` | FR07 | readonly | PASS | Public attendee lists give display names only: no e-mail addresses or user ids. |
| `test_guest_sees_no_rsvp_or_comment_controls` | FR07 FR14 FR15 | readonly | PASS | A guest gets no RSVP buttons and no comment form. |
| `test_map_pins_link_to_spaces` | FR06 | readonly | PASS | Map shows San Jose pins whose popups link to a space page. |
| `test_map_city_without_spaces_says_so` | FR06 | readonly | PASS | Choosing a city with no mapped spaces shows an explanatory message, not an error. |
| `test_images_endpoint_reports_pending_sql` | FR27 | readonly | PASS | Image listing for a public event answers 501 BLOCKED_SQL until IMAGE statements exist (H-14). |

The actor and browser actions are in each test's code. The negative cases are the refusals each test asserts. Persistence is checked by reloading the page or reading the data back through the app.
