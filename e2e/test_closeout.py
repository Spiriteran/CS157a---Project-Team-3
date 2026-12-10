"""D-18 paid access, D-19 account activation, email/phone change and comment editing. Data-changing, so it runs
only through the isolated fixture. Contains no SQL."""
import re
import uuid

import pytest

import flows

pytestmark = [pytest.mark.isolated]

# (access fee, reservable, reservation fee, expected category)
CASES = {
    "free-walkin": (0, False, 0, "Open play"),
    "paid-walkin": (4, False, 0, "Pay to play"),
    "free-free": (0, True, 0, "Free to reserve"),
    "paid-free": (4, True, 0, "Pay to play"),
    "free-paid": (0, True, 9, "Pay to play"),
    "paid-paid": (4, True, 9, "Pay to play"),
}


@pytest.fixture
def new(clients, isolated_ready):
    return lambda: clients(isolated_ready)


def _member(new):
    """A fresh reservation user with two-factor on and no billing details."""
    c = new()
    email, phone = flows.register(c)
    c.login(email, flows.PASSWORD)
    p = c.open("profile.html#upgrade")
    p.get_by_test_id("upgrade-phone").fill(phone)
    p.get_by_test_id("upgrade-start").click()
    demo = p.get_by_test_id("upgrade-demo-code")
    demo.wait_for()
    p.get_by_test_id("upgrade-code").fill(re.search(r"\b(\d{4,6})\b", demo.inner_text()).group(1))
    p.get_by_test_id("upgrade-verify").click()
    p.get_by_test_id("billing-address").wait_for()
    return c


def _admin(new):
    admin = new()
    flows.login_seed(admin, "admin")
    return admin


def _uid(admin, email):
    return int([u for u in admin.get("api/admin/users")[1]["rows"] if u["email"] == email][0]["user_id"])


@pytest.fixture
def spaces(new):
    """One space per D-18 combination, each with one future slot, made through the admin endpoints."""
    admin = _admin(new)
    tag = uuid.uuid4().hex[:6]
    facility = admin.post("api/admin/facilities", {"city_id": 1, "name": f"E2E Fees {tag}", "address": "1 Way",
                                                   "latitude": 37.33, "longitude": -121.88})[1]["facility_id"]
    made = {}
    for key, (access, reservable, fee, category) in CASES.items():
        status, space = admin.post("api/admin/spaces", {
            "facility_id": facility, "name": f"{tag} {key}", "space_type": "Court", "access_fee": access,
            "is_reservable": reservable, "reservation_fee": fee, "description": f"about {key}"})
        assert status == 201, space
        status, slot = admin.post("api/admin/slots", {"space_id": space["space_id"], "start_time": "2027-08-02 09:00",
                                                      "end_time": "2027-08-02 10:00", "status": "AVAILABLE"})
        assert status == 201, slot
        made[key] = (space["space_id"], slot["slot_id"], category)
    return tag, made


@pytest.mark.sub("FR01-f", "FR01-g", "FR02-b", "FR05-a", "FR06-e")
def test_fee_filters_and_labels(new, spaces):
    """Search, details and map classify all six combinations and filter on each fee independently."""
    tag, made = spaces
    guest = new()

    def names(query):
        rows = guest.get(f"api/spaces/search?q={tag}{query}")[1]["rows"]
        return {r["space_name"].split(" ", 1)[1] for r in rows}

    assert names("") == set(CASES)
    assert names("&access=free") == {k for k, v in CASES.items() if v[0] == 0}
    assert names("&access=paid") == {k for k, v in CASES.items() if v[0] > 0}
    assert names("&booking=none") == {"free-walkin", "paid-walkin"}
    assert names("&booking=free") == {"free-free", "paid-free"}
    assert names("&booking=paid") == {"free-paid", "paid-paid"}
    for key, (space_id, _, category) in made.items():
        row = guest.get(f"api/fr?fr=2&space_id={space_id}")[1]["rows"][0]
        assert row["category"] == category and row["description"] == f"about {key}", row

    p = guest.open("explore.html")
    p.get_by_test_id("search-q").fill(tag)
    p.get_by_test_id("search-booking").select_option("paid")
    p.get_by_test_id("search-submit").click()
    p.wait_for_function("document.querySelectorAll('[data-testid=search-row]').length === 2")
    p.wait_for_function(f"(() => {{ const t = document.querySelector('[data-testid=map-directory]').textContent;"
                        f" return t.includes('{tag} paid-paid') && !t.includes('{tag} free-free'); }})()")


