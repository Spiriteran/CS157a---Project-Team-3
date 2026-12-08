"""Coverage restored from e2e/legacy_quarantine (see audit/LEGACY_COVERAGE_MATRIX.md).

The legacy tests set up state with agent-written SQL helpers (db.new_slot, db.add_reservation, ...).
These versions use only the application's pages and endpoints. Where a legacy case needs a
state the application cannot create (a past slot, a started reservation) it uses one already in
the seed, found through the admin endpoint, or reports BLOCKED_ENVIRONMENT.
"""
import datetime as dt
import pathlib
import random
import re
import subprocess

import pytest

import flows
from conftest import SEED

XSS_TITLES = ["');window.__xss=1;//", "<img src=x onerror=\"window.__xss=1\">", "&#39;);window.__xss=1;//"]
INELIGIBLE_SEED = {"user3": ("user3@example.com", "hashedpwd3"), "user6": ("user6@example.com", "hashedpwd7")}


@pytest.fixture
def guest(clients, readonly_base):
    return clients(readonly_base)


@pytest.fixture
def new(clients, isolated_ready):
    return lambda: clients(isolated_ready)


def parse_time(s):
    return dt.datetime.fromisoformat(str(s).replace("T", " ")[:19])


def admin_data(admin):
    s, data = admin.get("api/admin-console")
    assert s == 200, data
    return data


def fresh_slot(admin, space_id):
    """A new AVAILABLE slot on a random far-future date, created through the admin endpoint."""
    rng = random.Random()
    last = None
    for _ in range(20):
        day = dt.date.today() + dt.timedelta(days=400 + rng.randrange(2000))
        hour = 6 + rng.randrange(14)
        last = admin.post("api/admin/slots", {"space_id": int(space_id), "start_time": f"{day} {hour:02d}:00",
                                              "end_time": f"{day} {hour:02d}:45", "status": "AVAILABLE"})
        if last[0] == 201:
            return int(last[1]["slot_id"])
    raise AssertionError(f"could not create a fresh slot: {last}")


# ================================================================ readonly (guest, no writes)

@pytest.mark.readonly
@pytest.mark.FR06
@pytest.mark.sub("FR06-c")
def test_fremont_map_marker(guest):
    """Legacy test_fremont_map_marker: Fremont shows a pin that links to a space."""
    p = guest.open("explore.html")
    p.wait_for_function("document.querySelectorAll('#map-city option').length > 1")
    labels = p.locator("#map-city option").all_inner_texts()
    if "Fremont" not in labels:
        pytest.skip("BLOCKED_ENVIRONMENT: seed has no Fremont city")
    p.select_option("#map-city", label="Fremont")
    pin = p.get_by_test_id("map-pin").first
    pin.wait_for(timeout=10_000)
    assert "Fremont" in p.get_by_test_id("map-status").inner_text()
    pin.click()
    link = p.get_by_test_id("map-space-link").first
    link.wait_for()
    assert "availability.html?space_id=" in link.get_attribute("href")


@pytest.mark.readonly
@pytest.mark.FR06
@pytest.mark.sub("FR06-d")
def test_map_event_links_go_to_public_events(guest):
    """Map popups that list events link only to public events."""
    s, fr4 = guest.get("api/fr?fr=4")
    public = {str(r["event_id"]) for r in fr4["rows"]}
    p = guest.open("explore.html")
    pins = p.get_by_test_id("map-pin")
    pins.first.wait_for(timeout=10_000)
    seen = 0
    for i in range(pins.count()):
        pins.nth(i).dispatch_event("click")  # pins can overlap at city zoom
        p.wait_for_timeout(300)
        for link in p.get_by_test_id("map-event-link").all():
            href = link.get_attribute("href") or ""
            m = re.search(r"(\d+)$", href)
            assert m and m.group(1) in public, href
            seen += 1
    if not seen:
        pytest.skip("BLOCKED_ENVIRONMENT: no mapped space has a public event")


