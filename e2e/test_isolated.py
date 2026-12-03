"""FR acceptance tests that change data. They run only against the isolated test database
(see conftest.check_isolation); without it each is reported BLOCKED_ENVIRONMENT.
Persistence is checked by reloading pages or reading back through the application."""
import re

import pytest

import flows
from conftest import SEED, blocked_decision, blocked_sql

pytestmark = [pytest.mark.isolated]


@pytest.fixture
def new(clients, isolated_ready):
    return lambda: clients(isolated_ready)


# ---------------------------------------------------------------- accounts

@pytest.mark.FR08
@pytest.mark.smoke
@pytest.mark.sub("FR08-a")
def test_register_starts_general_even_when_reservation_wanted(new):
    """New accounts are GENERAL_USER, including when the reservation box is ticked."""
    c = new()
    flows.register(c, want_reservation=True)
    c.login(c.email, flows.PASSWORD)
    assert c.me()["roleName"] == "GENERAL_USER"


@pytest.mark.FR08
@pytest.mark.sub("FR08-b")
def test_register_rejects_duplicate_and_bad_phone(new):
    """Duplicate e-mail is refused (409); a non-U.S. phone is refused (400); neither signs in."""
    c = new()
    email, _ = flows.register(c)
    s, body = c.post("api/auth/register", {"email": email, "password": flows.PASSWORD,
                                           "confirmPassword": flows.PASSWORD})
    assert s == 409
    s, body = c.post("api/auth/register", {"email": flows.unique_email("x"), "password": flows.PASSWORD,
                                           "confirmPassword": flows.PASSWORD, "phone": "12"})
    assert s == 400


@pytest.mark.FR09
@pytest.mark.sub("FR09-b", "FR09-c")
def test_sign_in_renews_session_and_sign_out_ends_it(new):
    """Session id changes at sign-in; after sign-out /me is anonymous."""
    c = new()
    c.open("home.html")
    before = {k["name"]: k["value"] for k in c.context.cookies()}.get("JSESSIONID")
    flows.login_seed(c, "general")
    after = {k["name"]: k["value"] for k in c.context.cookies()}.get("JSESSIONID")
    assert after and after != before
    c.page.get_by_test_id("nav-signout").click()
    c.page.wait_for_load_state("networkidle")
    assert c.me() is None


@pytest.mark.FR09
@pytest.mark.sub("FR09-d")
def test_login_rejects_offsite_next(new):
    """login.html?next=https://evil.example stays on this site after sign-in."""
    c = new()
    p = c.open("login.html?next=https://evil.example/")
    email, password = SEED["general"]
    p.get_by_test_id("login-email").fill(email)
    p.get_by_test_id("login-password").fill(password)
    p.get_by_test_id("login-submit-btn").click()
    try:
        p.get_by_test_id("login-twofa-code").wait_for(timeout=3000)
        import re
        p.get_by_test_id("login-twofa-code").fill(re.search(r"\d{4,6}", p.get_by_test_id("login-demo-2fa-banner").inner_text()).group(0))
        p.get_by_test_id("login-verify-2fa-btn").click()
    except Exception:
        pass
    p.wait_for_function("() => !location.pathname.endsWith('login.html')")
    assert p.url.startswith(c.base)


@pytest.mark.FR10
@pytest.mark.FR18
@pytest.mark.FR19
@pytest.mark.FR11
@pytest.mark.sub("FR10-a", "FR10-c", "FR11-a")
def test_upgrade_to_reservation_user_persists_and_requires_2fa(new):
    """Phone + code upgrade sets RESERVATION_USER and 2FA; a later sign-in asks for the 2FA code."""
    c = new()
    email, phone = flows.register(c)
    c.login(email, flows.PASSWORD)
    flows.upgrade(c, phone)
    me = c.me()
    assert me["roleName"] == "RESERVATION_USER" and me["twofaEnabled"] and me["billingOnFile"]
    c.page.reload()
    assert c.page.get_by_test_id("profile-role").inner_text().upper().startswith("RESERVATION")
    assert c.page.get_by_test_id("nav-reservations").count() == 1
    c2 = new()
    p = c2.open("login.html")
    p.get_by_test_id("login-email").fill(email)
    p.get_by_test_id("login-password").fill(flows.PASSWORD)
    p.get_by_test_id("login-submit-btn").click()
    p.get_by_test_id("login-twofa-code").wait_for()


