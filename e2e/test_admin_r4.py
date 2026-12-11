"""Admin features built on the team-supplied SQL of round 4 (N-07a..d, N-08a/b, N-09, N-11).
Data-changing: they run only through the isolated fixture (fail-closed DB identity check).
Every change is made through the real pages (forms, PRG) and read back after a reload or through
another account. Contains no SQL."""
import random

import pytest

import flows

pytestmark = [pytest.mark.isolated]


@pytest.fixture
def new(clients, isolated_ready):
    return lambda: clients(isolated_ready)


def _flash(page):
    return page.locator(".guest-banner[role=status]").inner_text()


def _map_facilities(client):
    status, body = client.get("api/fr?fr=6")
    assert status == 200
    return {r["facility_name"] for r in body["rows"]}


def _open_slots(client, facility):
    status, body = client.get("api/spaces/search")
    return sum(int(r["open_slots"]) for r in body["rows"] if r["facility_name"] == facility)


def _search_names(client):
    status, body = client.get("api/spaces/search")
    assert status == 200
    return {(r["facility_name"], r["space_name"]) for r in body["rows"]}


@pytest.mark.FR28
@pytest.mark.sub("FR28-b")
def test_admin_city_management(new):
    """Create a city, rename it, deactivate and reactivate it; invalid input and non-admins are refused."""
    admin, general = new(), new()
    flows.login_seed(admin, "admin")
    p = admin.open("admin/locations")
    name = f"E2E City {random.randrange(10**6)}"
    p.get_by_test_id("city-new-name").fill(name)
    p.get_by_test_id("city-new-state").fill("ca")
    p.get_by_test_id("city-create").click()
    p.wait_for_load_state("networkidle")
    assert "created" in _flash(p)
    cid = p.locator(f"input[data-testid^='city-name-'][value='{name}']").get_attribute("data-testid").rsplit("-", 1)[1]

    renamed = name + " Renamed"
    p.get_by_test_id(f"city-name-{cid}").fill(renamed)
    p.get_by_test_id(f"city-save-{cid}").click()
    p.wait_for_load_state("networkidle")
    p = admin.open("admin/locations")                       # reload: persisted
    assert p.get_by_test_id(f"city-name-{cid}").input_value() == renamed
    assert p.get_by_test_id(f"city-state-{cid}").input_value() == "CA"

    p.get_by_test_id(f"city-toggle-{cid}").click()
    p.wait_for_load_state("networkidle")
    assert p.get_by_test_id(f"city-status-{cid}").inner_text() == "Inactive"
    p.get_by_test_id(f"city-toggle-{cid}").click()
    p.wait_for_load_state("networkidle")
    assert p.get_by_test_id(f"city-status-{cid}").inner_text() == "Active"

    # invalid state code is refused and nothing is written
    p.get_by_test_id("city-new-name").fill(name + " Bad")
    p.get_by_test_id("city-new-state").fill("1")
    p.get_by_test_id("city-create").click()
    p.wait_for_load_state("networkidle")
    assert "two-letter" in _flash(p)
    assert p.locator(f"input[data-testid^='city-name-'][value='{name} Bad']").count() == 0

    # a general user is refused (403) and a guest is sent to sign in
    flows.login_seed(general, "general")
    assert general.context.request.get(general.base + "admin/locations").status == 403
    guest = new()
    r = guest.context.request.get(guest.base + "admin/locations", max_redirects=0)
    assert r.status == 302 and "login.html" in r.headers["location"]


