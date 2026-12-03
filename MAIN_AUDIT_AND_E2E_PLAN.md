# `main` audit and end-to-end test plan

Audited `origin/main` at `000e250` on 2026-12-02, run on Tomcat 11 against a temporary copy of `schema.sql`.

## Sources

| Source | Where | What it defines |
|---|---|---|
| `functional_requirements.sql` | tracked | Guest queries |
| `schema.sql`, `workbench_setup.sql`, `constraint_tests.sql` | tracked | Data model and constraints |
| `PROJECT_PLAN.md`, `db_model_design.md` | local only (git-ignored) | FR-1 to FR-6, business rules, CRUD matrix |
| `*_SQL_PROPOSAL.md`, `general_user_functional_requirements.sql` | `Bradley` branch / local | Per-role queries |
| Team 3 Proposal + Functional Requirements PDF, copy "(5)" | outside the repo (Downloads) | The full requirement list |

`main` itself tracks no prose documentation.

## 1. What `main` does

| Page | API | Behavior |
|---|---|---|
| `index.html` | `/api/auth` | Sign-in form and a **hard-coded** forum preview |
| `register.html`, `login.html` | `/api/auth` | Register, demo email code, sign in, demo 2FA for reservation accounts |
| `home.html` | `/api/home` | Up to 5 public events, filtered by default city if set |
| `explore.html` | `/api/fr` 1, 2, 5, 6; `/api/community` | Search by city and type, space details, access labels, map, add favorite |
| `availability.html` | `/api/fr` 3 | All slots for a space, including held and occupied |
| `events.html` | `/api/fr` 4; `/api/community` | Public events, "Join event" |
| `discussions.html` | `/api/discussions`, `/api/community` | Read threads, post comments |
| `favorites.html` | `/api/community` | List favorites |
| `profile.html` | `/api/profile` | Phone, billing address, five preferences |
| `reservations.html` | `/api/reservations` | 5-minute hold, confirm, move to another slot ID, cancel, history |
| `my-events.html` | `/api/my-events` | Create and edit one public or private event per reservation |
| `admin.html` | `/api/admin` | Create facility and space, deactivate space, set slot status, cancel reservation, edit event, delete comment |

## 2. Requirements coverage

Status: **Yes** works, **Partial**, **No** missing. "Run" means observed on the running app; "code" means read only.

### Guest

| Requirement | Status | Notes | Evidence |
|---|---|---|---|
| FR-1 Search and filter | Partial | City and type only; no availability filter; free-text inputs | run, code |
| FR-2 Space details | Partial | No description, hours or rules (no columns for them) | code |
| FR-3 Availability by slot | Partial | No date or time selection | run, code |
| FR-4 Public events only | Yes | Private event not listed; its discussion is empty | run |
| FR-5 Access labels and prices | Yes | | run |
| FR-6 Map | Partial | Fremont is empty (its facility has no space); map shows no open/occupied status | run |
| Cannot comment or edit | Yes | 401 | run |

### General user

| Requirement | Status | Notes | Evidence |
|---|---|---|---|
| Account with verified email | Yes (demo) | Unverified login gets 403; code is shown on screen | run |
| 2FA with U.S. phone | No | Registration takes no phone; general users get no 2FA | run |
| Manage profile and preferences | Partial | No validation: phone `abc` and notification `BOGUS` were saved; email and password cannot change | run |
| Preferences take effect | Partial | Only default city is used (Home) | code |
| Save favorites | Partial | Add and list; no remove in the UI | run, code |
| Join public events | Partial | `GOING` only; no leave or maybe; second join gets 409 | run |
| View participation history | No | | code |
| Comment on events | Partial | Post only; no edit or delete of own comment, no replies | run, code |
| Comments "if enabled" | No | No column or setting | code |
| Cannot reserve | Yes | 403 | run |

### Reservation (paid) user