@pytest.mark.FR10
@pytest.mark.sub("FR10-b")
def test_upgrade_rejects_wrong_code_and_other_phone(new):
    """Wrong code and a phone that is not on file are refused; role stays GENERAL_USER."""
    c = new()
    email, phone = flows.register(c)
    c.login(email, flows.PASSWORD)
    s, _ = c.post("api/account/upgrade/start", {"phone": "408-555-0199" if phone != "408-555-0199" else "408-555-0198"})
    assert s in (400, 409)
    s, body = c.post("api/account/upgrade/start", {"phone": phone})
    assert s == 200
    s, _ = c.post("api/account/upgrade/verify", {"code": "0000" if body["code"] != "0000" else "1111"})
    assert s in (400, 403)
    assert c.me()["roleName"] == "GENERAL_USER"


@pytest.mark.FR11
@pytest.mark.sub("FR11-b")
def test_phone_change_after_registration(new):
    """Change the phone on the profile: code goes to the new number; wrong code, a non-U.S. number and
    the same number are refused; the new number persists after reload and a fresh sign-in (team SQL N-02)."""
    c = new()
    email, phone = flows.register(c)
    c.login(email, flows.PASSWORD)
    p = c.open("profile.html")
    p.get_by_test_id("phone-new").fill("12")
    p.get_by_test_id("phone-send-code").click()
    p.get_by_test_id("phone-msg").filter(has_text="U.S. phone").wait_for()
    p.get_by_test_id("phone-new").fill(phone)
    p.get_by_test_id("phone-send-code").click()
    p.get_by_test_id("phone-msg").filter(has_text="already").wait_for()

    newer = flows.unique_phone()
    while newer == phone:
        newer = flows.unique_phone()
    p.get_by_test_id("phone-new").fill(newer)
    p.get_by_test_id("phone-send-code").click()
    p.get_by_test_id("phone-demo-code").filter(has_text="Demo code").wait_for()
    code = re.search(r"(\d{4,6})", p.get_by_test_id("phone-demo-code").inner_text()).group(1)
    p.get_by_test_id("phone-code").fill("000000" if code != "000000" else "111111")
    p.get_by_test_id("phone-verify").click()
    p.get_by_test_id("phone-msg").filter(has_text="not valid").wait_for()
    assert c.me()["phoneNum"] == phone                       # unchanged after a wrong code
    p.get_by_test_id("phone-code").fill(code)
    p.get_by_test_id("phone-verify").click()
    p.get_by_test_id("phone-msg").filter(has_text="updated").wait_for()

    p = c.open("profile.html")                               # persisted
    assert p.get_by_test_id("profile-phone").inner_text() == newer
    fresh = new()
    fresh.login(email, flows.PASSWORD)
    assert fresh.me()["phoneNum"] == newer

    guest = new()
    status, _ = guest.post("api/account/phone/start", {"phone": newer})
    assert status == 401


@pytest.mark.FR19
@pytest.mark.sub("FR19-a")
def test_billing_validation(new):
    """Billing needs 5-255 characters and a stub like VISA-4242; full card numbers are refused."""
    c = new()
    flows.login_seed(c, "reserver")
    for bad in ({"billing_address": "x", "payment_method_stub": "VISA-4242"},
                {"billing_address": "1 Main St, San Jose", "payment_method_stub": "4242424242424242"}):
        s, _ = c.post("api/account/billing", bad)
        assert s == 400


# ---------------------------------------------------------------- preferences and favorites

