"""Browser steps shared by the isolated tests and journeys. No SQL: every check goes through
the application's pages and endpoints, which use the team's existing queries."""
import re
import uuid

from conftest import SEED

PASSWORD = "Test-pass-2026"


def unique_email(tag):
    return f"e2e-{tag}-{uuid.uuid4().hex[:8]}@example.test"


def unique_phone():
    # 408-555-01xx: U.S. format accepted by AccountServlet.isUsPhone; 555-01xx is reserved for fiction.
    return f"408-555-01{uuid.uuid4().int % 100:02d}"


def register(client, email=None, phone=None, want_reservation=False):
    """Registers through register.html and completes the simulated e-mail verification."""
    email = email or unique_email("user")
    phone = phone or unique_phone()
    p = client.open("register.html")
    p.get_by_test_id("reg-email").fill(email)
    p.get_by_test_id("reg-password").fill(PASSWORD)
    p.get_by_test_id("reg-confirm").fill(PASSWORD)
    p.get_by_test_id("reg-phone").fill(phone)
    if want_reservation:
        p.get_by_test_id("reg-want-reservation").check()
    p.get_by_test_id("reg-submit-btn").click()
    banner = p.locator("#demo-email-banner")
    banner.wait_for()
    code = re.search(r"\b(\d{4,6})\b", banner.inner_text()).group(1)
    p.get_by_test_id("reg-email-code").fill(code)
    p.get_by_test_id("reg-verify-btn").click()
    p.get_by_test_id("reg-goto-login-btn").wait_for()
    client.email, client.phone = email, phone
    return email, phone


def login_seed(client, who):
    email, password = SEED[who]
    return client.login(email, password)


def upgrade(client, phone):
    """Profile -> become a reservation user (phone + simulated SMS code), then billing."""
    p = client.open("profile.html#upgrade")
    p.get_by_test_id("upgrade-phone").fill(phone)
    p.get_by_test_id("upgrade-start").click()
    demo = p.get_by_test_id("upgrade-demo-code")
    demo.wait_for()
    code = re.search(r"\b(\d{4,6})\b", demo.inner_text()).group(1)
    p.get_by_test_id("upgrade-code").fill(code)
    p.get_by_test_id("upgrade-verify").click()
    p.get_by_test_id("billing-address").wait_for()
    p.get_by_test_id("billing-address").fill("1 Washington Sq, San Jose, CA 95192")
    p.get_by_test_id("payment-stub").fill("VISA-4242")
    p.get_by_test_id("billing-save").click()
    p.wait_for_function("document.querySelector('[data-testid=billing-state]').textContent.length > 0")
    return p


def reservable_space(client):
    """A space that is not OPEN_PLAY and has a future AVAILABLE slot, from the search endpoint."""
    status, data = client.get("api/spaces/search?available=1")
    assert status == 200 and data["rows"], "seed has no reservable space with a future open slot"
    return max(data["rows"], key=lambda r: r["open_slots"])


def _ids(rows):
    """The servlets return every column as a string; ids are compared as ints in the tests."""
    for r in rows:
        for k in ("reservation_id", "slot_id", "space_id", "event_id"):
            if str(r.get(k, "")).isdigit():
                r[k] = int(r[k])
    return rows


def open_slots(client, space_id):
    status, data = client.get(f"api/booking?space_id={space_id}")
    assert status == 200, data
    return _ids(data.get("slots", []))


def book(client, space_id, slot_id):
    """Hold then confirm through the booking API used by reservations.html."""
    s, held = client.post("api/booking", {"action": "lock", "slotId": str(slot_id), "spaceId": str(space_id)})
    if s != 200:
        return s, held
    return client.post("api/booking", {"action": "confirm", "lockId": str(held["lockId"])})


def my_reservations(client):
    status, data = client.get("api/booking")
    assert status == 200, data
    return _ids(data["reservations"])


def create_event(client, reservation_id, title, visibility="PUBLIC"):
    return client.post("api/my-events", {"action": "create", "reservationId": str(reservation_id),
                                         "title": title, "description": "e2e", "visibility": visibility})


def my_event_for(client, title):
    status, data = client.get("api/my-events")
    for r in data.get("rows", []):
        if r.get("title") == title:
            return r
    return None
