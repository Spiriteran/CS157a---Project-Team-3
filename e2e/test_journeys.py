"""Fourteen cross-feature journeys. Each actor uses its own browser context. All change data,
so they run only against the isolated test database (BLOCKED_ENVIRONMENT otherwise)."""
import pytest

import flows
from conftest import SEED

pytestmark = [pytest.mark.isolated, pytest.mark.workflow]


@pytest.fixture
def new(clients, isolated_ready):
    return lambda: clients(isolated_ready)


def booked(c):
    space = flows.reservable_space(c)
    slot = flows.open_slots(c, space["space_id"])[0]
    s, body = flows.book(c, space["space_id"], slot["slot_id"])
    assert s == 201, body
    return space, slot, body["reservationId"]


@pytest.mark.FR01
@pytest.mark.FR08
@pytest.mark.FR12
@pytest.mark.FR13
def test_j01_guest_to_member(new):
    """J01: guest searches, registers, favorites a found space and saves preferences."""
    c = new()
    p = c.open("explore.html")
    p.get_by_test_id("search-q").fill("court")
    p.get_by_test_id("search-submit").click()
    space_id = p.get_by_test_id("search-row").first.get_attribute("data-space-id")
    flows.register(c)
    c.login(c.email, flows.PASSWORD)
    s, b = c.post("api/user/favorites", {"space_id": int(space_id)})
    assert b.get("added") == 1
    p = c.open("profile.html")
    p.select_option("[data-testid=pref-notify]", "SMS")
    p.get_by_test_id("save-btn").click()
    p.reload()
    p.wait_for_load_state("networkidle")
    assert p.locator("[data-testid=pref-notify]").input_value() == "SMS"


@pytest.mark.FR08
@pytest.mark.FR10
@pytest.mark.FR19
@pytest.mark.FR22
@pytest.mark.FR23
def test_j02_upgrade_then_book(new):
    """J02: register wanting reservations, upgrade with phone code, add billing, book, see it listed."""
    c = new()
    email, phone = flows.register(c, want_reservation=True)
    c.login(email, flows.PASSWORD)
    flows.upgrade(c, phone)
    space, slot, rid = booked(c)
    assert any(r["reservation_id"] == rid for r in flows.my_reservations(c))


@pytest.mark.FR20
@pytest.mark.FR21
@pytest.mark.FR22
@pytest.mark.sub("FR21-b")
def test_j03_two_users_race_one_slot(new):
    """J03: two reservation users try the same slot; exactly one reservation results."""
    a, b = new(), new()
    flows.login_seed(a, "reserver")
    flows.login_seed(b, "reserver2")
    space = flows.reservable_space(a)
    slot = flows.open_slots(a, space["space_id"])[0]
    ra = flows.book(a, space["space_id"], slot["slot_id"])
    rb = flows.book(b, space["space_id"], slot["slot_id"])
    assert sorted([ra[0], rb[0]]) == [201, 409]


@pytest.mark.FR04
@pytest.mark.FR07
@pytest.mark.FR14
@pytest.mark.FR15
@pytest.mark.FR26
def test_j04_public_event_community(new):
    """J04: host publishes an event; member RSVPs and comments; guest sees counts but no e-mails."""
    host, member, guest = new(), new(), new()
    flows.login_seed(host, "reserver")
    flows.login_seed(member, "general")
    space, slot, rid = booked(host)
    title = f"e2e-public-{rid}"
    flows.create_event(host, rid, title, "PUBLIC")
    eid = flows.my_event_for(host, title)["event_id"]
    member.post("api/events/rsvp", {"event_id": int(eid), "status": "GOING"})
    member.post("api/events/comments", {"event_id": int(eid), "body": "count me in"})
    s, parts = guest.get(f"api/events/participants?event_id={eid}")
    assert s == 200 and parts["rows"] and all("user_email" not in r for r in parts["rows"])


