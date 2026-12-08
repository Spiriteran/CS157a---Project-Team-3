"""FR-30: an administrator moves another user's reservation. Data-changing, so it runs only through the
isolated fixture. Contains no SQL."""
import pytest

import flows

pytestmark = [pytest.mark.isolated]


@pytest.fixture
def new(clients, isolated_ready):
    return lambda: clients(isolated_ready)


def _owner(new):
    """A fresh reservation user, so demoting them does not disturb the seed accounts."""
    owner = new()
    email, phone = flows.register(owner)
    owner.login(email, flows.PASSWORD)
    flows.upgrade(owner, phone)
    return owner


def _move(client, reservation_id, space_id, slot_id):
    return client.post("api/admin-console", {"action": "move_reservation", "reservationId": str(reservation_id),
                                             "spaceId": str(space_id), "slotId": str(slot_id)})


@pytest.mark.FR30
@pytest.mark.sub("FR30-b")
def test_admin_moves_another_users_reservation(new):
    """Moved through the admin page: same reservation and event, old slot reopens, owner and log show it."""
    owner, admin, other = _owner(new), new(), new()
    flows.login_seed(admin, "admin")
    flows.login_seed(other, "general")
    space = flows.reservable_space(owner)["space_id"]
    first, second = [s["slot_id"] for s in flows.open_slots(owner, space)][:2]
    status, booked = flows.book(owner, space, first)
    assert status == 201, booked
    rid = booked["reservationId"]
    title = f"E2E moved event {rid}"
    assert flows.create_event(owner, rid, title)[0] < 300

    assert _move(other, rid, space, second)[0] == 403
    assert _move(owner, rid, space, second)[0] == 403

    p = admin.open("admin.html")
    p.get_by_test_id(f"admin-move-{rid}").click()
    p.get_by_test_id("admin-move-space").select_option(str(space))
    p.wait_for_function("document.querySelectorAll('[data-testid=admin-move-slot] option').length > 1")
    p.get_by_test_id("admin-move-slot").select_option(str(second))
    with p.expect_response(lambda r: r.url.endswith("api/admin-console") and r.request.method == "POST") as reply:
        p.get_by_test_id("admin-move-save").click()
    assert reply.value.status == 200

    mine = [r for r in flows.my_reservations(owner) if r["reservation_id"] == rid]
    assert mine and mine[0]["slot_id"] == second and mine[0]["status"] == "CONFIRMED"
    open_now = [s["slot_id"] for s in flows.open_slots(owner, space)]
    assert first in open_now and second not in open_now
    assert flows.my_event_for(owner, title)
    log = admin.open("admin/log")
    assert "ADMIN_MOVE_RESERVATION" in log.content()

    # a slot that is already taken is refused and nothing changes
    status, held = flows.book(owner, space, first)
    assert status == 201, held
    assert _move(admin, rid, space, first)[0] == 409
    assert [r for r in flows.my_reservations(owner) if r["reservation_id"] == rid][0]["slot_id"] == second


@pytest.mark.FR30
@pytest.mark.sub("FR30-b")
def test_admin_can_move_a_demoted_users_reservation(new):
    """D-17: demotion keeps the reservation; the admin may still move it, the owner may not book again."""
    owner, admin = _owner(new), new()
    flows.login_seed(admin, "admin")
    space = flows.reservable_space(owner)["space_id"]
    first, second = [s["slot_id"] for s in flows.open_slots(owner, space)][:2]
    status, booked = flows.book(owner, space, first)
    assert status == 201, booked
    rid = booked["reservationId"]

    users = admin.get("api/admin/users")[1]["rows"]
    uid = [u for u in users if u["email"] == owner.email][0]["user_id"]
    assert admin.post("api/admin/users/role", {"user_id": int(uid), "role_id": 1})[0] == 200

    status, body = _move(admin, rid, space, second)
    assert status == 200, body
    assert flows.book(owner, space, first)[0] == 403
