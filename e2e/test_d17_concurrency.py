"""D-17 (revised) demotion policy and the locking statements R-02 rev 2 / R-08a.

Data-changing: isolated fixture only. Contains no SQL. Races use parallel HTTP requests that carry the
browser sessions' cookies (Playwright's sync API cannot be shared between threads). Race results are
timing evidence; the lock behavior itself is shown deterministically by the row locks described in docs/DATABASE.md."""
import concurrent.futures as cf

import pytest
import requests

import flows

pytestmark = [pytest.mark.isolated]


@pytest.fixture
def new(clients, isolated_ready):
    return lambda: clients(isolated_ready)


def _http(client):
    """A requests.Session sharing the client's cookies (same signed-in session)."""
    s = requests.Session()
    for c in client.context.cookies():
        s.cookies.set(c["name"], c["value"], path=c.get("path", "/"))
    return s


def _post(session, base, path, body):
    r = session.post(base + path, json=body, timeout=30)
    try:
        return r.status_code, r.json()
    except ValueError:
        return r.status_code, {"raw": r.text}


def _reservation_user(new):
    u = new()
    flows.register(u)
    u.login(u.email, flows.PASSWORD)
    flows.upgrade(u, u.phone)
    assert u.me()["roleName"] == "RESERVATION_USER"
    return u


def _user_id(admin, email):
    s, users = admin.get("api/admin/users")
    return [r for r in users["rows"] if r["email"] == email][0]["user_id"]


def _set_role(admin, uid, role_id):
    return admin.post("api/admin/users/role", {"user_id": uid, "role_id": role_id})


def _two_free_slots(client):
    space = flows.reservable_space(client)
    slots = flows.open_slots(client, space["space_id"])
    assert len(slots) >= 2, "need two open slots"
    return int(space["space_id"]), slots[0]["slot_id"], slots[1]["slot_id"]


@pytest.mark.FR31
@pytest.mark.sub("FR31-d", "FR31-e", "FR31-f", "FR31-g")
def test_demotion_preserves_reservation_and_hold_and_restore_restores_access(new):
    u, other, admin = _reservation_user(new), _reservation_user(new), new()
    flows.login_seed(admin, "admin")
    space_id, slot_a, slot_b = _two_free_slots(u)

    s, booked = flows.book(u, space_id, slot_a)
    assert s == 201, booked
    s, held = u.post("api/booking", {"action": "lock", "slotId": str(slot_b), "spaceId": str(space_id)})
    assert s == 200, held
    lock_id = held["lockId"]

    uid = _user_id(admin, u.email)
    assert _set_role(admin, uid, 1)[0] == 200                       # demote to GENERAL_USER

    # FR31-d: the reservation is kept, CONFIRMED (still listed); the demoted user cannot manage it
    mine = {r["reservation_id"]: r for r in flows.my_reservations(u)}
    assert mine[booked["reservationId"]]["status"] == "CONFIRMED"
    assert u.post("api/booking", {"action": "cancel", "reservationId": str(booked["reservationId"])})[0] == 403
    # FR31-e: the hold was not released: another reservation user still cannot take the slot
    s, body = other.post("api/booking", {"action": "lock", "slotId": str(slot_b), "spaceId": str(space_id)})
    assert s == 409, body
    # FR31-f: the demoted user cannot confirm the hold
    assert u.post("api/booking", {"action": "confirm", "lockId": str(lock_id)})[0] == 403

    assert _set_role(admin, uid, 2)[0] == 200                       # restore before the hold expires
    # FR31-f/g: eligibility regained in time -> the same, never recreated, hold confirms
    s, body = u.post("api/booking", {"action": "confirm", "lockId": str(lock_id)})
    assert s == 201, body
    # FR31-g: the preserved reservation is manageable again
    s, body = u.post("api/booking", {"action": "cancel", "reservationId": str(booked["reservationId"])})
    assert s == 200, body


