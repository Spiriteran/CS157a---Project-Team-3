"""Regression tests for the defects fixed on fix/app."""
import re
from urllib.parse import quote

import pytest
from playwright.sync_api import expect

from helpers import BASE_URL, PASSWORD, book, wait_until


def attempts(client, slot_id):
    """Hold and confirm the slot through both booking APIs; returns the four statuses."""
    return [
        client.post("api/reservations/lock", {"slot_id": slot_id})[0],
        client.post("api/booking", {"action": "lock", "slotId": slot_id})[0],
        client.post("api/reservations", {"slot_id": slot_id})[0],
    ]


def assert_slot_refused(user, db, slot_id):
    confirmed = db.confirmed_on(slot_id)
    assert attempts(user, slot_id) == [409, 409, 409]
    assert db.locks_on(slot_id) == 0

    # confirm must re-check the slot even when the caller somehow holds a live lock
    db.add_lock(user.user_id, slot_id)
    lock_id = db.count("SELECT lock_id FROM SLOT_LOCK WHERE slot_id = %s", slot_id)
    assert user.post("api/reservations", {"slot_id": slot_id})[0] == 409
    assert user.post("api/booking", {"action": "confirm", "lockId": lock_id})[0] == 409
    db.rows("DELETE FROM SLOT_LOCK WHERE slot_id = %s", slot_id)

    # move
    original = db.new_slot()
    reservation_id = book(user, db, original)
    status, body = user.post("api/booking", {"action": "update", "reservationId": reservation_id, "slotId": slot_id})
    assert status == 409, body
    assert db.reservation(reservation_id)["slot_id"] == original
    assert db.confirmed_on(slot_id) == confirmed

    space_id = db.count("SELECT space_id FROM TIME_SLOT WHERE slot_id = %s", slot_id)
    listed = user.get(f"api/booking?space_id={space_id}")[1]["slots"]
    assert str(slot_id) not in [str(s["slot_id"]) for s in listed]


@pytest.mark.parametrize("status,past", [("AVAILABLE", True), ("CLOSED", False), ("OPEN_PLAY", False)])
def test_unbookable_slot_refused(new_user, db, status, past):
    assert_slot_refused(new_user(), db, db.new_slot(status=status, past=past))


@pytest.mark.new_seed
def test_seed_past_slot_11_refused(new_user, db):
    assert_slot_refused(new_user(), db, 11)


@pytest.mark.new_seed
def test_seed_closed_slot_12_refused(new_user, db):
    assert_slot_refused(new_user(), db, 12)


@pytest.mark.new_seed
def test_seed_open_slot_13_bookable_by_user2(seed_user, db):
    user = seed_user("user2")
    reservation_id = book(user, db, 13)
    assert db.reservation(reservation_id)["status"] == "CONFIRMED"
    assert user.post("api/booking", {"action": "cancel", "reservationId": reservation_id})[0] == 200


def test_started_reservation_cannot_move(new_user, db):
    user = new_user()
    past, future = db.new_slot(past=True), db.new_slot()
    reservation_id = db.add_reservation(user.user_id, past)
    status, _ = user.post("api/booking", {"action": "update", "reservationId": reservation_id, "slotId": future})
    assert status == 409
    assert db.reservation(reservation_id)["slot_id"] == past


def assert_ineligible(user, db, owned_slot):
    slot, target = db.new_slot(), db.new_slot()
    assert attempts(user, slot) == [403, 403, 403]
    db.add_lock(user.user_id, slot)
    lock_id = db.count("SELECT lock_id FROM SLOT_LOCK WHERE slot_id = %s", slot)
    assert user.post("api/booking", {"action": "confirm", "lockId": lock_id})[0] == 403
    reservation_id = db.add_reservation(user.user_id, owned_slot)
    status, _ = user.post("api/booking", {"action": "update", "reservationId": reservation_id, "slotId": target})
    assert status == 403
    assert db.reservation(reservation_id)["slot_id"] == owned_slot
    assert db.confirmed_on(slot) == 0 and db.confirmed_on(target) == 0


@pytest.mark.parametrize("name", ["user3", "user6"])
def test_seed_ineligible_user_denied(seed_user, db, name):
    assert_ineligible(seed_user(name), db, db.new_slot())


