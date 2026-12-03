# Bug register — build `9fd82be` (WAR sha256 `8b6cdfe6…4dbe`)

Each bug from `AUDIT_BUNDLE.md` was re-checked on this build where that could be done without changing data. A re-check that needs a sign-in or a write is marked **unverified (H-13)**: the fix is in the code, but no test has exercised it.

| ID | Bug (audit ref) | FR | Fix in this branch | Re-check on this build | State |
|---|---|---|---|---|---|
| B-01 | Second sign-in/sign-up path `/api/user/login`, `/api/user/register` bypassed verification, 2FA and role rules (D1) | FR-09 | Routes answer 410; the SQL text is unchanged but unreachable | `test_insecure_legacy_auth_routes_disabled` PASS | **Fixed, verified** |
| B-02 | Guests read attendee e-mails of a PRIVATE event (P3) | FR-07 | `EventAccess` levels; 404 for no access; display names only | `test_guest_cannot_read_private_event_data`, `test_public_participants_hide_emails_from_guests` PASS | **Fixed, verified** |
| B-03 | RSVP and comments accepted on PRIVATE events (P3) | FR-07/14/15 | Requires PARTICIPANT/HOST/ADMIN access | Guest POSTs to `api/events/rsvp`, `api/events/comments`, `api/user/rsvp`, `api/user/comments` and `api/events/invite` → 401. A signed-in stranger is covered by `test_private_event_invite_flow` | Guest refusal verified; signed-in stranger **unverified (H-13)** |
| B-04 | Comments accepted on cancelled events (P7) | FR-15/25 | Cancelling now deletes the event, its comments and its participants | `test_cancel_deletes_event_and_restores_slot` | **Unverified (H-13)**; events with event-level images are refused until H-1 |
| B-05 | Preferences: page and API used different field names; no validation (`map_radius=-5`, `notify_pref=BOGUS`) (P10, old xfail A7) | FR-12 | Accepts snake or camel case; validates city, radius 1–50, sport, notify and calendar | `test_preferences_save_validate_and_persist` | **Unverified (H-13)**; the xfail was removed with the quarantined suite, not marked passing |
| B-06 | FR-3 returns past slots as AVAILABLE (P7) | FR-03 | Pages and search hide past slots in Java | `test_availability_page_hides_past_slots` PASS. The FR-3 endpoint itself still returns 1 past row for space 1 (query unchanged) | **Fixed in UI, verified**; query-level change is optional (H-20) |
| B-07 | Session role stale after an admin role change | FR-09/31 | `Authz.currentUser` reloads from DB per request | `test_admin_role_change_refreshes_user_permissions`, `test_j09` | **Unverified (H-13)** |
| B-08 | No session id renewal at sign-in (fixation) | FR-09 | `changeSessionId()` in `establishSession` | `test_sign_in_renews_session_and_sign_out_ends_it` | **Unverified (H-13)** |
| B-09 | Open redirect through `login.html?next=` | FR-09 | `Auth.safeNext` | In page: `https://evil.example/`, `//evil.example` and `javascript:` all → null; same-site paths kept | **Fixed, verified** (function level); the end-to-end test is unverified |
| B-10 | Client could choose its own role at sign-up | FR-08 | Server forces GENERAL_USER | `test_register_starts_general_even_when_reservation_wanted` | **Unverified (H-13)** |
| B-11 | Reservation edit asked for a raw slot id | FR-24 | Space, date and open-time picker | `test_edit_reservation_by_space_date_time` | **Unverified (H-13)** |
| B-12 | Booking routes could book OPEN_PLAY spaces; slot not checked against space | FR-05/20 | `requireReservableSpace` on both routes | `test_open_play_space_cannot_be_booked` | UI verified (no button); API **unverified (H-13)** |
| B-13 | `admin.html` could not create slots; no role UI | FR-29/31 | Slot form with Java time checks; users and roles panel | `test_admin_slot_creation_validation_and_overlap`, `test_admin_role_change…` | **Unverified (H-13)** |
| B-14 | Admin could demote themself | FR-31 | 409 on self-demotion | in `test_admin_role_change…` | **Unverified (H-13)** |
| B-15 | No login logging | FR-32 | LOGIN, LOGIN_FAILED (known e-mails only) and LOGIN_2FA through the existing `logAction` | needs a sign-in + log viewer (H-19) | **Unverified** |
| B-16 | Seed IMAGE rows point to missing files; three rows were uploaded by general users | FR-27 | none (seed data) | file listing shows no `/images/events/` | **Open → H-11** |
| B-17 | Seed SLOT_LOCK rows expired on 2026-09-30 | FR-20 | none (seed data) | — | **Open → H-11** (harmless) |
| B-18 | Seeded phones (`555-0001`) are not valid U.S. numbers, so seeded general users cannot upgrade | FR-10 | none | — | **Open → H-4 / H-11** |
| B-19 | Space details lack description, hours and rules | FR-02 | none (no columns) | — | **Open → schema decision (D-10)** |
| B-20 | Map shows no open/occupied state per pin | FR-06 | none | — | **Open (low)**; FR-3 per facility would be N+1 calls |
| B-21 | Search compares slot times with the JVM clock; DB `NOW()` is used for locks | FR-01/03 | none | JVM and MySQL are on the same host and timezone here | **Watch**: wrong if the servers run in different timezones |