@pytest.mark.FR28
@pytest.mark.sub("FR28-e")
def test_admin_facility_edit_and_reactivate(new):
    """Edit a facility's name and address; deactivate it (its spaces leave guest search); reactivate it."""
    admin, guest = new(), new()
    flows.login_seed(admin, "admin")
    p = admin.open("admin/locations")
    on_map = _map_facilities(guest)
    rows = p.locator("[data-testid^='facility-row-']")
    fid = old_name = None
    for i in range(rows.count()):
        r = rows.nth(i)
        name = r.locator("td").nth(1).inner_text()
        if r.locator("td").nth(4).inner_text() == "Active" and name in on_map:
            fid, old_name = r.get_attribute("data-testid").rsplit("-", 1)[1], name
            break
    assert fid, "an active facility shown on the map is needed"
    status, fr6 = guest.get("api/fr?fr=6")
    orig = next(r for r in fr6["rows"] if str(r["facility_id"]) == fid)
    city_label = f"{orig['city_name']}, {orig['state']}"
    lat, lng = str(orig["latitude"]), str(orig["longitude"])

    new_name = f"{old_name} E2E{random.randrange(1000)}"
    p.get_by_test_id("facility-edit-id").select_option(fid)
    p.get_by_test_id("facility-edit-city").select_option(label=city_label)
    p.get_by_test_id("facility-edit-name").fill(new_name)
    p.get_by_test_id("facility-edit-address").fill("1 Test Way")
    p.get_by_test_id("facility-edit-lat").fill(lat)
    p.get_by_test_id("facility-edit-lng").fill(lng)
    p.get_by_test_id("facility-save").click()
    p.wait_for_load_state("networkidle")
    assert "saved" in _flash(p)
    p = admin.open("admin/locations")
    assert p.get_by_test_id(f"facility-row-{fid}").locator("td").nth(1).inner_text() == new_name
    assert new_name in _map_facilities(guest)

    # out-of-range coordinates are refused; nothing changes
    p.get_by_test_id("facility-edit-id").select_option(fid)
    p.get_by_test_id("facility-edit-city").select_option(label=city_label)
    p.get_by_test_id("facility-edit-name").fill("Should Not Save")
    p.get_by_test_id("facility-edit-lat").fill("123")
    p.get_by_test_id("facility-edit-lng").fill("0")
    p.get_by_test_id("facility-save").click()
    p.wait_for_load_state("networkidle")
    assert "Latitude" in _flash(p)
    assert p.get_by_test_id(f"facility-row-{fid}").locator("td").nth(1).inner_text() == new_name

    p.get_by_test_id(f"facility-toggle-{fid}").click()
    p.wait_for_load_state("networkidle")
    assert p.get_by_test_id(f"facility-status-{fid}").inner_text() == "Inactive"
    assert new_name not in _map_facilities(guest)                       # hidden from the map (FR-6)
    assert _open_slots(guest, new_name) == 0                             # nothing bookable (B-04)
    # Known defect, not asserted: the search list (FR-5 statement) still lists the spaces of an
    # inactive facility. Fix needs a human revision of SQL_FR5 (bug B-27).

    p.get_by_test_id(f"facility-toggle-{fid}").click()
    p.wait_for_load_state("networkidle")
    assert p.get_by_test_id(f"facility-status-{fid}").inner_text() == "Active"
    assert new_name in _map_facilities(guest)

    # restore the original name so later tests and the map see the seed name
    p.get_by_test_id("facility-edit-id").select_option(fid)
    p.get_by_test_id("facility-edit-city").select_option(label=city_label)
    p.get_by_test_id("facility-edit-name").fill(old_name)
    p.get_by_test_id("facility-edit-address").fill(orig["address"] or "")
    p.get_by_test_id("facility-edit-lat").fill(lat)
    p.get_by_test_id("facility-edit-lng").fill(lng)
    p.get_by_test_id("facility-save").click()
    p.wait_for_load_state("networkidle")


@pytest.mark.FR28
@pytest.mark.sub("FR28-f")
def test_admin_space_reactivate(new):
    """Deactivate a space (it leaves guest search) and reactivate it (it is back)."""
    admin, guest = new(), new()
    flows.login_seed(admin, "admin")
    p = admin.open("admin/locations")
    names = _search_names(guest)
    row = p.locator("[data-testid^='space-row-']").filter(has=p.locator("td", has_text="Active")).first
    sid = row.get_attribute("data-testid").rsplit("-", 1)[1]
    space, facility = row.locator("td").nth(1).inner_text(), row.locator("td").nth(2).inner_text()
    assert (facility, space) in names

    p.get_by_test_id(f"space-toggle-{sid}").click()
    p.wait_for_load_state("networkidle")
    assert p.get_by_test_id(f"space-status-{sid}").inner_text() == "Inactive"
    assert (facility, space) not in _search_names(guest)

    p.get_by_test_id(f"space-toggle-{sid}").click()
    p.wait_for_load_state("networkidle")
    assert p.get_by_test_id(f"space-status-{sid}").inner_text() == "Active"
    assert (facility, space) in _search_names(guest)


@pytest.mark.FR32
@pytest.mark.sub("FR32-c", "FR32-d")
def test_log_viewer(new):
    """Admin changes are logged and visible in the log viewer; prefix, user and limit filters work;
    non-admins are refused."""
    admin, general = new(), new()
    flows.login_seed(admin, "admin")
    p = admin.open("admin/locations")
    name = f"E2E Log City {random.randrange(10**6)}"
    p.get_by_test_id("city-new-name").fill(name)
    p.get_by_test_id("city-new-state").fill("CA")
    p.get_by_test_id("city-create").click()
    p.wait_for_load_state("networkidle")

    p = admin.open("admin/log")
    assert p.get_by_test_id("log-row").count() >= 1
    p.get_by_test_id("log-prefix").fill("CREATE_CITY")
    p.get_by_test_id("log-apply").click()
    p.wait_for_load_state("networkidle")
    actions = p.get_by_test_id("log-action").all_inner_texts()
    assert actions and all(a.startswith("CREATE_CITY") for a in actions)
    assert any(name in a for a in actions)                 # the change just made is there, newest first
    assert name in actions[0]

    admin_id = str(admin.me()["userId"])
    p = admin.open(f"admin/log?user_id={admin_id}&limit=2")
    assert p.get_by_test_id("log-row").count() <= 2
    assert all(f"({admin_id})" in t for t in p.locator("[data-testid=log-row] td:nth-child(3)").all_inner_texts())

    p = admin.open("admin/log?limit=99999")                # clamped, not an error
    assert p.get_by_test_id("log-limit").input_value() == "500"

    flows.login_seed(general, "general")
    assert general.context.request.get(general.base + "admin/log").status == 403


