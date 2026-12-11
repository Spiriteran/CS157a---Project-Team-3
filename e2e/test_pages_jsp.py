"""Server-rendered pages of the Servlet/JSP migration (R6): My Events and Reservations.

Each page is checked for: the same address as before, no fetch() in the delivered HTML, every change made
through a CSRF-checked form followed by a redirect (Post/Redirect/Get), a forged token refused with 403 and
nothing changed, and the same authorization as the JSON route it replaces. Data-changing: isolated fixture
only. Contains no SQL."""
import re

import pytest

import flows

pytestmark = [pytest.mark.isolated]


@pytest.fixture
def new(clients, isolated_ready):
    return lambda: clients(isolated_ready)


def _html(c, path):
    r = c.context.request.get(c.base + path)
    assert r.status == 200, path
    return r.text()


def _status(p):
    return p.get_by_role("status").inner_text().strip()


@pytest.mark.FR26
@pytest.mark.sub("FR26-a", "FR26-c")
def test_my_events_create_edit_invite_by_form(new):
    host, guest = new(), new()
    flows.login_seed(host, "reserver")
    flows.register(guest)
    space = flows.reservable_space(host)
    slot = flows.open_slots(host, space["space_id"])[0]
    s, body = flows.book(host, space["space_id"], slot["slot_id"])
    assert s == 201, body
    rid = body["reservationId"]
    try:
        html = _html(host, "my-events.html")
        assert "fetch(" not in html and f'data-reservation-id="{rid}"' in html

        # forged token: refused, no event created
        token_free = host.context.request.post(host.base + "my-events.html", form={
            "action": "create", "reservationId": str(rid), "title": "forged", "visibility": "PUBLIC", "csrfToken": "x"})
        assert token_free.status == 403
        assert not [r for r in host.get("api/my-events")[1]["rows"] if r.get("title") == "forged"]

        title = f"jsp-event-{rid}"
        p = host.open("my-events.html")
        form = p.locator(f"form.event-form[data-reservation-id='{rid}']")
        form.get_by_test_id("event-title").fill(title)
        form.get_by_test_id("event-visibility").select_option("PRIVATE")
        form.get_by_test_id("event-create-btn").click()
        p.wait_for_load_state("load")
        assert p.url.endswith("my-events.html") and _status(p) == "Event saved."
        eid = flows.my_event_for(host, title)["event_id"]
        assert p.locator(f"#my-event-{eid} [data-testid=my-event-visibility]").inner_text() == "PRIVATE"

        p.get_by_test_id(f"event-edit-{eid}").click()
        p.get_by_test_id(f"edit-title-{eid}").fill(title + "-renamed")
        p.get_by_test_id(f"edit-visibility-{eid}").select_option("PUBLIC")
        p.get_by_test_id(f"edit-save-{eid}").click()
        p.wait_for_load_state("load")
        assert _status(p) == "Event saved."
        row = [r for r in host.get("api/my-events")[1]["rows"] if str(r.get("event_id")) == str(eid)][0]
        assert row["title"] == title + "-renamed" and row["visibility"] == "PUBLIC"

        p.get_by_test_id(f"invite-email-{eid}").fill(guest.email)
        p.get_by_test_id(f"invite-send-{eid}").click()
        p.wait_for_load_state("load")
        assert _status(p).startswith("Invited ")
        assert "INVITED" in p.get_by_test_id(f"participants-{eid}").inner_text()
        p.get_by_test_id(f"invite-email-{eid}").fill(guest.email)       # second invite: same refusal as the API
        p.get_by_test_id(f"invite-send-{eid}").click()
        p.wait_for_load_state("load")
        assert _status(p) == "That person is already invited or attending."
    finally:
        host.post("api/booking", {"action": "cancel", "reservationId": str(rid)})