@pytest.mark.FR22
@pytest.mark.sub("FR22-d")
def test_rehold_refused_and_original_hold_confirms(new):
    """The space check (B-04) hides held slots, so a second hold on one's own live hold is refused and the
    first lock id stays the one that confirms. The R-08a race window (hold replaced between B-01 and the
    row locks) cannot be reached from the browser; REMEDIATION_R5.md section 3 shows it with two sessions."""
    u = _reservation_user(new)
    space_id, slot, _ = _two_free_slots(u)
    s, first = u.post("api/booking", {"action": "lock", "slotId": str(slot), "spaceId": str(space_id)})
    assert s == 200, first
    s, second = u.post("api/booking", {"action": "lock", "slotId": str(slot), "spaceId": str(space_id)})
    assert s == 409, second
    s, body = u.post("api/booking", {"action": "confirm", "lockId": str(first["lockId"])})
    assert s == 201, body
    s, body = u.post("api/booking", {"action": "confirm", "lockId": str(first["lockId"])})
    assert s == 409, body                                     # the hold is consumed; no second reservation


@pytest.mark.FR31
@pytest.mark.sub("FR31-h")
def test_demotion_and_confirm_race_is_consistent(new):
    """Confirm and demotion at the same moment: either the confirm wins and the reservation is kept,
    or the demotion wins and the confirm is refused. Never a 5xx, never a half state. 4 rounds."""
    admin = new()
    flows.login_seed(admin, "admin")
    adm = _http(admin)
    outcomes = []
    for _ in range(4):
        u = _reservation_user(new)
        uid = _user_id(admin, u.email)
        space_id, slot, _ = _two_free_slots(u)
        s, held = u.post("api/booking", {"action": "lock", "slotId": str(slot), "spaceId": str(space_id)})
        assert s == 200, held
        us = _http(u)
        with cf.ThreadPoolExecutor(2) as ex:
            f_conf = ex.submit(_post, us, u.base, "api/booking", {"action": "confirm", "lockId": str(held["lockId"])})
            f_dem = ex.submit(_post, adm, admin.base, "api/admin/users/role", {"user_id": uid, "role_id": 1})
            (sc, conf), (sd, _) = f_conf.result(), f_dem.result()
        assert sd == 200
        confirmed = [r for r in flows.my_reservations(u) if r["slot_id"] == slot and r["status"] == "CONFIRMED"]
        if sc == 201:
            assert len(confirmed) == 1               # confirm committed first: kept despite the demotion
        else:
            assert sc == 403 and not confirmed, (sc, conf)
        assert u.me()["roleName"] == "GENERAL_USER"
        outcomes.append(sc)
    assert set(outcomes) <= {201, 403}


@pytest.mark.FR31
@pytest.mark.sub("FR31-i")
def test_two_admins_demoting_each_other_leave_one_admin(new):
    """M-ADM-2: two admins demote each other at the same moment; the lock order on the USER rows means
    the second re-reads its own role under the lock, so exactly one demotion succeeds. 4 rounds."""
    root = new()
    flows.login_seed(root, "admin")
    for _ in range(4):
        a, b = new(), new()
        for c in (a, b):
            flows.register(c)
            assert _set_role(root, _user_id(root, c.email), 3)[0] == 200
            c.login(c.email, flows.PASSWORD)
        ida, idb = _user_id(root, a.email), _user_id(root, b.email)
        sa, sb = _http(a), _http(b)
        with cf.ThreadPoolExecutor(2) as ex:
            fa = ex.submit(_post, sa, a.base, "api/admin/users/role", {"user_id": idb, "role_id": 1})
            fb = ex.submit(_post, sb, b.base, "api/admin/users/role", {"user_id": ida, "role_id": 1})
            ra, rb = fa.result(), fb.result()
        roles = {r["email"]: r["role_name"] for r in root.get("api/admin/users")[1]["rows"]}
        admins_left = [e for e in (a.email, b.email) if roles[e] == "ADMIN"]
        assert len(admins_left) == 1, (ra, rb, roles[a.email], roles[b.email])
        assert sorted([ra[0], rb[0]]) == [200, 403], (ra, rb)