@pytest.mark.readonly
@pytest.mark.FR07
@pytest.mark.sub("FR07-e")
@pytest.mark.parametrize("page", ["reservations.html", "my-events.html", "favorites.html", "profile.html"])
def test_member_pages_send_guests_to_sign_in(guest, page):
    """A guest opening a member page is sent to login.html (same-site next) or shown only a
    sign-in prompt; no member data or member controls render."""
    p = guest.page
    p.goto(guest.base + page)
    p.wait_for_load_state("networkidle")
    if "login.html" in p.url:
        assert page in p.url
        return
    prompt = p.locator("main a[href^='login.html']")
    assert prompt.count() >= 1 and prompt.first.is_visible(), page
    member = p.locator("[data-testid=reservation-row], [data-testid^=billing], [data-testid^=pref-], [data-testid^=upgrade-]")
    assert not [i for i in range(member.count()) if member.nth(i).is_visible()], page


@pytest.mark.readonly
@pytest.mark.FR27
@pytest.mark.sub("FR27-c")
def test_image_file_validation():
    """ImageStore: real decoding (JPEG/PNG), WebP refused, 5 MB and pixel limits, path safety, cleanup.
    Runs src/test/java/.../ImageStoreCheck.java (no database)."""
    script = pathlib.Path(__file__).with_name("run_image_checks.sh")
    r = subprocess.run([str(script)], capture_output=True, text=True, timeout=300)
    assert r.returncode == 0 and "ALL IMAGE CHECKS PASSED" in r.stdout, r.stdout + r.stderr


# ================================================================ isolated (change data)

@pytest.mark.isolated
@pytest.mark.FR09
@pytest.mark.sub("FR09-e")
def test_login_keeps_safe_next(new):
    """Legacy test_login_keeps_safe_next."""
    c = new()
    p = c.open("login.html?next=favorites.html")
    p.get_by_test_id("login-email").fill(SEED["general2"][0])
    p.get_by_test_id("login-password").fill(SEED["general2"][1])
    p.get_by_test_id("login-submit-btn").click()
    p.wait_for_url("**/favorites.html", timeout=8000)


@pytest.mark.isolated
@pytest.mark.FR14
@pytest.mark.sub("FR14-b")
def test_rsvp_transitions(new):
    """GOING -> MAYBE -> DECLINED -> NONE, each read back; an unknown status is refused."""
    c = new()
    flows.login_seed(c, "general2")
    eid = c.get("api/fr?fr=4")[1]["rows"][0]["event_id"]
    for status in ("GOING", "MAYBE", "DECLINED"):
        s, body = c.post("api/events/rsvp", {"event_id": int(eid), "status": status})
        assert s == 200, body
        assert c.get(f"api/events/participants?event_id={eid}")[1].get("my_status") == status
    s, _ = c.post("api/events/rsvp", {"event_id": int(eid), "status": "NONE"})
    assert s == 200
    assert c.get(f"api/events/participants?event_id={eid}")[1].get("my_status") in (None, "", "NONE")
    s, _ = c.post("api/events/rsvp", {"event_id": int(eid), "status": "ATTENDING"})
    assert s == 400


@pytest.mark.isolated
@pytest.mark.FR15
@pytest.mark.sub("FR15-c")
def test_comments_always_enabled(new):
    """Decision Q-8: hosts cannot disable comments. No disable control exists; comments post."""
    host = new()
    flows.login_seed(host, "reserver")
    p = host.open("my-events.html")
    assert p.locator("[data-testid*=comments-disable], [data-testid*=comments-toggle-off]").count() == 0
    eid = host.get("api/fr?fr=4")[1]["rows"][0]["event_id"]
    s, body = host.post("api/events/comments", {"event_id": int(eid), "body": "e2e comments-on"})
    assert s in (200, 201), body