| Requirement | Status | Notes | Evidence |
|---|---|---|---|
| Eligibility: verified email, 2FA, billing, payment | **No** | Booked with no billing address and no payment stub | run |
| Payment placeholder and format check | No | No payment field or step | code |
| Temporary lock, no double booking | Yes | Rival hold and rival confirm get 409 | run |
| Expired locks released | Partial | Cleared only when someone next tries that slot; queries ignore expired ones | code |
| Confirmation | Yes | | run |
| View, edit, cancel own | Partial | Edit means typing a raw slot ID | code |
| Only current or future slots | **No** | A 2026-10-01 slot was offered and booked on 2026-12-02 | run |
| One event per reservation, public or private | Yes | Second create gets 409 | run |
| Cannot edit others' events | Yes | 409 | run |
| Upload images with limits | No | `IMAGE` table exists; no code uses it | code |
| Invite participants (reach) | No | | code |

### Administrator

| Requirement | Status | Notes | Evidence |
|---|---|---|---|
| Cities: create, update, deactivate | No | | code |
| Facilities | Partial | Create only; no coordinates, so new ones never reach the map | run |
| Spaces | Partial | Create and deactivate; update has no UI; no reactivate | code |
| Time slots | Partial | Status change only; no create, delete or overlap check | run, code |
| Reservations | Partial | View and cancel; no edit or conflict resolution | run |
| Users, roles, account status | No | | run |
| Moderate events and comments | Partial | Edit events, delete comments; no event delete | run |
| Audit logs: record and view | **No** | `SYSTEM_LOG` stayed at its 10 seed rows | run |
| Sync failures, mock data updates | No | Listed in the PDF's admin diagram | code |

### Security

| Requirement | Status | Notes |
|---|---|---|
| Password hashing | Partial | PBKDF2 for new accounts; seed accounts compare plain strings |
| Prepared statements | Yes | |
| XSS protection | **No** | An event title ran script in the admin page when Edit was clicked (reproduced) |
| Safe redirects | No (code) | `auth.js` sends the browser to any `next=` value |
| HTTPS, secure cookies | No (code) | Nothing configured in the app |
| Session expiry | Default only | No app setting; Tomcat's default applies |
| Session ID renewal at login | No (code) | Session is reused |
| Logging of logins, bookings, admin changes | No | |

### Other defects

- Admin-cancelling a seeded reservation leaves its slot status `RESERVED`, so it stays unbookable.
- Home says "Suggested near San Jose" while listing Palo Alto and Cupertino events when no default city is set.
- All seeded slots are dated October 2026, now in the past.
- `PROJECT_PLAN.md` still says Tomcat 9 and `javax`.

## 3. Carry-over to the merged `Bradley` branch

Read from code, not re-tested there:

- `reservations.html` uses `BookingServlet`, which is `main`'s logic. It **bypasses the eligibility check** that `Bradley`'s `/api/reservations` enforces.
- `admin.html` is `main`'s page, so the script injection came with it.

## 4. E2E test design

Not yet implemented or run as a suite.

### Harness

- **Tool:** Playwright with pytest. Browser steps for user journeys, its request client for permission and race checks.
- **Database:** load `schema.sql` into a disposable database (rewrite the name first, since the script drops tables), then start Tomcat 11 with `DB_URL` pointing at it.
- **Data:** add slots relative to `NOW()` (tomorrow, yesterday, closed, overlapping). Create fresh users per test.
- **Codes:** read the demo email and 2FA codes from the page.
- **Assertions:** check the UI, then the database row.
- **Cache:** use a new browser context per test.

```text
e2e/
  conftest.py        # load DB, build WAR, start/stop Tomcat, fixtures
  seed_future.sql
  test_guest.py  test_general.py  test_reservation.py
  test_admin.py  test_security.py
```