New issues found in this session:

| ID | Issue | State |
|---|---|---|
| N-01 | The e2e suite took 5 min 20 s once and 46 s on other runs. The slow run happened while Tomcat was redeploying. | Watch |
| N-02 | Seed users `user6` and `user3` are RESERVATION_USER but have no billing (user3 also has no 2FA). They cannot book; this is correct behavior, but surprising in a demo. | Note for demo script |

## Found and fixed in the verification-gate pass (2026-12-02, app code only, no SQL changed)

| ID | Issue | FR | Fix | Test | State |
|---|---|---|---|---|---|
| B-22 | `POST /api/reservations/lock` checked slot/space before role, so a general user got 409 (and learned whether a slot belongs to a space) instead of 403 | FR-17 | `ReservationServlet.doPost`: role gate before any validation | `test_general_user_cannot_hold_or_book` | **Fixed, verified** |
| B-23 | `GET /api/discussions?event_id=N` returned each comment author's full e-mail to guests | FR-07 | `DiscussionServlet.comments`: authors mapped to `EventAccess.displayName` in Java; query text unchanged | `test_public_participants_hide_emails_from_guests` (extended) | **Fixed, verified** |
| B-24 | `POST /api/reservations/cancel` on someone else's reservation answered `200 {"updated":0}` (nothing was cancelled) | FR-25 | answers 404 like `/api/booking` cancel | `test_intruder_cannot_cancel` | **Fixed, verified** |
| B-25 | `reservations.html` showed an error box to guests instead of sending them to sign in | FR-07 | 401 → `login.html?next=reservations.html` | `test_member_pages_send_guests_to_sign_in` | **Fixed, verified** |
| B-26 | Image uploads were accepted on magic bytes alone; WebP accepted with no decoder | FR-27 | `ImageStore.requireDecodes`: full ImageIO decode, header pixel limit (40 MP); WebP refused (D-14) | `ImageStoreCheck` (17 checks) via `test_image_file_validation` | **Fixed (file layer); IMAGE rows still BLOCKED_SQL H-14** |
| T-01 | Test bug: `api/booking` returns ids as strings; tests compared them to the numeric `reservationId`. J02 and the edit test failed, and `test_admin_cancels_reservation` passed vacuously | — | `flows._ids` normalizes ids; the admin-cancel test now also checks that the slot reopens | J02, edit, admin cancel | **Fixed** |
| T-02 | Test bug: the slot-overlap test used a fixed date (2027-06-01), so it failed when re-run against the same database | — | random far-future date | `test_admin_slot_creation_validation_and_overlap` | **Fixed** |
| N-03 | `CommunityServlet` (`/api/community`, Andrew's) was dropped in agent merge `b9a5ae1`; `origin/main` pages still call it | — | none: superseded in `bradley-dev` by UserServlet/EventServlet | — | **Note** (see CONTRIBUTION_FINDINGS.md) |
| N-04 | The dev DB `city_recreation` now contains test users, slots, spaces, events and reservations from the approved dev-DB runs. Backups: `~/cs157a-backups/city_recreation_20261202_232100_pre_e2e.sql`, `…_232751_pre_devrun.sql` | — | restore from a backup before a demo if a clean seed is wanted | — | **Owner decision** |
