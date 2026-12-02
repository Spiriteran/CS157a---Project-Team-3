"""Suite A: the existing features, as listed in the audit (A1-A13)."""
import re

import pytest
from playwright.sync_api import expect

from helpers import PASSWORD, book, unique_email, wait_until

PRIVATE_SEED_EVENT = "Corporate Retreat"


def test_a1_guest_search_details_and_availability(guest, new_user, db):
    space_id, name = db.new_space()
    booked, held, free = (db.new_slot(space_id) for _ in range(3))
    owner = new_user()
    db.add_reservation(owner.user_id, booked)
    db.add_lock(owner.user_id, held)

    page = guest.page
    page.goto("explore.html")
    page.fill("#city", "San Jose")
    page.fill("#type", "Basketball Court")
    page.get_by_role("button", name="Search", exact=True).click()
    expect(page.locator("#search-result")).to_contain_text("Central Park Gym")

    tile = page.locator("#spaces-result .tile", has_text=name)
    expect(tile).to_contain_text("$9")
    tile.locator("h3").click()
    expect(page.locator("#modal-body")).to_contain_text("Check availability")

    page.goto(f"availability.html?space_id={space_id}")
    rows = page.locator("#schedule .slot-row")
    expect(rows).to_have_count(3)
    expect(rows.filter(has_text="OCCUPIED")).to_have_count(2)
    expect(page.locator(f"button[data-reserve='{free}']")).to_be_visible()
    expect(page.locator("button[data-reserve]")).to_have_count(1)


def test_a2_guest_map(guest):
    page = guest.page
    page.goto("explore.html")
    expect(page.locator("#map-status")).to_contain_text(re.compile(r"[1-9]\d* mapped facilit\w+ in San Jose"))
    marker = page.locator("#city-map .facility-marker, #city-map .static-facility-marker").first
    marker.click()
    expect(page.locator("#city-map a[href^='availability.html?space_id=']").first).to_be_visible()


def test_a3_guest_events_and_discussions(guest, db):
    page = guest.page
    for path in ("events.html", "discussions.html"):
        page.goto(path)
        expect(page.get_by_text("Morning 5v5 Basketball").first).to_be_visible()
        expect(page.get_by_text(PRIVATE_SEED_EVENT)).to_have_count(0)

    before = db.count("SELECT COUNT(*) FROM `COMMENT`")
    assert guest.post("api/user/comments", {"event_id": 1, "body": "guest"})[0] == 401
    assert guest.post("api/user/rsvp", {"event_id": 1, "status": "GOING"})[0] == 401
    assert db.count("SELECT COUNT(*) FROM `COMMENT`") == before

    page.goto("my-events.html")
    expect(page).to_have_url(re.compile(r"login\.html\?next=my-events\.html"))


def test_a4_register_verify_and_sign_in(guest, client, db):
    page = guest.page
    email = unique_email("signup")
    page.goto("register.html")
    page.fill("#email", email)
    page.fill("#password", PASSWORD)
    page.fill("#confirm", PASSWORD)
    page.select_option("#role", "GENERAL_USER")
    page.click("#submit-btn")
    banner = page.locator("#demo-email-banner")
    expect(banner).to_contain_text(re.compile(r"\b\d{4}\b"))
    code = re.findall(r"\b\d{4}\b", banner.inner_text())[-1]

    status, body = client().post("api/auth/login", {"email": email, "password": PASSWORD})
    assert status == 403 and body["requiresEmailVerification"]

    page.fill("#email-code", "0000")
    page.click("#verify-btn")
    expect(page.locator("#status-box")).to_contain_text("not valid")
    page.fill("#email-code", code)
    page.click("#verify-btn")
    expect(page.locator("#verified-done")).to_be_visible()

    verified, stored = db.rows("SELECT email_verified, password_hash FROM `USER` WHERE email = %s", email)[0]
    assert verified == "1"
    assert stored.startswith("120000$") and PASSWORD not in stored
    client().login(email, PASSWORD)