@pytest.mark.parametrize("change", [
    "email_verified = FALSE",
    "twofa_enabled = FALSE",
    "billing_address = NULL",
    "billing_address = '   '",
    "payment_method_stub = NULL",
    "role_id = 1",
])
def test_each_eligibility_requirement(new_user, db, change):
    user = new_user()
    db.rows(f"UPDATE `USER` SET {change} WHERE user_id = {int(user.user_id)}")
    assert_ineligible(user, db, db.new_slot())


def test_reservations_page_explains_ineligibility(new_user, db):
    user = new_user(eligible=False)
    space_id, _ = db.new_space()
    slot = db.new_slot(space_id)
    page = user.page
    page.goto("reservations.html")
    page.wait_for_selector(f"#space option[value='{space_id}']", state="attached")
    page.select_option("#space", str(space_id))
    page.get_by_role("button", name="Show available slots").click()
    page.click(f"button[data-hold='{slot}']")
    expect(page.locator("#booking-msg")).to_contain_text("billing address")
    page.get_by_role("link", name="Finish reservation setup").click()
    expect(page.locator("#eligibility")).to_be_visible()
    assert db.locks_on(slot) == 0


def test_availability_setup_form_then_reserve(new_user, db):
    user = new_user(eligible=False)
    space_id, _ = db.new_space()
    slot = db.new_slot(space_id)
    page = user.page
    page.goto(f"availability.html?space_id={space_id}")
    page.click(f"button[data-reserve='{slot}']")
    expect(page.locator("#eligibility")).to_be_visible()
    assert db.confirmed_on(slot) == 0
    page.fill("#elig-billing", "1 Test Way")
    page.fill("#elig-payment", "TEST-CARD")
    page.get_by_role("button", name="Save & reserve").click()
    user.wait_dialog("Reservation confirmed")
    assert db.confirmed_on(slot) == 1


def test_availability_page_marks_past_slots(guest, db):
    space_id, _ = db.new_space()
    db.new_slot(space_id, past=True)
    future = db.new_slot(space_id)
    page = guest.page
    page.goto(f"availability.html?space_id={space_id}")
    expect(page.locator("#schedule .slot-row").filter(has_text="PAST")).to_have_count(1)
    expect(page.locator("button[data-reserve]")).to_have_count(1)
    expect(page.locator(f"button[data-reserve='{future}']")).to_be_visible()


def test_admin_cancel_frees_slot(admin, new_user, db):
    owner, other = new_user(), new_user()
    slot = db.new_slot()
    reservation_id = book(owner, db, slot)
    db.rows("UPDATE TIME_SLOT SET status = 'RESERVED' WHERE slot_id = %s", slot)  # legacy row
    db.add_lock(owner.user_id, slot)
    status, body = admin.post("api/admin-console", {"action": "cancel_reservation", "reservationId": reservation_id})
    assert status == 200, body
    assert db.reservation(reservation_id)["status"] == "CANCELLED"
    assert db.slot_status(slot) == "AVAILABLE"
    assert db.locks_on(slot) == 0
    book(other, db, slot)


def test_reserved_status_cannot_be_written(admin, db):
    slot = db.new_slot()
    assert admin.post("api/admin-console", {"action": "update_slot", "slotId": slot, "status": "RESERVED"})[0] == 400
    assert admin.post("api/admin/slots/status", {"slot_id": slot, "status": "RESERVED"})[0] == 400
    space_id, _ = db.new_space()
    status, _ = admin.post("api/admin/slots", {
        "space_id": space_id, "start_time": "2099-01-01 10:00:00",
        "end_time": "2099-01-01 11:00:00", "status": "RESERVED"})
    assert status == 400
    assert db.slot_status(slot) == "AVAILABLE"
    assert db.count("SELECT COUNT(*) FROM TIME_SLOT WHERE space_id = %s", space_id) == 0


def test_system_log_records_bookings(new_user, db):
    user = new_user()
    first, second = db.new_slot(), db.new_slot()
    mark = db.last_log_id()
    reservation_id = book(user, db, first)
    assert user.post("api/booking", {"action": "update", "reservationId": reservation_id, "slotId": second})[0] == 200
    assert user.post("api/booking", {"action": "cancel", "reservationId": reservation_id})[0] == 200
    mine = [action for uid, action in db.logs_since(mark) if uid == user.user_id]
    assert [a.split(":")[0] for a in mine] == ["BOOKING_CONFIRM", "BOOKING_MOVE", "BOOKING_CANCEL"], mine
    assert all(str(reservation_id) in a for a in mine), mine


