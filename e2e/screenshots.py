"""Captures audit/screenshots/*.png of the demo workflows the full run verified.
Usage: E2E_BROWSER_CHANNEL=chrome python3 e2e/screenshots.py   (needs the dev deployment on 8080)
Signing in writes a LOGIN log row, so this runs only with E2E_ALLOW_DEV_DB=1."""
import os
import pathlib
import sys

from playwright.sync_api import sync_playwright

sys.path.insert(0, str(pathlib.Path(__file__).parent))
from conftest import READONLY_BASE, SEED, Client  # noqa: E402

OUT = pathlib.Path(__file__).resolve().parents[1] / "audit/screenshots"


def shot(page, name):
    page.wait_for_timeout(700)
    page.screenshot(path=str(OUT / f"{name}.png"), full_page=True)
    print("saved", name)


def main():
    if os.environ.get("E2E_ALLOW_DEV_DB") != "1":
        sys.exit("set E2E_ALLOW_DEV_DB=1 (signing in writes to the dev DB)")
    OUT.mkdir(parents=True, exist_ok=True)
    with sync_playwright() as pw:
        ch = os.environ.get("E2E_BROWSER_CHANNEL")
        browser = pw.chromium.launch(channel=ch) if ch else pw.chromium.launch()
        guest = Client(browser, READONLY_BASE)
        p = guest.open("explore.html")
        p.get_by_test_id("search-q").fill("court")
        p.get_by_test_id("search-submit").click()
        p.get_by_test_id("search-row").first.wait_for()
        shot(p, "01_guest_search")
        p.get_by_test_id("map-pin").first.wait_for()
        p.get_by_test_id("map-pin").first.dispatch_event("click")
        shot(p, "02_guest_map_popup")
        shot(guest.open("events.html"), "03_guest_public_events")
        shot(guest.open("discussions.html"), "04_guest_discussions_no_emails")
        p = guest.open("reservations.html")
        p.wait_for_url("**/login.html*")
        shot(p, "05_guest_redirected_to_sign_in")

        reserver = Client(browser, READONLY_BASE).login(*SEED["reserver"])
        from flows import reservable_space  # noqa: E402
        sid = reservable_space(reserver)["space_id"]
        shot(reserver.open(f"availability.html?space_id={sid}"), "06_reserver_availability")
        p = reserver.open("reservations.html")
        p.get_by_test_id("reservation-row").first.wait_for()
        shot(p, "07_reserver_reservations_history")
        shot(reserver.open("my-events.html"), "08_reserver_my_events_invites")

        general = Client(browser, READONLY_BASE).login(*SEED["general"])
        p = general.open(f"availability.html?space_id={sid}")
        p.get_by_test_id("upgrade-note").wait_for()
        shot(p, "09_general_user_no_booking_ui")

        admin = Client(browser, READONLY_BASE).login(*SEED["admin"])
        shot(admin.open("admin.html"), "10_admin_console")
        browser.close()


if __name__ == "__main__":
    main()