@pytest.mark.isolated
@pytest.mark.FR18
@pytest.mark.sub("FR18-a")
@pytest.mark.parametrize("who", ["user3"])
def test_seed_ineligible_user_refused(new, who):
    """Legacy test_seed_ineligible_user_denied + reservations page explains: 403 on all routes."""
    c = new()
    c.login(*INELIGIBLE_SEED[who])
    space = flows.reservable_space(c)
    slot = flows.open_slots(c, space["space_id"])[0]["slot_id"]
    assert c.post("api/reservations/lock", {"slot_id": int(slot), "space_id": int(space["space_id"])})[0] == 403
    assert c.post("api/booking", {"action": "lock", "slotId": str(slot), "spaceId": str(space["space_id"])})[0] == 403
    assert c.post("api/reservations", {"slot_id": int(slot), "space_id": int(space["space_id"])})[0] == 403
    assert str(slot) in {str(x["slot_id"]) for x in flows.open_slots(c, space["space_id"])}


@pytest.mark.isolated
@pytest.mark.FR18
@pytest.mark.FR19
@pytest.mark.sub("FR18-b", "FR19-b")
def test_missing_billing_refused_then_setup_form_reserves(new):
    """Legacy test_availability_setup_form_then_reserve: upgraded but no billing -> 403 and the
    setup form; saving billing on the form completes the reservation."""
    c = new()
    flows.register(c)
    c.login(c.email, flows.PASSWORD)
    p = c.open("profile.html#upgrade")
    p.get_by_test_id("upgrade-phone").fill(c.phone)
    p.get_by_test_id("upgrade-start").click()
    demo = p.get_by_test_id("upgrade-demo-code")
    demo.wait_for()
    p.get_by_test_id("upgrade-code").fill(re.search(r"\b(\d{4,6})\b", demo.inner_text()).group(1))
    p.get_by_test_id("upgrade-verify").click()
    p.get_by_test_id("billing-address").wait_for()
    assert c.me()["roleName"] == "RESERVATION_USER"
    space = max(c.get("api/spaces/search?available=1&booking=paid")[1]["rows"], key=lambda r: r["open_slots"])
    slot, other = [x["slot_id"] for x in flows.open_slots(c, space["space_id"])][:2]
    s, body = flows.book(c, space["space_id"], other)   # the hold is allowed; confirming a paid one is not
    assert s == 403 and "billing" in str(body).lower(), body
    p = c.open(f"availability.html?space_id={space['space_id']}")
    p.get_by_test_id(f"reserve-{slot}").click()
    p.get_by_test_id("elig-billing").wait_for()
    p.get_by_test_id("elig-billing").fill("1 Washington Sq, San Jose, CA 95192")
    p.get_by_test_id("elig-payment").fill("VISA-4242")
    p.get_by_test_id("elig-save").click()
    for _ in range(40):
        if any("confirmed" in m.lower() for _, m in c.dialogs):
            break
        p.wait_for_timeout(250)
    assert any("confirmed" in m.lower() for _, m in c.dialogs), c.dialogs
    assert int(slot) in {r["slot_id"] for r in flows.my_reservations(c)}
    assert str(slot) not in {str(x["slot_id"]) for x in flows.open_slots(c, space["space_id"])}