def test_system_log_records_admin_changes(admin, db):
    slot = db.new_slot()
    mark = db.last_log_id()
    status, _ = admin.post("api/admin-console", {"action": "update_slot", "slotId": slot, "status": "CLOSED"})
    assert status == 200
    long_title = "T" * 150
    status, _ = admin.post("api/admin-console", {
        "action": "update_event", "eventId": 2, "title": long_title,
        "description": "d" * 400, "visibility": "PUBLIC"})
    assert status == 200
    logs = db.logs_since(mark)
    assert [uid for uid, _ in logs] == [admin.user_id] * 2
    assert logs[0][1].startswith("ADMIN_UPDATE_SLOT:") and f"slot_id={slot}" in logs[0][1]
    assert logs[1][1].startswith("ADMIN_UPDATE_EVENT:") and "event_id=2" in logs[1][1]
    assert db.count("SELECT CHAR_LENGTH(action) FROM SYSTEM_LOG ORDER BY log_id DESC LIMIT 1") == 255


def test_failed_admin_change_is_not_logged(admin, db):
    mark = db.last_log_id()
    assert admin.post("api/admin-console", {"action": "deactivate_space", "spaceId": 999999})[0] == 404
    assert db.logs_since(mark) == []


XSS_TITLES = [
    "');window.__xss=1;//",
    "<img src=x onerror=\"window.__xss=1\">",
    "&#39;);window.__xss=1;//",
]


@pytest.mark.parametrize("title", XSS_TITLES)
def test_admin_edit_does_not_run_stored_script(admin, new_user, db, title):
    owner = new_user()
    reservation_id = book(owner, db, db.new_slot())
    status, body = owner.post("api/my-events", {
        "action": "create", "reservationId": str(reservation_id),
        "title": title, "description": title, "visibility": "PUBLIC"})
    assert status == 200, body
    event_id = db.count("SELECT event_id FROM EVENT WHERE reservation_id = %s", reservation_id)
    owner.post("api/user/comments", {"event_id": event_id, "body": title})

    page = admin.page
    page.goto("admin.html")
    edit = page.locator(f"button[data-action='event'][data-id='{event_id}']")
    admin.answers = [False]  # cancel the title prompt
    edit.click()
    wait_until(admin, lambda: len(admin.dialogs) == 1, "edit prompt did not open")
    kind, _, default = admin.dialogs[0]
    assert (kind, default) == ("prompt", title)
    page.wait_for_timeout(300)
    assert page.evaluate("window.__xss") is None
    expect(page.locator("#admin [onclick]")).to_have_count(0)
    expect(page.locator("#admin img")).to_have_count(0)
    expect(page.locator("#admin")).to_contain_text(title)


@pytest.mark.parametrize("target", [
    "https://example.invalid/phish",
    "//example.invalid/phish",
    "/\\example.invalid/phish",
    "javascript:window.__xss=1",
    "/other-app/page.html",
    "../outside.html",
])
def test_login_rejects_unsafe_next(new_user, guest, target):
    account = new_user("GENERAL_USER", eligible=False)
    page = guest.page
    page.goto("login.html?next=" + quote(target, safe=""))
    page.fill("#email", account.email)
    page.fill("#password", PASSWORD)
    page.click("#submit-btn")
    expect(page).to_have_url(re.compile("^" + re.escape(BASE_URL) + r"explore\.html"))


def test_login_keeps_safe_next(new_user, guest):
    account = new_user("GENERAL_USER", eligible=False)
    page = guest.page
    page.goto("login.html?next=favorites.html")
    page.fill("#email", account.email)
    page.fill("#password", PASSWORD)
    page.click("#submit-btn")
    expect(page).to_have_url(BASE_URL + "favorites.html")


@pytest.mark.new_seed
def test_fremont_map_marker(guest):
    page = guest.page
    page.goto("explore.html")
    page.click(".map-city-buttons button[data-city='fremont']")
    expect(page.locator("#map-status")).to_contain_text("1 mapped facility in Fremont")
    page.locator("#city-map .facility-marker, #city-map .static-facility-marker").click()
    expect(page.locator("#city-map a[href='availability.html?space_id=11']")).to_be_visible()