@pytest.mark.sub("FR03-c", "FR05-d", "FR05-e", "FR05-f", "FR18-c", "FR22-c")
def test_billing_only_for_paid_reservations(new, spaces):
    """Walk-ins refuse booking; free reservations need no billing; a fee needs it, and an access fee never does."""
    _, made = spaces
    member = _member(new)
    for key in ("free-walkin", "paid-walkin"):
        assert flows.book(member, made[key][0], made[key][1])[0] == 409, key
    for key in ("free-free", "paid-free"):
        status, body = flows.book(member, made[key][0], made[key][1])
        assert status == 201, (key, body)

    space_id, slot_id, _ = made["free-paid"]
    p = member.open(f"availability.html?space_id={space_id}")
    assert "$9.00 to reserve" in p.get_by_test_id("access-summary").inner_text()
    p.get_by_test_id(f"reserve-{slot_id}").click()           # held, then refused at confirmation
    p.get_by_test_id("elig-billing").wait_for()
    p.get_by_test_id("elig-billing").fill("1 Washington Sq, San Jose, CA 95192")
    p.get_by_test_id("elig-payment").fill("VISA-4242")
    p.get_by_test_id("elig-save").click()
    for _ in range(40):
        if any(r["slot_id"] == slot_id for r in flows.my_reservations(member)):
            break
        p.wait_for_timeout(250)
    assert any(r["slot_id"] == slot_id for r in flows.my_reservations(member)), member.dialogs


@pytest.mark.sub("FR28-d")
def test_admin_edits_fee_attributes(new, spaces):
    """The admin page edits a space; a reservation fee on a walk-in space and negative fees are refused."""
    tag, made = spaces
    admin = _admin(new)
    space_id = made["free-walkin"][0]
    base = {"action": "update_space", "spaceId": str(space_id), "name": f"{tag} edited", "spaceType": "Court"}
    assert admin.post("api/admin-console", {**base, "reservable": "false", "reservationFee": "3"})[0] == 400
    assert admin.post("api/admin-console", {**base, "accessFee": "-1"})[0] == 400
    p = admin.open("admin.html")
    p.get_by_test_id(f"space-edit-{space_id}").click()
    p.get_by_test_id("edit-space-reservable").check()
    p.get_by_test_id("edit-space-reservation-fee").fill("3")
    with p.expect_response(lambda r: r.url.endswith("api/admin-console") and r.request.method == "POST") as reply:
        p.get_by_test_id("edit-space-save").click()
    assert reply.value.status == 200
    row = new().get(f"api/fr?fr=2&space_id={space_id}")[1]["rows"][0]
    assert row["reservable"] and row["reservation_fee"] == "3.00", row


@pytest.mark.FR31
def test_deactivate_and_reactivate_account(new, spaces):
    """D-19: a deactivated account loses its open session and cannot sign in; reactivating restores the same
    role and reservations. Administrators cannot deactivate themselves; others cannot deactivate anyone."""
    _, made = spaces
    member, admin = _member(new), _admin(new)
    assert flows.book(member, made["free-free"][0], made["free-free"][1])[0] == 201
    uid = _uid(admin, member.email)
    assert member.post("api/admin/users/active", {"user_id": uid, "active": False})[0] == 403
    assert admin.post("api/admin/users/active", {"user_id": _uid(admin, flows.SEED["admin"][0]), "active": False})[0] == 409

    p = admin.open("admin.html")
    p.get_by_test_id(f"user-active-{uid}").click()
    p.wait_for_function(f"document.querySelector('[data-testid=user-active-{uid}]').textContent === 'Reactivate'")
    assert member.get("api/booking")[0] == 401
    status, body = new().post("api/auth/login", {"email": member.email, "password": flows.PASSWORD})
    assert status == 403 and "deactivated" in str(body), (status, body)

    assert admin.post("api/admin/users/active", {"user_id": uid, "active": True})[0] == 200
    back = new()
    back.login(member.email, flows.PASSWORD)
    assert back.me()["roleName"] == "RESERVATION_USER"
    assert any(r["slot_id"] == made["free-free"][1] and r["status"] == "CONFIRMED" for r in flows.my_reservations(back))
    log = admin.open("admin/log").content()
    assert "DEACTIVATE_USER" in log and "REACTIVATE_USER" in log


