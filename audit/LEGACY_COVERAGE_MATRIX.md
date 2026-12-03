# Legacy → current coverage matrix (2026-12-02)

Legacy tests live in `e2e/legacy_quarantine/` and are not collected, because they set up state with
agent-written SQL through helpers such as `db.new_slot` and `db.add_reservation`, direct edits of user rows, and reads of the system log.
Current tests use only the application's pages and endpoints; none contains SQL.

Status: **covered**, **restored** (added in `e2e/test_restored.py` this pass), **partial**, or **blocked**.

## test_suite_a.py

| Legacy test | Current test(s) | Subfeatures | Status |
|---|---|---|---|
| a1 guest search, details, availability | test_readonly: search_partial_name…, search_city_and_type…, search_availability…, space_details…, availability_page_hides_past_slots | FR01-a..e, FR02-a, FR03-a | covered |
| a2 guest map | test_readonly: map_pins_link_to_spaces, map_city_without_spaces…; test_restored: fremont_map_marker, map_event_links… | FR06-a..d | covered + restored |
| a3 guest events and discussions | test_readonly: public_events_listed, public_participants_hide_emails (now also the discussions board), guest_sees_no_rsvp… | FR04-a, FR07-b, FR07-c | covered (extended) |
| a4 register, verify, sign in | test_isolated: register_starts_general…, register_rejects_duplicate…; J01 | FR08-a, FR08-b | covered |
| a5 two-factor sign-in | test_isolated: upgrade_to_reservation_user…requires_2fa, upgrade_rejects_wrong_code… | FR10-a..c | covered |
| a6 favorite, RSVP, comments | test_isolated: favorites_add_view_remove…, rsvp_comment_and_delete_own_only; test_restored: rsvp_transitions, comments_always_enabled | FR13-a..c, FR14-a,b, FR15-a..c, FR16-a,b | covered + restored |
| a7 profile preferences persist | test_isolated: preferences_save_validate_and_persist | FR12-a,b | covered |
| a8 hold, confirm, move, cancel | test_isolated: hold_confirm_and_list, edit_reservation_by_space_date_time, cancel_deletes_event… | FR20-a, FR22-a, FR23-a, FR24-a, FR25-a,b | covered |
| a9 two users race for a slot | test_isolated: second_user_cannot_take_held_slot; J03 | FR21-a,b, FR22-b | covered |
| a10 create and edit event | J05; test_restored: one_event_per_reservation_and_edit_visibility | FR26-a,b,c | covered + restored |
| a11 permissions | test_readonly: signed_out_requests_refused; test_isolated: general_user_cannot_hold_or_book, cannot_move_someone_elses…; test_restored: non_admins_refused_admin_routes, intruder_cannot_cancel | FR17-a..c, FR24-b, FR25-d, FR31-c | covered + restored |
| a12 admin actions | test_isolated: admin_creates_facility…, admin_slot_creation…, admin_cancels_reservation, admin_role_change…, admin_moderates_comment; test_restored: deactivated_space_hidden | FR28-a,c, FR29-a, FR30-a, FR31-a,b, FR32-a | covered + restored |
| a13 sign out | test_isolated: sign_in_renews_session_and_sign_out_ends_it; J13 | FR09-b,c,f | covered |

## test_regressions.py

| Legacy test | Current test | Subfeatures | Status |
|---|---|---|---|
| unbookable_slot_refused (past / CLOSED / OPEN_PLAY) | test_restored: closed_and_past_slots_refused; test_isolated: open_play_space_cannot_be_booked | FR20-b, FR29-c, FR03-b, FR05-c | restored. The closed slot is made by the admin UI; the past slot is a seeded one found through the admin list. |
| seed_past_slot_11 / seed_closed_slot_12 | same | FR20-b | restored (slot ids are looked up, not hard-coded) |
| seed_open_slot_13_bookable_by_user2 | test_isolated: hold_confirm_and_list (reserver = user2) | FR20-a, FR22-a | covered |
| started_reservation_cannot_move | test_restored: started_reservation_cannot_move | FR24-c | restored. **BLOCKED_ENVIRONMENT** on this DB: no seed reservation user has a started reservation, and the app cannot create one. |
| seed_ineligible_user_denied (user3, user6) | test_restored: seed_ineligible_user_refused | FR18-a | restored (all three routes) |
| each_eligibility_requirement (6 column edits) | test_restored: missing_billing_refused_then_setup_form_reserves; test_isolated: general_user_cannot_hold_or_book; J10 | FR18-b, FR17-b | partial. Billing and role are exercised through the app. Unverified e-mail, 2FA off and payment NULL cannot be produced without SQL, so they are **not restored**. |
| reservations_page_explains_ineligibility | test_restored: seed_ineligible_user_refused + missing_billing… (403 message contains "billing") | FR18-a,b | partial (message checked by API; the reservations.html link is not clicked) |
| availability_setup_form_then_reserve | test_restored: missing_billing_refused_then_setup_form_reserves | FR19-b | restored |
| availability_page_marks_past_slots | test_readonly: availability_page_hides_past_slots | FR03-a | covered (the page now hides past slots instead of labelling them) |
| admin_cancel_frees_slot | test_isolated: admin_cancels_reservation (now also asserts the slot reopens); J11 | FR30-a | covered (strengthened; the earlier version passed vacuously because of a str/int id mismatch) |
| reserved_status_cannot_be_written | test_restored: reserved_status_cannot_be_written | FR29-b | restored (both admin routes and create) |
| system_log_records_bookings / admin_changes / failed change not logged | test_restored: bookings_and_admin_changes_logged; test_isolated: log_viewer | FR32-c, FR32-d | **blocked: BLOCKED_SQL H-19** (no human-written statement reads SYSTEM_LOG) |
| admin_edit_does_not_run_stored_script (3 titles) | test_restored: stored_script_never_runs (3 titles × events, discussions, my-events, admin) | FR32-b | restored (extended to four pages and a comment body) |
| login_rejects_unsafe_next (6 targets) | test_isolated: login_rejects_offsite_next | FR09-d | covered |
| login_keeps_safe_next | test_restored: login_keeps_safe_next | FR09-e | restored |
| fremont_map_marker | test_restored: fremont_map_marker | FR06-c | restored |

## Not restorable without SQL (open items)

* Eligibility columns other than role and billing: `email_verified = FALSE`, `twofa_enabled = FALSE`, and a NULL payment method on an otherwise eligible user.
* SYSTEM_LOG contents (H-19).
* A started reservation for a known user (FR24-c), unless the seed or a human-written statement provides one.

The new image file checks (FR27-c, `ImageStoreCheck.java`) have no legacy counterpart.