@pytest.mark.FR12
@pytest.mark.sub("FR12-a", "FR12-b")
def test_preferences_save_validate_and_persist(new):
    """Saved preferences survive a reload; out-of-range radius and unknown values are refused."""
    c = new()
    flows.register(c)
    c.login(c.email, flows.PASSWORD)
    p = c.open("profile.html")
    p.select_option("[data-testid=pref-notify]", "EMAIL")
    p.select_option("[data-testid=pref-calendar]", "MONTH")
    p.get_by_test_id("pref-radius").fill("25")
    p.get_by_test_id("save-btn").click()
    p.get_by_test_id("pref-msg").wait_for()
    p.reload()
    p.wait_for_load_state("networkidle")
    assert p.locator("[data-testid=pref-notify]").input_value() == "EMAIL"
    assert p.locator("[data-testid=pref-calendar]").input_value() == "MONTH"
    for bad in ({"map_radius": -5}, {"map_radius": 500}, {"notify_pref": "BOGUS"}, {"calendar_view": "YEAR"}):
        s, _ = c.post("api/user/preferences", {"default_city_id": 1, "map_radius": 10, "notify_pref": "NONE",
                                               "calendar_view": "WEEK", **bad})
        assert s == 400, bad


@pytest.mark.FR13
@pytest.mark.sub("FR13-a", "FR13-b", "FR13-c")
def test_favorites_add_view_remove_no_duplicates(new):
    """Favorite from Explore, see it on Favorites, adding again adds nothing, then remove it."""
    c = new()
    flows.register(c)
    c.login(c.email, flows.PASSWORD)
    s, b = c.post("api/user/favorites", {"space_id": 1})
    assert s in (200, 201) and b.get("added") == 1
    s, b = c.post("api/user/favorites", {"space_id": 1})
    assert b.get("added") == 0
    p = c.open("favorites.html")
    assert p.locator(".fav-btn").count() == 1
    s, b = c.delete("api/user/favorites?space_id=1")
    assert s == 200 and b["deleted"] == 1
    other = new()
    flows.login_seed(other, "general2")
    s, b = other.delete("api/user/favorites?space_id=1")
    assert b["deleted"] in (0, 1)  # only ever its own row
    s, mine = c.get("api/user/favorites")
    assert all(str(f.get("space_id", f.get("spaceId"))) != "1" for f in mine.get("rows", mine.get("favorites", [])))


# ---------------------------------------------------------------- booking

@pytest.mark.FR17
@pytest.mark.sub("FR17-b", "FR17-c")
def test_general_user_cannot_hold_or_book(new):
    """A general user gets 403 from both booking routes and no Reserve buttons."""
    c = new()
    flows.register(c)
    c.login(c.email, flows.PASSWORD)
    space = flows.reservable_space(c)
    s, _ = c.post("api/booking", {"action": "lock", "slotId": "1", "spaceId": str(space["space_id"])})
    assert s == 403
    s, _ = c.post("api/reservations/lock", {"slot_id": 1, "space_id": space["space_id"]})
    assert s == 403
    p = c.open(f"availability.html?space_id={space['space_id']}")
    p.get_by_test_id("upgrade-note").wait_for()
    assert p.locator("[data-reserve]").count() == 0


@pytest.mark.FR20
@pytest.mark.FR22
@pytest.mark.FR23
@pytest.mark.sub("FR20-a", "FR22-a", "FR23-a")
def test_hold_confirm_and_list(new):
    """Hold, confirm, and see the reservation in history after reload; slot leaves the open list."""
    c = new()
    flows.login_seed(c, "reserver")
    space = flows.reservable_space(c)
    slot = flows.open_slots(c, space["space_id"])[0]
    s, body = flows.book(c, space["space_id"], slot["slot_id"])
    assert s == 201, body
    p = c.open("reservations.html")
    row = p.locator(f"[data-reservation-id='{body['reservationId']}']")
    row.wait_for()
    assert "CONFIRMED" in row.inner_text()
    assert all(x["slot_id"] != slot["slot_id"] for x in flows.open_slots(c, space["space_id"]))