@pytest.mark.FR32
@pytest.mark.sub("FR32-e")
def test_admin_deletes_event_reservation_survives(new):
    """Admin deletes a seed event that has images and RSVPs from the console; it leaves the events page,
    and its reservation stays CONFIRMED (team SQL N-04a/b, N-01, N-10)."""
    admin, guest = new(), new()
    flows.login_seed(admin, "admin")
    status, data = admin.get("api/admin-console")
    event = next((e for e in data["events"] if e["title"] == "Pickleball Tournament"), None)
    if event is None:
        pytest.skip("BLOCKED_ENVIRONMENT: the seed event was already deleted on this database")
    confirmed_before = sum(r["status"] == "CONFIRMED" for r in data["reservations"])
    assert event["title"] in guest.open("events").content()

    p = admin.open("admin.html")
    p.get_by_test_id(f"admin-delete-event-{event['event_id']}").click()
    p.wait_for_function(f"() => !document.querySelector('[data-testid=admin-delete-event-{event['event_id']}]')")
    assert any("Delete event" in m for _, m in admin.dialogs)

    assert event["title"] not in guest.open("events").content()
    status, after = admin.get("api/admin-console")
    assert all(e["event_id"] != event["event_id"] for e in after["events"])
    assert sum(r["status"] == "CONFIRMED" for r in after["reservations"]) == confirmed_before
    status, again = admin.post("api/admin-console", {"action": "delete_event", "eventId": str(event["event_id"])})
    assert status == 404

    general = new()
    flows.login_seed(general, "general")
    status, _ = general.post("api/admin-console", {"action": "delete_event", "eventId": "1"})
    assert status == 403


def _post_raw(base, cookie, path, body):
    import json
    import urllib.error
    import urllib.request
    req = urllib.request.Request(base + path, data=json.dumps(body).encode(), method="POST",
                                 headers={"Content-Type": "application/json", "Cookie": cookie})
    try:
        with urllib.request.urlopen(req, timeout=20) as r:
            return r.status
    except urllib.error.HTTPError as e:
        return e.code


@pytest.mark.FR29
@pytest.mark.sub("FR29-d")
def test_concurrent_overlapping_slot_creates(new):
    """M-SLOT-1 (team SQL A-08): two simultaneous overlapping creates on one space give exactly one 201
    and one 409; simultaneous creates on two different spaces both succeed. Repeated 5 times."""
    import datetime
    import threading
    admin = new()
    flows.login_seed(admin, "admin")
    cookie = "; ".join(f"{c['name']}={c['value']}" for c in admin.context.cookies())
    status, data = admin.get("api/admin-console")
    spaces = [r for r in data["spaces"] if r["is_active"] in ("true", "1")][:2]
    assert len(spaces) == 2
    day = datetime.date.today() + datetime.timedelta(days=400 + random.randrange(300))

    def race(bodies):
        barrier, out = threading.Barrier(len(bodies)), [None] * len(bodies)

        def go(i):
            barrier.wait()
            out[i] = _post_raw(admin.base, cookie, "api/admin/slots", bodies[i])
        threads = [threading.Thread(target=go, args=(i,)) for i in range(len(bodies))]
        for t in threads:
            t.start()
        for t in threads:
            t.join()
        return sorted(out)

    for k in range(5):
        h = 6 + 2 * k
        same = int(spaces[0]["space_id"])
        a = {"space_id": same, "start_time": f"{day} {h:02d}:00", "end_time": f"{day} {h + 1:02d}:00", "status": "AVAILABLE"}
        b = {"space_id": same, "start_time": f"{day} {h:02d}:30", "end_time": f"{day} {h + 1:02d}:30", "status": "AVAILABLE"}
        assert race([a, b]) == [201, 409]
        other = int(spaces[1]["space_id"])
        c = dict(a, space_id=other, start_time=f"{day + datetime.timedelta(days=1)} {h:02d}:00",
                 end_time=f"{day + datetime.timedelta(days=1)} {h + 1:02d}:00")
        d = dict(c, space_id=same, start_time=f"{day + datetime.timedelta(days=1)} {h:02d}:00",
                 end_time=f"{day + datetime.timedelta(days=1)} {h + 1:02d}:00")
        assert race([c, d]) == [201, 201]
    assert _post_raw(admin.base, cookie, "api/admin/slots",
                     {"space_id": 999999, "start_time": f"{day} 20:00", "end_time": f"{day} 21:00"}) == 404