def test_a5_two_factor_sign_in(guest, new_user):
    account = new_user()
    page = guest.page
    page.goto("login.html")
    page.fill("#email", account.email)
    page.fill("#password", PASSWORD)
    page.click("#submit-btn")
    expect(page.locator("#verify-2fa-form")).to_be_visible()
    code = page.input_value("#twofa-code")

    page.fill("#twofa-code", "0000")
    page.click("#verify-2fa-btn")
    assert guest.get("api/auth/me")[1]["authenticated"] is False

    page.fill("#twofa-code", code)
    page.click("#verify-2fa-btn")
    expect(page).to_have_url(re.compile(r"explore\.html"))
    expect(page.locator(".user-chip-name")).to_contain_text(account.email)


def test_a6_favorite_rsvp_and_comments(new_user, db):
    user = new_user("GENERAL_USER", eligible=False)
    space_id, name = db.new_space()
    page = user.page

    page.goto("explore.html")
    page.locator("#spaces-result .tile", has_text=name).get_by_role("button", name="Favorite").click()
    user.wait_dialog("Saved to your favorites")
    assert db.count("SELECT COUNT(*) FROM USER_FAVORITE WHERE user_id = %s AND space_id = %s",
                    user.user_id, space_id) == 1

    page.goto("events.html")
    card = page.locator("#event-card-1")
    card.get_by_role("button", name="Going", exact=True).click()
    expect(card.get_by_role("button", name="Leave")).to_be_visible()
    assert db.value("SELECT status FROM EVENT_PARTICIPANT WHERE user_id = %s AND event_id = 1",
                    user.user_id) == "GOING"

    card.locator(".discussion-toggle").click()
    for text in ("first e2e comment", "second e2e comment"):
        page.fill("#comment-input-1", text)
        card.get_by_role("button", name="Post").click()
        expect(page.locator("#comments-list-1")).to_contain_text(text)
    assert db.count("SELECT COUNT(*) FROM `COMMENT` WHERE user_id = %s", user.user_id) == 2


@pytest.mark.xfail(strict=True, reason="known defect outside fix/app: profile.html sends camelCase fields "
                                       "and expects 'success', but /api/user/preferences reads snake_case and returns 'ok'")
def test_a7_profile_preferences_persist(new_user, db):
    user = new_user("GENERAL_USER", eligible=False)
    page = user.page
    page.goto("profile.html")
    expect(page.locator("#auth-view")).to_be_visible()
    page.select_option("#pref-city", "2")
    page.select_option("#pref-sport", "Tennis")
    page.select_option("#pref-calendar", "WEEK")
    page.click("#save-btn")
    wait_until(user, lambda: db.count("SELECT COUNT(*) FROM PREFERENCE WHERE user_id = %s AND default_city_id = 2",
                                      user.user_id) == 1, "preferences were not saved")
    page.reload()
    expect(page.locator("#pref-sport")).to_have_value("Tennis")
    expect(page.locator("#pref-calendar")).to_have_value("WEEK")