@pytest.mark.isolated
@pytest.mark.FR20
@pytest.mark.FR29
@pytest.mark.FR03
@pytest.mark.sub("FR20-b", "FR29-c", "FR03-b")
def test_closed_and_past_slots_refused(new):
    """Legacy test_unbookable_slot_refused / seed slots 11 and 12: admin closes a fresh slot; it
    leaves the open list, gets no Reserve button and is refused on every route. A past slot from
    the seed is refused the same way."""
    admin, user = new(), new()
    flows.login_seed(admin, "admin")
    flows.login_seed(user, "reserver")
    space = flows.reservable_space(user)
    sid = space["space_id"]
    slot = fresh_slot(admin, sid)
    s, body = admin.post("api/admin-console", {"action": "update_slot", "slotId": str(slot), "status": "CLOSED"})
    assert s == 200, body
    assert [r["status"] for r in admin_data(admin)["slots"] if str(r["slot_id"]) == str(slot)] == ["CLOSED"]
    targets = [slot]
    past = [r for r in admin_data(admin)["slots"]
            if r["status"] == "AVAILABLE" and parse_time(r["start_time"]) < dt.datetime.now()]
    if past:
        targets.append(int(past[0]["slot_id"]))
    for t in targets:
        assert str(t) not in {str(x["slot_id"]) for x in flows.open_slots(user, sid)}
        assert user.post("api/booking", {"action": "lock", "slotId": str(t), "spaceId": str(sid)})[0] in (404, 409)
        assert user.post("api/reservations/lock", {"slot_id": t, "space_id": int(sid)})[0] in (404, 409)
    p = user.open(f"availability.html?space_id={sid}")
    p.get_by_test_id("avail-slot").first.wait_for()
    assert p.locator(f"[data-reserve='{slot}']").count() == 0
    if not past:
        pytest.skip("BLOCKED_ENVIRONMENT: closed slot verified; seed has no past AVAILABLE slot for the past case")


@pytest.mark.isolated
@pytest.mark.isolated
@pytest.mark.FR18
@pytest.mark.sub("FR18-a")
def test_seed_user_without_billing_may_hold_but_not_confirm_a_paid_slot(new):
    """user6 is eligible except for billing: under D-18 the hold is allowed and a paid confirmation is refused."""
    c = new()
    c.login(*INELIGIBLE_SEED["user6"])
    space = max(c.get("api/spaces/search?available=1&booking=paid")[1]["rows"], key=lambda r: r["open_slots"])
    slot = flows.open_slots(c, space["space_id"])[0]["slot_id"]
    body = {"slot_id": int(slot), "space_id": int(space["space_id"])}
    assert c.post("api/reservations/lock", body)[0] in (200, 201)
    status, out = c.post("api/reservations", body)
    assert status == 403 and "billing" in str(out).lower(), out
    assert not any(r["slot_id"] == slot for r in flows.my_reservations(c))


@pytest.mark.FR24
@pytest.mark.sub("FR24-c")
def test_started_reservation_cannot_move(new):
    """A reservation whose slot has started cannot be moved. Deterministic since 2026-12-03: the test makes its
    own slot that starts about two minutes from now (admin API, which refuses past starts), books it, waits until
    it has started (database clock), then tries to move it. Historical version: looked for a started CONFIRMED
    seed reservation and skipped (BLOCKED_ENVIRONMENT) when earlier tests or the date had used it up."""
    import time
    admin, user = new(), new()
    flows.login_seed(admin, "admin")
    flows.login_seed(user, "reserver")
    start = (dt.datetime.now() + dt.timedelta(minutes=2)).replace(second=0, microsecond=0)
    made = None
    for sp in sorted(user.get("api/spaces/search?available=1")[1]["rows"], key=lambda r: -r["open_slots"]):
        s, body = admin.post("api/admin/slots", {"space_id": int(sp["space_id"]), "status": "AVAILABLE",
                                                 "start_time": start.strftime("%Y-%m-%d %H:%M"),
                                                 "end_time": (start + dt.timedelta(minutes=30)).strftime("%Y-%m-%d %H:%M")})
        if s == 201:
            made = (int(sp["space_id"]), body["slot_id"])
            break
    assert made, "could not create a test slot on any reservable space"
    space_id, slot_id = made
    s, booked = flows.book(user, space_id, slot_id)
    assert s == 201, booked
    time.sleep(max(0.0, (start - dt.datetime.now()).total_seconds()) + 5)
    others = [x["slot_id"] for x in flows.open_slots(user, space_id) if x["slot_id"] != slot_id]
    assert others, "need another open slot to move to"
    s, body = user.post("api/booking", {"action": "update", "reservationId": str(booked["reservationId"]),
                                        "slotId": str(others[-1]), "spaceId": str(space_id)})
    assert s == 409, body
    mine = [r for r in flows.my_reservations(user) if r["reservation_id"] == booked["reservationId"]][0]
    assert mine["slot_id"] == slot_id and mine["status"] == "CONFIRMED"