```python
def test_hold_blocks_second_user(browser, make_user, future_slot, db):
    a, b = (make_user(browser, "RESERVATION_USER") for _ in range(2))
    for page in (a, b):
        page.goto("reservations.html")
        page.select_option("#space", str(future_slot.space_id))
        page.get_by_role("button", name="Show available slots").click()
    a.once("dialog", lambda d: d.dismiss())          # keep the hold, don't confirm
    a.get_by_role("button", name="Hold slot").first.click()
    with b.expect_event("dialog") as warning:
        b.get_by_role("button", name="Hold slot").first.click()
    assert "no longer available" in warning.value.message
    assert db.count("SLOT_LOCK", slot_id=future_slot.id) == 1
```

The selectors match `main`; the fixtures are to be written.

### Suite A: existing functionality (should all pass on `main`)

| ID | Journey | Key assertions |
|---|---|---|
| A1 | Guest searches, opens details, checks availability | Results, price and label; held and booked slots show Occupied |
| A2 | Guest uses the map | San Jose markers and popup link; Fremont shows an empty state |
| A3 | Guest views events and discussions | Private event absent; posting or joining redirects to login |
| A4 | Register, verify, sign in | Wrong code rejected; unverified blocked; password stored hashed |
| A5 | Reservation user signs in with 2FA | Wrong code rejected; menu shows name |
| A6 | General user favorites, joins, comments twice | One favorite row; one participant row; two comment rows |
| A7 | General user saves profile | Values persist after reload; Home follows default city |
| A8 | Hold, confirm, move, cancel | Row states correct; slot reopens |
| A9 | Two users race for a slot | One succeeds, one 409; expired hold can be retaken |
| A10 | Create and edit an event | Public appears; private hidden; second create refused |
| A11 | Permissions | General user cannot book; non-owner cannot edit; non-admin gets 403 |
| A12 | Admin actions | Create facility and space; deactivate hides space; close slot; cancel booking; delete comment |
| A13 | Sign out | Protected pages redirect to login |

### Suite B: all requirements implemented

Suite A plus these. Each fails on `main` today; mark them `xfail(strict=True)` so a newly working feature is noticed. Selectors and endpoints for unbuilt features are to be decided.

| ID | Scenario | Expected result |
|---|---|---|
| B1 | Filter by date, time and availability | Only matching spaces |
| B2 | Space details | Description, hours, rules |
| B3 | Map status | Open, occupied, closed, reservable per space; updates after a hold |
| B4 | Register with phone | Non-U.S. number rejected; 2FA required |
| B5 | Invalid preferences | Rejected, nothing saved |
| B6 | Preferences applied | Sport, radius, calendar view change what is shown; notification recorded |
| B7 | Unfavorite; RSVP maybe and leave; history | State and history correct |
| B8 | Edit and delete own comment; reply; comments disabled | Others' comments untouchable; disabled thread refuses posts |
| B9 | Book without billing, payment or 2FA | 403 on **every** booking endpoint |
| B10 | Invalid mock payment, or hold expires at payment | Not confirmed; slot released |
| B11 | Book or move into a past slot | Refused |
| B12 | Move reservation with a date and time picker | No raw IDs |
| B13 | Upload images | Allowed type and size saved; oversize, wrong type, renamed file refused |
| B14 | Invite to a private event | Only invitees see details |
| B15 | Admin manages cities, facilities, spaces, slots | Full create, update, deactivate; overlap rejected; new facility on map |
| B16 | Admin overrides availability over a booking | Reservation resolved and user view updated |
| B17 | Admin assigns role, suspends user | Takes effect on next request; suspended cannot sign in |
| B18 | Admin deletes event | Comments and participants handled |
| B19 | Audit log | Logins, bookings and admin changes appear and are viewable |
| B20 | Stored script in every text field | Never executes, including admin dialogs |
| B21 | `login.html?next=` external or `javascript:` value | Stays on the app |
| B22 | Session | ID changes at login; expires when idle; cookie flags and HTTPS |

Sync-failure review and mock-data management (admin diagram) need a written behavior before they can be tested.

### Run order

1. `constraint_tests.sql` checks (database rules).
2. API permission and race tests (fast).
3. Browser journeys.