def test_a8_hold_confirm_move_cancel(new_user, db):
    user = new_user()
    space_id, _ = db.new_space()
    first, second = db.new_slot(space_id), db.new_slot(space_id)
    page = user.page
    page.goto("reservations.html")
    page.wait_for_selector(f"#space option[value='{space_id}']", state="attached")
    page.select_option("#space", str(space_id))
    page.get_by_role("button", name="Show available slots").click()

    page.click(f"button[data-hold='{first}']")
    user.wait_dialog("Reservation confirmed")
    wait_until(user, lambda: db.confirmed_on(first) == 1, "slot was not booked")
    assert db.slot_status(first) == "AVAILABLE"
    assert db.locks_on(first) == 0
    reservation_id = int(db.value("SELECT reservation_id FROM RESERVATION WHERE slot_id = %s", first))

    page.fill(f"#new-slot-{reservation_id}", str(second))
    page.click(f"button[data-move='{reservation_id}']")
    wait_until(user, lambda: db.reservation(reservation_id)["slot_id"] == second, "reservation did not move")
    assert db.slot_status(first) == "AVAILABLE" and db.slot_status(second) == "AVAILABLE"
    expect(page.locator(f"button[data-hold='{first}']")).to_be_visible()

    page.click(f"button[data-cancel='{reservation_id}']")
    wait_until(user, lambda: db.reservation(reservation_id)["status"] == "CANCELLED", "not cancelled")
    expect(page.locator(f"button[data-hold='{second}']")).to_be_visible()
    assert db.slot_status(second) == "AVAILABLE"


def test_a9_two_users_race_for_a_slot(new_user, db):
    first, second = new_user(), new_user()
    slot = db.new_slot()
    assert first.post("api/reservations/lock", {"slot_id": slot})[0] == 201
    assert second.post("api/reservations/lock", {"slot_id": slot})[0] == 409
    assert second.post("api/booking", {"action": "lock", "slotId": slot})[0] == 409
    assert second.post("api/reservations", {"slot_id": slot})[0] == 409
    assert db.locks_on(slot) == 1

    db.rows("UPDATE SLOT_LOCK SET expires_at = NOW() - INTERVAL 1 MINUTE WHERE slot_id = %s", slot)
    status, body = first.post("api/reservations", {"slot_id": slot})
    assert status == 409 and "expired" in body["error"]
    book(second, db, slot)
    assert db.confirmed_on(slot) == 1


def test_a10_create_and_edit_event(new_user, guest, db):
    owner = new_user()
    reservation_id = book(owner, db, db.new_slot())
    title = "E2E Pickup " + owner.email[4:10]
    page = owner.page
    page.goto("my-events.html")
    form = page.locator(f".event-form[data-reservation-id='{reservation_id}']")
    form.locator("input[name=title]").fill(title)
    form.get_by_role("button", name="Create event").click()
    owner.wait_dialog("Event saved")

    guest.page.goto("events.html")
    expect(guest.page.get_by_text(title)).to_be_visible()

    owner.dialogs.clear()
    owner.answers = [title, "now hidden", "PRIVATE"]
    page.locator(".event-edit[data-title='%s']" % title).click()
    owner.wait_dialog("Event saved")
    assert db.value("SELECT visibility FROM EVENT WHERE reservation_id = %s", reservation_id) == "PRIVATE"
    guest.page.reload()
    expect(guest.page.get_by_text("Morning 5v5 Basketball").first).to_be_visible()
    expect(guest.page.get_by_text(title)).to_have_count(0)

    status, _ = owner.post("api/my-events", {"action": "create", "reservationId": str(reservation_id), "title": "again"})
    assert status == 409
    assert db.count("SELECT COUNT(*) FROM EVENT WHERE reservation_id = %s", reservation_id) == 1


def test_a11_permissions(guest, new_user, db):
    general = new_user("GENERAL_USER", eligible=False)
    slot = db.new_slot()
    assert guest.post("api/reservations/lock", {"slot_id": slot})[0] == 401
    assert guest.post("api/booking", {"action": "lock", "slotId": slot})[0] in (401, 403)
    assert general.post("api/reservations/lock", {"slot_id": slot})[0] == 403
    assert general.post("api/booking", {"action": "lock", "slotId": slot})[0] == 403
    assert general.get("api/admin-console")[0] == 403
    assert general.post("api/admin-console", {"action": "deactivate_space", "spaceId": 1})[0] == 403
    assert general.get("api/admin/users")[0] == 403
    assert db.locks_on(slot) == 0

    intruder = new_user()
    status, _ = intruder.post("api/my-events", {"action": "update", "eventId": "1", "title": "stolen"})
    assert status == 409
    assert db.value("SELECT title FROM EVENT WHERE event_id = 1") != "stolen"

    owner = new_user()
    reservation_id = book(owner, db, slot)
    assert intruder.post("api/booking", {"action": "cancel", "reservationId": reservation_id})[0] == 404
    intruder.post("api/reservations/cancel", {"reservation_id": reservation_id})
    assert db.reservation(reservation_id)["status"] == "CONFIRMED"