@pytest.mark.isolated
@pytest.mark.FR25
@pytest.mark.sub("FR25-d")
def test_intruder_cannot_cancel(new):
    """Another reservation user cannot cancel someone's reservation on either route."""
    a, b = new(), new()
    flows.login_seed(a, "reserver")
    flows.login_seed(b, "reserver2")
    space = flows.reservable_space(a)
    slot = flows.open_slots(a, space["space_id"])[0]
    s, body = flows.book(a, space["space_id"], slot["slot_id"])
    assert s == 201, body
    rid = body["reservationId"]
    assert b.post("api/booking", {"action": "cancel", "reservationId": str(rid)})[0] in (403, 404)
    assert b.post("api/reservations/cancel", {"reservation_id": int(rid)})[0] in (403, 404)
    assert [r["status"] for r in flows.my_reservations(a) if r["reservation_id"] == rid] == ["CONFIRMED"]
    a.post("api/booking", {"action": "cancel", "reservationId": str(rid)})


@pytest.mark.isolated
@pytest.mark.FR26
@pytest.mark.sub("FR26-b", "FR26-c")
def test_one_event_per_reservation_and_edit_visibility(new):
    """Legacy test_a10: second event on the same reservation refused; visibility edit persists."""
    host, other = new(), new()
    flows.login_seed(host, "reserver")
    flows.login_seed(other, "general2")
    space = flows.reservable_space(host)
    slot = flows.open_slots(host, space["space_id"])[0]
    s, body = flows.book(host, space["space_id"], slot["slot_id"])
    rid = body["reservationId"]
    title = f"e2e-edit-{rid}"
    s, out = flows.create_event(host, rid, title, "PUBLIC")
    assert s == 200, out
    s, _ = flows.create_event(host, rid, title + "-dup", "PUBLIC")
    assert s in (400, 409)
    eid = flows.my_event_for(host, title)["event_id"]
    assert str(eid) in {str(r["event_id"]) for r in other.get("api/fr?fr=4")[1]["rows"]}
    s, out = host.post("api/my-events", {"action": "update", "eventId": str(eid), "title": title,
                                         "description": "now private", "visibility": "PRIVATE"})
    assert s == 200, out
    assert flows.my_event_for(host, title)["visibility"] == "PRIVATE"
    assert str(eid) not in {str(r["event_id"]) for r in other.get("api/fr?fr=4")[1]["rows"]}
    assert other.get(f"api/events/detail?event_id={eid}")[0] == 404


@pytest.mark.isolated
@pytest.mark.FR28
@pytest.mark.sub("FR28-c")
def test_deactivated_space_hidden(new):
    """Admin creates then deactivates a space; it disappears from search and cannot be booked."""
    admin, guest = new(), new()
    flows.login_seed(admin, "admin")
    data = admin_data(admin)
    facility = data["facilities"][0]
    name = f"e2e-deact-{random.randrange(10**8)}"
    s, out = admin.post("api/admin-console", {"action": "create_space", "facilityId": str(facility["facility_id"]),
                                              "name": name, "spaceType": "COURT",
                                              "reservable": "true", "reservationFee": "5.00"})
    assert s == 200, out
    sid = [r["space_id"] for r in admin_data(admin)["spaces"] if r["space_name"] == name][0]
    assert name in str(guest.get(f"api/spaces/search?q={name}")[1])
    s, out = admin.post("api/admin-console", {"action": "deactivate_space", "spaceId": str(sid)})
    assert s == 200, out
    assert name not in str(guest.get(f"api/spaces/search?q={name}")[1])
    assert admin.post("api/admin-console", {"action": "deactivate_space", "spaceId": "999999999"})[0] == 404