@pytest.mark.FR20
@pytest.mark.FR22
@pytest.mark.FR23
@pytest.mark.sub("FR20-a", "FR22-a", "FR23-a")
def test_reservations_hold_confirm_move_cancel_by_form(new):
    c = new()
    flows.login_seed(c, "reserver")
    space = flows.reservable_space(c)
    sid = space["space_id"]
    slots = flows.open_slots(c, sid)
    assert len(slots) >= 2
    html = _html(c, f"reservations.html?space_id={sid}")
    assert "fetch(" not in html

    forged = c.context.request.post(c.base + "reservations.html", form={
        "action": "lock", "slotId": str(slots[0]["slot_id"]), "spaceId": str(sid), "csrfToken": "x"})
    assert forged.status == 403
    assert any(x["slot_id"] == slots[0]["slot_id"] for x in flows.open_slots(c, sid))

    p = c.open(f"reservations.html?space_id={sid}")
    p.get_by_test_id(f"hold-{slots[0]['slot_id']}").click()
    p.wait_for_load_state("load")
    assert _status(p) == "Slot held for five minutes."
    p.get_by_test_id("confirm-hold").click()
    p.wait_for_load_state("load")
    assert _status(p) == "Reservation confirmed."
    mine = [r for r in flows.my_reservations(c) if r["slot_id"] == slots[0]["slot_id"] and r["status"] == "CONFIRMED"]
    assert len(mine) == 1
    rid = mine[0]["reservation_id"]
    try:
        assert "CONFIRMED" in p.locator(f"[data-reservation-id='{rid}']").inner_text()

        p.get_by_test_id(f"edit-{rid}").click()
        p.select_option(f"[data-testid=edit-slot-{rid}]", str(slots[1]["slot_id"]))
        p.get_by_test_id(f"edit-save-{rid}").click()
        p.wait_for_load_state("load")
        assert _status(p) == "Reservation updated."
        assert [r for r in flows.my_reservations(c) if r["reservation_id"] == rid][0]["slot_id"] == slots[1]["slot_id"]

        p.get_by_test_id(f"cancel-{rid}").click()                      # confirm() is accepted by the client
        p.wait_for_load_state("load")
        assert any(t == "confirm" and "event" in m.lower() for t, m in c.dialogs)
        assert _status(p) == "Reservation cancelled."
        assert [r for r in flows.my_reservations(c) if r["reservation_id"] == rid][0]["status"] != "CONFIRMED"
        rid = None
    finally:
        if rid:
            c.post("api/booking", {"action": "cancel", "reservationId": str(rid)})


@pytest.mark.FR17
@pytest.mark.sub("FR17-b", "FR17-c")
def test_reservations_page_offers_general_user_no_booking_and_server_refuses(new):
    """FR17-c on this page too: a general user sees an upgrade note and no Hold buttons (the old static page
    showed them and refused on click). A hand-made post with a valid CSRF token is still refused (FR17-b)."""
    c = new()
    flows.login_seed(c, "general")
    sid = flows.reservable_space(c)["space_id"]
    slot = flows.open_slots(c, sid)[0]["slot_id"]
    p = c.open(f"reservations.html?space_id={sid}")
    p.get_by_test_id("upgrade-note").wait_for()
    assert p.locator("[data-testid^=hold-]").count() == 0
    token = re.search(r'name="csrfToken" value="([^"]+)"', _html(c, "events")).group(1)   # one token per session
    r = c.context.request.post(c.base + "reservations.html", form={
        "action": "lock", "slotId": str(slot), "spaceId": str(sid), "csrfToken": token}, max_redirects=0)
    assert r.status == 302
    p = c.page
    p.goto(r.headers["location"] if r.headers["location"].startswith("http") else c.base.split("/spaces-navigator/")[0] + r.headers["location"])
    assert _status(p) == "A reservation-user account is required."
    assert any(x["slot_id"] == slot for x in flows.open_slots(c, sid))


@pytest.mark.FR12
@pytest.mark.sub("FR12-a")
def test_profile_is_server_rendered_and_refuses_forged_forms(new):
    """profile.html is rendered by ProfilePageServlet: the account and saved preferences come with the page,
    there is no fetch(), and a form post with a wrong CSRF token changes nothing."""
    c = new()
    flows.register(c)
    c.login(c.email, flows.PASSWORD)
    html = _html(c, "profile.html")
    assert "fetch(" not in html and c.email in html
    before = c.get("api/user/preferences")[1]
    forged = c.context.request.post(c.base + "profile.html", form={
        "action": "preferences", "default_city_id": "2", "default_sport": "Tennis", "map_radius": "33",
        "notify_pref": "NONE", "calendar_view": "DAY", "csrfToken": "x"})
    assert forged.status == 403
    assert c.get("api/user/preferences")[1].get("map_radius") == before.get("map_radius")
    p = c.open("profile.html")
    p.get_by_test_id("pref-radius").fill("33")
    p.select_option("[data-testid=pref-sport]", "Tennis")
    p.get_by_test_id("save-btn").click()
    p.wait_for_load_state("load")
    assert p.get_by_test_id("pref-msg").inner_text() == "Preferences successfully saved!"
    after = c.get("api/user/preferences")[1]
    assert after["map_radius"] == 33 and after["default_sport"] == "Tennis"
    assert p.locator("[data-testid=pref-sport]").input_value() == "Tennis"