def test_a12_admin_actions(admin, new_user, db):
    page = admin.page
    page.goto("admin.html")
    expect(page.locator("#admin h2").first).to_have_text("Spaces")

    facility = "E2E Facility " + unique_email()[4:10]
    page.fill("input[name=cityId]", "1")
    page.locator("form").nth(0).locator("input[name=name]").fill(facility)
    page.get_by_role("button", name="Create facility").click()
    wait_until(admin, lambda: db.count("SELECT COUNT(*) FROM FACILITY WHERE name = %s", facility) == 1,
               "facility not created")
    facility_id = db.count("SELECT facility_id FROM FACILITY WHERE name = %s", facility)

    space = facility + " Court"
    form = page.locator("form").nth(1)
    form.locator("input[name=facilityId]").fill(str(facility_id))
    form.locator("input[name=name]").fill(space)
    form.locator("input[name=spaceType]").fill("Studio")
    form.get_by_role("button", name="Create space").click()
    wait_until(admin, lambda: db.count("SELECT COUNT(*) FROM SPACE WHERE name = %s", space) == 1,
               "space not created")
    space_id = db.count("SELECT space_id FROM SPACE WHERE name = %s", space)

    slot, booked = db.new_slot(space_id), db.new_slot(space_id)
    owner = new_user()
    reservation_id = book(owner, db, booked)
    status, body = owner.post("api/user/comments", {"event_id": 1, "body": "please moderate me"})
    assert status == 201, body
    comment_id = db.count("SELECT comment_id FROM `COMMENT` WHERE user_id = %s", owner.user_id)
    db.rows("INSERT INTO IMAGE (user_id, comment_id, file_path) VALUES (%s, %s, '/e2e.png')",
            owner.user_id, comment_id)
    page.reload()

    admin.answers = ["CLOSED"]
    page.click(f"button[data-action='slot'][data-id='{slot}']")
    wait_until(admin, lambda: db.slot_status(slot) == "CLOSED", "slot not closed")

    page.click(f"button[data-action='cancel'][data-id='{reservation_id}']")
    wait_until(admin, lambda: db.reservation(reservation_id)["status"] == "CANCELLED", "not cancelled")

    page.click(f"button[data-action='comment'][data-id='{comment_id}']")
    wait_until(admin, lambda: db.count("SELECT COUNT(*) FROM `COMMENT` WHERE comment_id = %s", comment_id) == 0,
               "comment not deleted")

    page.click(f"button[data-action='deactivate'][data-id='{space_id}']")
    wait_until(admin, lambda: db.value("SELECT is_active FROM SPACE WHERE space_id = %s", space_id) == "0",
               "space not deactivated")
    page.goto("explore.html")
    expect(page.locator("#spaces-result .tile", has_text="Indoor Court A")).to_be_visible()
    expect(page.locator("#spaces-result .tile", has_text=space)).to_have_count(0)


def test_a13_sign_out(new_user):
    user = new_user()
    page = user.page
    page.goto("reservations.html")
    page.get_by_role("button", name="Sign out").click()
    expect(page).to_have_url(re.compile(r"index\.html"))
    page.goto("reservations.html")
    expect(page.locator("#my-reservations")).to_contain_text("Sign in to manage reservations")
    page.goto("my-events.html")
    expect(page).to_have_url(re.compile(r"login\.html\?next=my-events\.html"))
    assert user.get("api/auth/me")[1]["authenticated"] is False