@pytest.mark.FR31
def test_admin_changes_email_and_phone(new):
    """Duplicate and malformed values are refused; a changed email must be verified again."""
    user, admin = new(), _admin(new)
    email, _ = flows.register(user)
    user.login(email, flows.PASSWORD)
    uid = _uid(admin, email)
    assert user.get("api/auth/me")[1]["authenticated"] is True
    assert admin.post("api/admin/users/email", {"user_id": uid, "email": flows.SEED["admin"][0]})[0] == 409
    assert admin.post("api/admin/users/email", {"user_id": uid, "email": "not-an-email"})[0] == 400
    assert admin.post("api/admin/users/phone", {"user_id": uid, "phone": "12"})[0] == 400
    changed = flows.unique_email("changed")
    assert admin.post("api/admin/users/email", {"user_id": uid, "email": changed})[0] == 200
    assert admin.post("api/admin/users/phone", {"user_id": uid, "phone": "408-555-0142"})[0] == 200
    row = [u for u in admin.get("api/admin/users")[1]["rows"] if int(u["user_id"]) == uid][0]
    assert row["email"] == changed and row["phone_num"] == "408-555-0142" and not row["email_verified"], row
    assert "password" not in str(row).lower()
    assert user.get("api/auth/me")[1]["authenticated"] is False      # the open session ended
    s, body = new().post("api/auth/login", {"email": changed, "password": flows.PASSWORD})
    assert s == 403 and body.get("requiresEmailVerification"), body


@pytest.mark.FR32
def test_admin_edits_a_comment(new, spaces):
    """The admin page rewrites another user's comment; non-admins cannot."""
    _, made = spaces
    member, admin = _member(new), _admin(new)
    status, booked = flows.book(member, made["free-free"][0], made["free-free"][1])
    assert status == 201, booked
    title = f"E2E comment event {booked['reservationId']}"
    assert flows.create_event(member, booked["reservationId"], title)[0] < 300
    event_id = int(flows.my_event_for(member, title)["event_id"])
    assert member.post("api/events/comments", {"event_id": event_id, "body": "before edit"})[0] < 300
    comment = [c for c in admin.get("api/admin-console")[1]["comments"] if c["title"] == title][0]
    cid = comment["comment_id"]
    assert member.post("api/admin-console", {"action": "update_comment", "commentId": cid, "body": "x"})[0] == 403
    page = admin.open("admin.html")
    assert admin.post("api/admin-console", {"action": "update_comment", "commentId": cid, "body": "  "})[0] == 400
    assert admin.post("api/admin-console", {"action": "update_comment", "commentId": cid, "body": "after edit"})[0] == 200
    page.reload()
    page.get_by_test_id(f"admin-edit-comment-{cid}").wait_for()
    assert "after edit" in page.content()


@pytest.mark.sub("FR22-c")
def test_paid_hold_survives_a_refused_confirm_on_the_reservations_page(new, spaces):
    """The reservations page shows the fee, keeps the held slot after the refusal, and confirms once billing is saved."""
    _, made = spaces
    member = _member(new)
    space_id, slot_id, _ = made["paid-paid"]
    p = member.open(f"reservations.html?space_id={space_id}")
    p.get_by_test_id(f"hold-{slot_id}").click()
    assert "$9.00 to reserve" in p.get_by_test_id("held-fee").inner_text()
    p.get_by_test_id("confirm-hold").click()
    p.wait_for_load_state("networkidle")
    p.get_by_test_id("confirm-hold").wait_for()
    assert not any(r["slot_id"] == slot_id for r in flows.my_reservations(member))
    assert member.post("api/reservations/eligibility", {"billing_address": "1 Washington Sq, San Jose, CA 95192",
                                                        "payment_method_stub": "VISA-4242"})[0] == 200
    p.get_by_test_id("confirm-hold").click()
    p.wait_for_load_state("networkidle")
    assert any(r["slot_id"] == slot_id for r in flows.my_reservations(member))


@pytest.mark.FR03
def test_guest_notice_only_for_guests(new):
    """The "Guest view" notice shows to guests only, and no page names a database."""
    guest, member = new(), new()
    flows.login_seed(member, "general")
    for path in ("explore.html", "availability.html"):
        assert guest.open(path).locator(".guest-banner").count() == 1, path
        assert member.open(path).locator(".guest-banner").count() == 0, path
    for path in ("explore.html", "availability.html", "events", "discussions"):
        assert "city_recreation" not in guest.open(path).inner_text("body"), path