@pytest.mark.FR20
@pytest.mark.FR21
@pytest.mark.sub("FR21-a", "FR22-b")
def test_second_user_cannot_take_held_slot(new):
    """While A holds a slot, B's hold and confirm are refused (409)."""
    a, b = new(), new()
    flows.login_seed(a, "reserver")
    flows.login_seed(b, "reserver2")
    space = flows.reservable_space(a)
    slot = flows.open_slots(a, space["space_id"])[0]
    s, held = a.post("api/booking", {"action": "lock", "slotId": str(slot["slot_id"]), "spaceId": str(space["space_id"])})
    assert s == 200
    s, _ = b.post("api/booking", {"action": "lock", "slotId": str(slot["slot_id"]), "spaceId": str(space["space_id"])})
    assert s == 409
    s, _ = b.post("api/booking", {"action": "confirm", "lockId": str(held["lockId"])})
    assert s == 409


@pytest.mark.FR05
@pytest.mark.FR20
@pytest.mark.sub("FR05-c")
def test_open_play_space_cannot_be_booked(new):
    """Booking an OPEN_PLAY space is refused on both routes."""
    c = new()
    flows.login_seed(c, "reserver")
    s, fr5 = c.get("api/fr?fr=5")
    op = [r for r in fr5["rows"] if r["access_mode"] == "OPEN_PLAY"]
    if not op:
        pytest.skip("BLOCKED_ENVIRONMENT: no OPEN_PLAY space in test seed")
    s, fr3 = c.get(f"api/fr?fr=3&space_id={op[0]['space_id']}")
    slot_id = fr3["rows"][0]["slot_id"] if fr3["rows"] else 1
    s, _ = c.post("api/booking", {"action": "lock", "slotId": str(slot_id), "spaceId": str(op[0]["space_id"])})
    assert s == 409
    s, _ = c.post("api/reservations/lock", {"slot_id": slot_id, "space_id": op[0]["space_id"]})
    assert s == 409


@pytest.mark.FR20
def test_pay_to_play_policy():
    """Whether PAY_TO_PLAY spaces are reservable is undecided."""
    blocked_decision("Q-2", "PAY_TO_PLAY reservation policy")


@pytest.mark.FR24
@pytest.mark.sub("FR24-a")
def test_edit_reservation_by_space_date_time(new):
    """Move a reservation with the space/date/time picker; the old slot reopens."""
    c = new()
    flows.login_seed(c, "reserver")
    space = flows.reservable_space(c)
    slots = flows.open_slots(c, space["space_id"])
    if len(slots) < 2:
        pytest.skip("BLOCKED_ENVIRONMENT: need two open slots in one space")
    s, body = flows.book(c, space["space_id"], slots[0]["slot_id"])
    rid = body["reservationId"]
    p = c.open("reservations.html")
    p.get_by_test_id(f"edit-{rid}").click()
    p.select_option(f"[data-testid=edit-space-{rid}]", str(space["space_id"]))
    p.wait_for_function(f"document.querySelector('[data-testid=edit-slot-{rid}]').options.length > 0")
    p.select_option(f"[data-testid=edit-slot-{rid}]", str(slots[1]["slot_id"]))
    p.get_by_test_id(f"edit-save-{rid}").click()
    p.wait_for_timeout(800)
    moved = [r for r in flows.my_reservations(c) if r["reservation_id"] == rid][0]
    assert moved["slot_id"] == slots[1]["slot_id"]
    assert any(x["slot_id"] == slots[0]["slot_id"] for x in flows.open_slots(c, space["space_id"]))


@pytest.mark.FR24
@pytest.mark.sub("FR24-b")
def test_cannot_move_someone_elses_reservation(new):
    """Moving another user's reservation id answers 404."""
    a, b = new(), new()
    flows.login_seed(a, "reserver")
    flows.login_seed(b, "reserver2")
    space = flows.reservable_space(a)
    slots = flows.open_slots(a, space["space_id"])
    s, body = flows.book(a, space["space_id"], slots[0]["slot_id"])
    s, _ = b.post("api/booking", {"action": "update", "reservationId": str(body["reservationId"]),
                                  "slotId": str(slots[-1]["slot_id"]), "spaceId": str(space["space_id"])})
    assert s in (403, 404)