@pytest.mark.FR07
@pytest.mark.FR14
@pytest.mark.FR15
@pytest.mark.FR26
@pytest.mark.sub("FR26-a")
def test_j05_private_event_with_invitation(new):
    """J05: private event; invitee RSVPs and comments; stranger and guest see nothing."""
    host, invitee, stranger, guest = new(), new(), new(), new()
    flows.login_seed(host, "reserver")
    flows.login_seed(invitee, "general")
    flows.login_seed(stranger, "general2")
    space, slot, rid = booked(host)
    title = f"e2e-priv-{rid}"
    flows.create_event(host, rid, title, "PRIVATE")
    eid = flows.my_event_for(host, title)["event_id"]
    s, _ = host.post("api/events/invite", {"event_id": int(eid), "email": SEED["general"][0]})
    assert s == 201
    s, mine = invitee.get("api/events/mine")
    assert any(str(r["event_id"]) == str(eid) for r in mine["rows"])
    assert invitee.post("api/events/rsvp", {"event_id": int(eid), "status": "MAYBE"})[0] == 200
    assert invitee.post("api/events/comments", {"event_id": int(eid), "body": "thanks"})[0] in (200, 201)
    for c in (stranger, guest):
        assert c.get(f"api/events/comments?event_id={eid}")[0] == 404


@pytest.mark.FR25
@pytest.mark.FR26
@pytest.mark.FR22
def test_j06_cancel_reopens_slot_for_others(new):
    """J06: host cancels; the invitee loses the event; another user books the freed slot."""
    host, invitee, other = new(), new(), new()
    flows.login_seed(host, "reserver")
    flows.login_seed(invitee, "general")
    flows.login_seed(other, "reserver2")
    space, slot, rid = booked(host)
    title = f"e2e-cancel-{rid}"
    flows.create_event(host, rid, title, "PRIVATE")
    eid = flows.my_event_for(host, title)["event_id"]
    host.post("api/events/invite", {"event_id": int(eid), "email": SEED["general"][0]})
    assert host.post("api/booking", {"action": "cancel", "reservationId": str(rid)})[0] == 200
    assert invitee.get(f"api/events/detail?event_id={eid}")[0] == 404
    assert flows.book(other, space["space_id"], slot["slot_id"])[0] == 201


@pytest.mark.FR24
@pytest.mark.FR22
def test_j07_move_then_old_slot_rebooked(new):
    """J07: a reservation is moved; someone else books the slot it left."""
    a, b = new(), new()
    flows.login_seed(a, "reserver")
    flows.login_seed(b, "reserver2")
    space = flows.reservable_space(a)
    slots = flows.open_slots(a, space["space_id"])
    if len(slots) < 2:
        pytest.skip("BLOCKED_ENVIRONMENT: need two open slots in one space")
    s, body = flows.book(a, space["space_id"], slots[0]["slot_id"])
    s, _ = a.post("api/booking", {"action": "update", "reservationId": str(body["reservationId"]),
                                  "slotId": str(slots[1]["slot_id"]), "spaceId": str(space["space_id"])})
    assert s == 200
    assert flows.book(b, space["space_id"], slots[0]["slot_id"])[0] == 201


@pytest.mark.FR28
@pytest.mark.FR29
@pytest.mark.FR01
@pytest.mark.FR22
def test_j08_admin_adds_space_user_books_it(new):
    """J08: admin adds facility, space and slot; a reservation user finds it by search and books it."""
    admin, user = new(), new()
    flows.login_seed(admin, "admin")
    flows.login_seed(user, "reserver")
    tag = flows.unique_email("s")[4:12]
    s, f = admin.post("api/admin/facilities", {"city_id": 1, "name": f"E2E Fac {tag}", "address": "1 Way",
                                               "latitude": 37.33, "longitude": -121.88})
    s, sp = admin.post("api/admin/spaces", {"facility_id": f["facility_id"], "name": f"E2E Court {tag}",
                                            "space_type": "Tennis Court", "access_mode": "RESERVATION_ONLY", "price": 0})
    s, sl = admin.post("api/admin/slots", {"space_id": sp["space_id"], "start_time": "2027-07-01 09:00",
                                           "end_time": "2027-07-01 10:00", "status": "AVAILABLE"})
    assert s == 201
    s, found = user.get(f"api/spaces/search?q=E2E%20Court%20{tag}&available=1")
    assert [r["space_id"] for r in found["rows"]] == [str(sp["space_id"])]
    assert flows.book(user, sp["space_id"], sl["slot_id"])[0] == 201