@pytest.mark.isolated
@pytest.mark.FR29
@pytest.mark.sub("FR29-b")
def test_reserved_status_cannot_be_written(new):
    """Legacy test_reserved_status_cannot_be_written: RESERVED refused on both admin routes and on create."""
    admin, user = new(), new()
    flows.login_seed(admin, "admin")
    flows.login_seed(user, "reserver")
    sid = flows.reservable_space(user)["space_id"]
    slot = fresh_slot(admin, sid)
    assert admin.post("api/admin-console", {"action": "update_slot", "slotId": str(slot), "status": "RESERVED"})[0] == 400
    assert admin.post("api/admin/slots/status", {"slot_id": slot, "status": "RESERVED"})[0] == 400
    day = dt.date.today() + dt.timedelta(days=3000 + random.randrange(500))
    assert admin.post("api/admin/slots", {"space_id": int(sid), "start_time": f"{day} 10:00",
                                          "end_time": f"{day} 11:00", "status": "RESERVED"})[0] == 400
    assert [r["status"] for r in admin_data(admin)["slots"] if str(r["slot_id"]) == str(slot)] == ["AVAILABLE"]
    assert not [r for r in admin_data(admin)["slots"] if str(r["start_time"]).startswith(str(day))]


@pytest.mark.isolated
@pytest.mark.FR31
@pytest.mark.FR17
@pytest.mark.sub("FR31-c")
@pytest.mark.parametrize("who", ["general", "reserver"])
def test_non_admins_refused_admin_routes(new, who):
    """Legacy test_a11 permission matrix: non-admins get 403 on every admin route."""
    c = new()
    flows.login_seed(c, who)
    assert c.get("api/admin-console")[0] == 403
    assert c.get("api/admin/users")[0] == 403
    assert c.post("api/admin-console", {"action": "update_slot", "slotId": "1", "status": "CLOSED"})[0] == 403
    assert c.post("api/admin/slots", {"space_id": 1, "start_time": "2099-01-01 10:00", "end_time": "2099-01-01 11:00"})[0] == 403
    assert c.post("api/admin/users/role", {"user_id": 1, "role": "ADMIN"})[0] == 403


@pytest.mark.isolated
@pytest.mark.FR32
@pytest.mark.sub("FR32-b")
@pytest.mark.parametrize("title", XSS_TITLES)
def test_stored_script_never_runs(new, title):
    """Legacy test_admin_edit_does_not_run_stored_script, extended to every page that shows the title."""
    host, admin, viewer = new(), new(), new()
    flows.login_seed(host, "reserver")
    flows.login_seed(admin, "admin")
    flows.login_seed(viewer, "general2")
    space = flows.reservable_space(host)
    slot = flows.open_slots(host, space["space_id"])[0]
    s, body = flows.book(host, space["space_id"], slot["slot_id"])
    rid = body["reservationId"]
    s, out = flows.create_event(host, rid, title, "PUBLIC")
    assert s == 200, out
    eid = [r for r in host.get("api/my-events")[1]["rows"] if str(r.get("reservation_id")) == str(rid)][0]["event_id"]
    host.post("api/events/comments", {"event_id": int(eid), "body": title})
    pages = [(viewer, "events.html"), (viewer, "discussions.html"), (host, "my-events.html"), (admin, "admin.html")]
    try:
        for c, page in pages:
            p = c.open(page)
            p.wait_for_timeout(800)
            assert p.evaluate("window.__xss") is None, page
            assert p.locator("main img[src='x']").count() == 0, page
            assert title in p.locator("main").inner_text() or page == "discussions.html", page
    finally:
        host.post("api/booking", {"action": "cancel", "reservationId": str(rid)})