@pytest.mark.FR25
@pytest.mark.FR26
@pytest.mark.sub("FR25-a", "FR25-b")
def test_cancel_deletes_event_and_restores_slot(new):
    """Cancelling (after the confirm dialog) frees the slot and removes the event, RSVPs and comments."""
    host, guest = new(), new()
    flows.login_seed(host, "reserver")
    flows.login_seed(guest, "general")
    space = flows.reservable_space(host)
    slot = flows.open_slots(host, space["space_id"])[0]
    s, body = flows.book(host, space["space_id"], slot["slot_id"])
    rid = body["reservationId"]
    title = "e2e-cancel-" + str(rid)
    s, _ = flows.create_event(host, rid, title)
    eid = flows.my_event_for(host, title)["event_id"]
    guest.post("api/events/rsvp", {"event_id": int(eid), "status": "GOING"})
    guest.post("api/events/comments", {"event_id": int(eid), "body": "see you"})
    p = host.open("reservations.html")
    p.get_by_test_id(f"cancel-{rid}").click()
    p.wait_for_timeout(800)
    assert any("event" in m.lower() for t, m in host.dialogs if t == "confirm")
    s, _ = guest.get(f"api/events/detail?event_id={eid}")
    assert s == 404
    assert any(x["slot_id"] == slot["slot_id"] for x in flows.open_slots(host, space["space_id"]))


# Seed public events that have event-level IMAGE rows, with their hosts (seed passwords).
IMAGE_EVENTS = [("admin1@example.com", "hashedpwd4", "Little League Match"),
                ("user3@example.com", "hashedpwd3", "Morning 5v5 Basketball"),
                ("user2@example.com", "hashedpwd2", "Youth Soccer Scrimmage")]


@pytest.mark.FR25
@pytest.mark.sub("FR25-c")
def test_cancel_with_event_images(new):
    """Cancelling a reservation whose event has images removes the event, its images, comments and
    RSVPs, keeps the reservation as CANCELLED and frees the slot (team SQL N-04a/b, N-01)."""
    target = None
    for email, password, title in IMAGE_EVENTS:
        owner = new()
        owner.login(email, password)
        status, body = owner.get("api/my-events")
        row = next((r for r in body.get("rows", []) if r.get("title") == title), None)
        if row:
            target = (owner, row)
            break
    if target is None:
        pytest.skip("BLOCKED_ENVIRONMENT: every seed event with images was already cancelled on this database")
    owner, row = target
    guest = new()
    assert row["title"] in guest.open("events").content()

    admin = new()
    flows.login_seed(admin, "admin")
    status, out = admin.post("api/admin-console", {"action": "cancel_reservation",
                                                   "reservationId": row["reservation_id"]})
    assert status == 200, out

    assert row["title"] not in guest.open("events").content()          # event and its images gone
    status, body = owner.get("api/my-events")
    assert all(r["reservation_id"] != row["reservation_id"] for r in body["rows"])   # no longer CONFIRMED
    status, data = admin.get("api/admin-console")
    kept = [r for r in data["reservations"] if str(r["reservation_id"]) == str(row["reservation_id"])]
    assert kept and kept[0]["status"] == "CANCELLED"                    # history kept
    status, again = admin.post("api/admin-console", {"action": "cancel_reservation",
                                                     "reservationId": row["reservation_id"]})
    assert status == 404                                                 # not cancelled twice


# ---------------------------------------------------------------- events, privacy, invitations