@pytest.mark.FR31
@pytest.mark.FR09
@pytest.mark.FR22
def test_j09_promotion_takes_effect_without_relogin(new):
    """J09: admin promotes a signed-in general user; their next page shows reservation features."""
    user, admin = new(), new()
    flows.register(user)
    user.login(user.email, flows.PASSWORD)
    flows.login_seed(admin, "admin")
    s, users = admin.get("api/admin/users")
    uid = [u for u in users["rows"] if u["email"] == user.email][0]["user_id"]
    assert admin.post("api/admin/users/role", {"user_id": uid, "role_id": 2})[0] == 200
    p = user.open("home.html")
    p.get_by_test_id("nav-reservations").wait_for()


@pytest.mark.FR31
@pytest.mark.FR17
def test_j10_demotion_blocks_booking(new):
    """J10: admin demotes a reservation user; their next booking attempt is refused."""
    user, admin = new(), new()
    email, phone = flows.register(user)
    user.login(email, flows.PASSWORD)
    flows.upgrade(user, phone)
    flows.login_seed(admin, "admin")
    s, users = admin.get("api/admin/users")
    uid = [u for u in users["rows"] if u["email"] == email][0]["user_id"]
    admin.post("api/admin/users/role", {"user_id": uid, "role_id": 1})
    space = flows.reservable_space(user)
    slot = flows.open_slots(user, space["space_id"])[0]
    assert flows.book(user, space["space_id"], slot["slot_id"])[0] == 403


@pytest.mark.FR30
@pytest.mark.FR25
def test_j11_admin_cancels_reservation_with_event(new):
    """J11: admin cancels a reservation that has an event; the event is gone for everyone."""
    host, admin = new(), new()
    flows.login_seed(host, "reserver")
    flows.login_seed(admin, "admin")
    space, slot, rid = booked(host)
    title = f"e2e-admincancel-{rid}"
    flows.create_event(host, rid, title, "PUBLIC")
    eid = flows.my_event_for(host, title)["event_id"]
    s, out = admin.post("api/admin-console", {"action": "cancel_reservation", "reservationId": str(rid)})
    assert out.get("ok"), out
    assert host.get(f"api/events/detail?event_id={eid}")[0] == 404


@pytest.mark.FR32
@pytest.mark.FR15
def test_j12_moderation(new):
    """J12: member comments; admin removes it; the member no longer sees it after reload."""
    member, admin = new(), new()
    flows.login_seed(member, "general")
    flows.login_seed(admin, "admin")
    s, fr4 = member.get("api/fr?fr=4")
    eid = fr4["rows"][0]["event_id"]
    member.post("api/events/comments", {"event_id": int(eid), "body": "e2e j12"})
    cid = [c for c in member.get(f"api/events/comments?event_id={eid}")[1]["rows"] if c["body"] == "e2e j12"][-1]["comment_id"]
    admin.post("api/admin-console", {"action": "delete_comment", "commentId": str(cid)})
    p = member.open("events.html")
    p.get_by_test_id(f"comments-toggle-{eid}").click()
    p.wait_for_timeout(600)
    assert "e2e j12" not in p.locator(f"#comments-list-{eid}").inner_text()


@pytest.mark.FR09
@pytest.mark.FR10
@pytest.mark.sub("FR09-f")
def test_j13_sessions_are_independent_and_end_on_sign_out(new):
    """J13: the same account in two contexts; signing out in one leaves the other signed in."""
    a, b = new(), new()
    flows.login_seed(a, "reserver")
    flows.login_seed(b, "reserver")
    a.page.get_by_test_id("nav-signout").click()
    a.page.wait_for_load_state("networkidle")
    assert a.me() is None and b.me() is not None
    assert a.get("api/booking")[0] == 401


@pytest.mark.FR05
@pytest.mark.FR06
@pytest.mark.FR17
def test_j14_open_play_walk_up(new):
    """J14: from a map pin to an OPEN_PLAY space: walk-up note, no Reserve button, booking refused."""
    user = new()
    flows.login_seed(user, "reserver")
    s, fr5 = user.get("api/fr?fr=5")
    op = [r for r in fr5["rows"] if r["access_mode"] == "OPEN_PLAY"]
    if not op:
        pytest.skip("BLOCKED_ENVIRONMENT: no OPEN_PLAY space in test seed")
    p = user.open(f"availability.html?space_id={op[0]['space_id']}")
    p.get_by_test_id("open-play-note").wait_for()
    assert p.locator("[data-reserve]").count() == 0
    s, _ = user.post("api/booking", {"action": "lock", "slotId": "1", "spaceId": str(op[0]["space_id"])})
    assert s in (409, 400)