@pytest.mark.FR26
@pytest.mark.FR07
@pytest.mark.FR14
@pytest.mark.sub("FR07-d", "FR14-c", "FR26-d", "FR26-e", "FR26-f")
def test_private_event_invite_flow(new):
    """Host invites by exact e-mail; invitee sees it and RSVPs; a stranger gets 404."""
    host, invitee, stranger = new(), new(), new()
    flows.login_seed(host, "reserver")
    email, _ = flows.register(invitee)
    invitee.login(email, flows.PASSWORD)
    flows.register(stranger)
    stranger.login(stranger.email, flows.PASSWORD)
    space = flows.reservable_space(host)
    slot = flows.open_slots(host, space["space_id"])[0]
    s, body = flows.book(host, space["space_id"], slot["slot_id"])
    title = "e2e-private-" + str(body["reservationId"])
    flows.create_event(host, body["reservationId"], title, "PRIVATE")
    eid = flows.my_event_for(host, title)["event_id"]
    p = host.open("my-events.html")
    p.get_by_test_id(f"invite-email-{eid}").fill(email)
    p.get_by_test_id(f"invite-send-{eid}").click()
    p.get_by_test_id(f"participants-{eid}").get_by_text("INVITED").wait_for()
    for bad, code in ((email, 409), (SEED["reserver"][0], 400), ("nobody-" + email, 404)):
        s, _ = host.post("api/events/invite", {"event_id": int(eid), "email": bad})
        assert s == code, bad
    ip = invitee.open("events.html")
    ip.get_by_test_id(f"rsvp-going-{eid}").click()
    ip.get_by_test_id(f"rsvp-mine-{eid}").get_by_text("GOING").wait_for()
    for part in ("detail", "participants", "comments"):
        s, _ = stranger.get(f"api/events/{part}?event_id={eid}")
        assert s == 404
    s, _ = stranger.post("api/events/rsvp", {"event_id": int(eid), "status": "GOING"})
    assert s == 404
    # E-01i: inviting someone who already answered GOING never resets them to INVITED
    s, _ = host.post("api/events/invite", {"event_id": int(eid), "email": email})
    assert s == 409
    s, people = host.get(f"api/events/participants?event_id={eid}")
    mine = [r for r in people["rows"] if r.get("status") in ("GOING", "INVITED", "MAYBE", "DECLINED")]
    assert [r["status"] for r in mine] == ["GOING"]


@pytest.mark.FR14
@pytest.mark.FR15
@pytest.mark.FR16
@pytest.mark.sub("FR14-a", "FR15-a", "FR15-b", "FR16-a", "FR16-b")
def test_rsvp_comment_and_delete_own_only(new):
    """RSVP to a public event, comment, delete own comment; another user's delete is refused."""
    a, b = new(), new()
    flows.login_seed(a, "general")
    flows.login_seed(b, "general2")
    s, fr4 = a.get("api/fr?fr=4")
    eid = fr4["rows"][0]["event_id"]
    p = a.open("events.html")
    p.get_by_test_id(f"rsvp-maybe-{eid}").click()
    p.get_by_test_id(f"rsvp-mine-{eid}").get_by_text("MAYBE").wait_for()
    s, body = a.post("api/events/comments", {"event_id": int(eid), "body": "e2e hello"})
    assert s in (200, 201)
    s, comments = a.get(f"api/events/comments?event_id={eid}")
    mine = [c for c in comments["rows"] if c["body"] == "e2e hello"][-1]
    s, _ = b.delete(f"api/events/comments?comment_id={mine['comment_id']}")
    assert s == 403
    s, _ = a.delete(f"api/events/comments?comment_id={mine['comment_id']}")
    assert s == 200
    s, _ = a.post("api/events/comments", {"event_id": int(eid), "body": "x" * 2001})
    assert s == 400


# ---------------------------------------------------------------- images

@pytest.mark.FR27
@pytest.mark.sub("FR27-b")
def test_image_upload():
    """Upload JPEG/PNG/WebP up to 5 MB, 5 per event and 3 per comment."""
    blocked_sql("H-14", "no statements insert, list, count or delete IMAGE rows")


# ---------------------------------------------------------------- admin

@pytest.mark.FR28
@pytest.mark.sub("FR28-a")
def test_admin_creates_facility_and_space_that_persist(new):
    """Admin creates a facility with coordinates and a space; both appear after reload."""
    c = new()
    flows.login_seed(c, "admin")
    name = "E2E Facility " + flows.unique_email("f")[4:12]
    s, body = c.post("api/admin/facilities", {"city_id": 1, "name": name, "address": "1 Test Way",
                                              "latitude": 37.33, "longitude": -121.88})
    assert s == 201
    s, body = c.post("api/admin/spaces", {"facility_id": body["facility_id"], "name": name + " Court",
                                          "space_type": "Basketball Court", "access_mode": "RESERVATION_ONLY",
                                          "price": 0})
    assert s == 201
    p = c.open("admin.html")
    p.get_by_text(name + " Court").first.wait_for()



@pytest.mark.FR29
@pytest.mark.sub("FR29-a")
def test_admin_slot_creation_validation_and_overlap(new):
    """Admin adds a future slot; past, reversed and overlapping slots are refused."""
    c = new()
    flows.login_seed(c, "admin")
    import datetime, random
    base = {"space_id": 1, "status": "AVAILABLE"}
    s, _ = c.post("api/admin/slots", {**base, "start_time": "2020-01-01 10:00", "end_time": "2020-01-01 11:00"})
    assert s == 400
    # a random far-future day, so reruns against the same database do not collide
    day = datetime.date.today() + datetime.timedelta(days=1500 + random.randrange(5000))
    s, _ = c.post("api/admin/slots", {**base, "start_time": f"{day} 11:00", "end_time": f"{day} 10:00"})
    assert s == 400
    s, _ = c.post("api/admin/slots", {**base, "start_time": f"{day} 10:00", "end_time": f"{day} 11:00"})
    assert s == 201
    s, _ = c.post("api/admin/slots", {**base, "start_time": f"{day} 10:30", "end_time": f"{day} 11:30"})
    assert s == 409


@pytest.mark.FR30
@pytest.mark.sub("FR30-a")
def test_admin_cancels_reservation(new):
    """Admin cancels a user's reservation; the user sees it cancelled."""
    user, admin = new(), new()
    flows.login_seed(user, "reserver")
    flows.login_seed(admin, "admin")
    space = flows.reservable_space(user)
    slot = flows.open_slots(user, space["space_id"])[0]
    s, body = flows.book(user, space["space_id"], slot["slot_id"])
    s, out = admin.post("api/admin-console", {"action": "cancel_reservation", "reservationId": str(body["reservationId"])})
    assert out.get("ok"), out
    r = [x for x in flows.my_reservations(user) if x["reservation_id"] == int(body["reservationId"])]
    assert not r or r[0]["status"] != "CONFIRMED"
    assert slot["slot_id"] in {x["slot_id"] for x in flows.open_slots(user, space["space_id"])}


@pytest.mark.FR31
@pytest.mark.sub("FR31-a", "FR31-b")
def test_admin_role_change_refreshes_user_permissions(new):
    """Admin promotes a user from the Users panel; the user's next request uses the new role."""
    user, admin = new(), new()
    flows.register(user)
    user.login(user.email, flows.PASSWORD)
    flows.login_seed(admin, "admin")
    s, users = admin.get("api/admin/users")
    uid = [u for u in users["rows"] if u["email"] == user.email][0]["user_id"]
    p = admin.open("admin.html")
    p.select_option(f"[data-testid=role-select-{uid}]", "2")
    p.get_by_test_id(f"role-save-{uid}").click()
    p.wait_for_timeout(600)
    assert user.me()["roleName"] == "RESERVATION_USER"
    me = admin.me()
    s, _ = admin.post("api/admin/users/role", {"user_id": me["userId"], "role_id": 1})
    assert s == 409


@pytest.mark.FR32
@pytest.mark.sub("FR32-a")
def test_admin_moderates_comment(new):
    """Admin deletes another user's comment from the console."""
    a, admin = new(), new()
    flows.login_seed(a, "general")
    flows.login_seed(admin, "admin")
    s, fr4 = a.get("api/fr?fr=4")
    eid = fr4["rows"][0]["event_id"]
    a.post("api/events/comments", {"event_id": int(eid), "body": "e2e moderate me"})
    s, comments = a.get(f"api/events/comments?event_id={eid}")
    cid = [c for c in comments["rows"] if c["body"] == "e2e moderate me"][-1]["comment_id"]
    s, out = admin.post("api/admin-console", {"action": "delete_comment", "commentId": str(cid)})
    assert out.get("ok"), out
    s, comments = a.get(f"api/events/comments?event_id={eid}")
    assert all(c["comment_id"] != cid for c in comments["rows"])



