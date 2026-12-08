"""Guest acceptance tests that change no data. Safe against the development deployment:
no sign-in (a sign-in writes a LOG row), no POST that succeeds."""
import datetime as dt

import pytest

pytestmark = [pytest.mark.readonly]


@pytest.fixture
def guest(clients, readonly_base):
    return clients(readonly_base)


# ---------------------------------------------------------------- smoke

@pytest.mark.smoke
@pytest.mark.parametrize("page", ["home", "explore", "events", "discussions", "login", "register",
                                  "availability.html?space_id=1"])
def test_public_pages_load(guest, page):
    """Public page renders without script errors."""
    errors = []
    guest.page.on("pageerror", lambda e: errors.append(str(e)))
    guest.open(page if "." in page else page + ".html")
    assert guest.page.locator("main").count() == 1
    assert not errors, errors


@pytest.mark.smoke
@pytest.mark.FR09
@pytest.mark.parametrize("path", ["api/user/register", "api/user/login"])
@pytest.mark.sub("FR09-a")
def test_insecure_legacy_auth_routes_disabled(guest, path):
    """The old plain sign-up/sign-in routes answer 410 and create nothing."""
    status, body = guest.post(path, {"email": "x@example.com", "password": "whatever1"})
    assert status == 410
    assert "/api/auth/" in body["error"]


@pytest.mark.smoke
@pytest.mark.FR17
@pytest.mark.FR31
@pytest.mark.parametrize("method,path", [
    ("post", "api/booking"), ("post", "api/reservations/lock"), ("post", "api/account/upgrade/start"),
    ("get", "api/admin/users"), ("get", "api/admin-console"), ("get", "api/events/mine"),
    ("post", "api/images?event_id=1"),
])
@pytest.mark.sub("FR17-a", "FR31-c")
def test_signed_out_requests_refused(guest, method, path):
    """Protected endpoints refuse a guest (401/403) instead of acting."""
    status, _ = guest.get(path) if method == "get" else guest.post(path, {"action": "lock", "slot_id": 1})
    assert status in (401, 403)


# ---------------------------------------------------------------- FR-01 search

@pytest.mark.FR01
@pytest.mark.sub("FR01-a")
def test_search_partial_name_case_insensitive(guest):
    """Typing part of a name in any case narrows results to names containing it."""
    p = guest.open("explore.html")
    p.get_by_test_id("search-q").fill("CoUrT")
    p.get_by_test_id("search-submit").click()
    rows = p.get_by_test_id("search-row")
    rows.first.wait_for()
    names = [rows.nth(i).locator("td").first.inner_text() for i in range(rows.count())]
    assert names and all("court" in n.lower() for n in names)
    status, api = guest.get("api/spaces/search?q=court")
    assert status == 200 and len(api["rows"]) == len(names)


@pytest.mark.FR01
@pytest.mark.sub("FR01-b", "FR01-c")
def test_search_city_and_type_filters(guest):
    """City and type filters return only matching spaces; an unmatched combination is empty."""
    status, all_rows = guest.get("api/spaces/search")
    assert status == 200 and all_rows["cities"] and all_rows["types"]
    city = "San Jose"
    status, by_city = guest.get("api/spaces/search?city=" + city.replace(" ", "%20"))
    assert by_city["rows"] and all(r["city_name"] == city for r in by_city["rows"])
    t = by_city["rows"][0]["space_type"]
    status, both = guest.get(f"api/spaces/search?city={city.replace(' ', '%20')}&type={t.replace(' ', '%20')}")
    assert both["rows"] and all(r["space_type"] == t and r["city_name"] == city for r in both["rows"])
    status, none = guest.get("api/spaces/search?q=zz-no-such-space-zz")
    assert none["rows"] == []


@pytest.mark.FR01
@pytest.mark.FR03
@pytest.mark.sub("FR01-d", "FR01-e")
def test_search_availability_rejects_past_and_open_play(guest):
    """'Has open slots' keeps only reservable spaces with future AVAILABLE slots; past dates find none."""
    status, avail = guest.get("api/spaces/search?available=1")
    assert status == 200
    for r in avail["rows"]:
        assert r["open_slots"] > 0 and r["reservable"] is True and r["is_reservable"] == "true"
        assert dt.datetime.fromisoformat(str(r["next_open"])[:19]) > dt.datetime.now() - dt.timedelta(hours=12)
    status, past = guest.get("api/spaces/search?available=1&date=2020-01-01")
    assert past["rows"] == []
    status, bad = guest.get("api/spaces/search?date=not-a-date")
    assert status == 400


# ---------------------------------------------------------------- FR-02/03/05

@pytest.mark.FR02
@pytest.mark.FR05
@pytest.mark.sub("FR02-a", "FR05-a")
def test_space_details_show_type_access_and_price(guest):
    """A space's details include its type, category and fees."""
    status, fr2 = guest.get("api/fr?fr=2&space_id=1")
    assert status == 200 and fr2["rows"]
    row = fr2["rows"][0]
    assert row["space_type"] and row["category"] in ("Open play", "Pay to play", "Free to reserve")
    p = guest.open("explore.html")
    tile = p.locator("[data-testid=space-tile][data-space-id='1']")
    tile.click()
    body = p.locator("#modal-body")
    body.get_by_text(row["space_type"], exact=True).wait_for()
    text = body.inner_text()
    assert row["category"] in text and row["access_label"] in text and row["facility_name"] in text


@pytest.mark.FR03
@pytest.mark.sub("FR03-a")
def test_availability_page_hides_past_slots(guest):
    """The availability page lists no slot that has already started."""
    p = guest.open("availability.html?space_id=1")
    p.wait_for_timeout(800)
    slots = p.get_by_test_id("avail-slot")
    assert "PAST" not in p.locator("#schedule").inner_text()
    status, fr3 = guest.get("api/fr?fr=3&space_id=1")
    future = [s for s in fr3["rows"] if dt.datetime.fromisoformat(str(s["start_time"])[:19]) > dt.datetime.now()]
    assert slots.count() == len(future)


@pytest.mark.FR05
@pytest.mark.sub("FR05-b")
def test_open_play_space_offers_no_reserve_button(guest):
    """An OPEN_PLAY space says it is walk-up only and shows no Reserve button."""
    status, fr5 = guest.get("api/fr?fr=5")
    open_play = [r for r in fr5["rows"] if not r["reservable"]]
    if not open_play:
        pytest.skip("BLOCKED_ENVIRONMENT: seed has no OPEN_PLAY space")
    p = guest.open(f"availability.html?space_id={open_play[0]['space_id']}")
    p.get_by_test_id("open-play-note").wait_for()
    assert p.locator("[data-reserve]").count() == 0


# ---------------------------------------------------------------- FR-04/07 events and privacy

@pytest.mark.FR04
@pytest.mark.sub("FR04-a")
def test_public_events_listed(guest):
    """Events page shows exactly the public events (FR-4 query)."""
    status, fr4 = guest.get("api/fr?fr=4")
    expected = {str(r["event_id"]) for r in fr4["rows"]}
    p = guest.open("events.html")
    p.get_by_test_id("event-card").first.wait_for()
    shown = {c.get_attribute("data-event-id") for c in p.get_by_test_id("event-card").all()}
    assert shown == expected


@pytest.mark.FR07
@pytest.mark.sub("FR07-a")
def test_guest_cannot_read_private_event_data(guest):
    """Every non-public event id answers 404 on details, participants and comments for a guest."""
    status, fr4 = guest.get("api/fr?fr=4")
    public = {int(r["event_id"]) for r in fr4["rows"]}
    checked = 0
    for eid in range(1, 15):
        for part in ("participants", "comments", "detail"):
            status, body = guest.get(f"api/events/{part}?event_id={eid}")
            if eid in public:
                assert status == 200
            else:
                assert status == 404, (eid, part, body)
                checked += 1
    assert checked > 0


@pytest.mark.FR07
@pytest.mark.sub("FR07-b")
def test_public_participants_hide_emails_from_guests(guest):
    """Public attendee lists give display names only: no e-mail addresses or user ids."""
    status, fr4 = guest.get("api/fr?fr=4")
    for r in fr4["rows"]:
        status, body = guest.get(f"api/events/participants?event_id={r['event_id']}")
        for p in body["rows"]:
            assert "user_email" not in p and "user_id" not in p and "@" not in p["display_name"]
        status, body = guest.get(f"api/events/comments?event_id={r['event_id']}")
        for c in body["rows"]:
            assert "user_email" not in c and "@" not in c["author"]
    # Discussions board (BUG-found 2026-12-02: returned the author's full e-mail to guests).
    status, board = guest.get("api/discussions")
    assert status == 200
    for d in board["rows"]:
        status, body = guest.get(f"api/discussions?event_id={d['event_id']}")
        for c in body["rows"]:
            assert "@" not in c.get("author", "") and "user_id" not in c


@pytest.mark.FR07
@pytest.mark.FR14
@pytest.mark.FR15
@pytest.mark.sub("FR07-c")
def test_guest_sees_no_rsvp_or_comment_controls(guest):
    """A guest gets no RSVP buttons and no comment form."""
    p = guest.open("events.html")
    p.get_by_test_id("event-card").first.wait_for()
    p.wait_for_timeout(800)
    assert p.locator("[data-testid^=rsvp-going-]").count() == 0
    eid = p.get_by_test_id("event-card").first.get_attribute("data-event-id")
    p.get_by_test_id(f"comments-toggle-{eid}").click()
    p.wait_for_timeout(500)
    assert p.get_by_test_id(f"comment-input-{eid}").count() == 0


# ---------------------------------------------------------------- FR-06 map

@pytest.mark.FR06
@pytest.mark.sub("FR06-a")
def test_map_pins_link_to_spaces(guest):
    """Map shows San Jose pins whose popups link to a space page."""
    p = guest.open("explore.html")
    # "All locations" is the default since the c1f4a17 merge; several seed facilities share San Jose
    # coordinates there (human seed task), so pick San Jose explicitly, as this test intends.
    p.wait_for_function("document.querySelectorAll('#map-city option').length > 1")
    p.select_option("#map-city", label="San Jose")
    p.get_by_test_id("map-status").get_by_text("in San Jose").wait_for(timeout=10_000)
    pins = p.get_by_test_id("map-pin")
    pins.first.wait_for(timeout=10_000)
    assert pins.count() >= 2
    pins.first.click()
    link = p.get_by_test_id("map-space-link").first
    link.wait_for()
    assert "availability.html?space_id=" in link.get_attribute("href")
    link.click()
    p.wait_for_url("**/availability.html?space_id=*")


@pytest.mark.FR06
@pytest.mark.sub("FR06-b")
def test_map_city_without_spaces_says_so(guest):
    """Choosing a city with no mapped spaces shows an explanatory message, not an error."""
    p = guest.open("explore.html")
    p.wait_for_function("document.querySelectorAll('#map-city option').length > 1")
    options = p.locator("#map-city option").all_inner_texts()
    status, fr5 = guest.get("api/fr?fr=5")
    with_spaces = {r["city_name"] for r in fr5["rows"]}
    empty = [o for o in options if o not in with_spaces and o != "All locations"]   # not a city
    if not empty:
        pytest.skip("BLOCKED_ENVIRONMENT: every listed city has spaces in this seed")
    p.select_option("#map-city", label=empty[0])
    p.wait_for_timeout(600)
    assert "No mapped spaces" in p.get_by_test_id("map-status").inner_text()


# ---------------------------------------------------------------- FR-27 images (file side only)

@pytest.mark.FR27
@pytest.mark.sub("FR27-a")
def test_images_endpoint_lists_public_and_hides_unknown(guest):
    """Image listing for a public event answers 200 with a list; an unknown event is 404.
    Historical expectation (until 2026-12-03, before N-03..N-13 were integrated): 501 BLOCKED_SQL."""
    status, fr4 = guest.get("api/fr?fr=4")
    eid = fr4["rows"][0]["event_id"]
    status, body = guest.get(f"api/images?event_id={eid}")
    assert status == 200 and isinstance(body["rows"], list) and isinstance(body["comments"], dict)
    status, body = guest.get("api/images?event_id=999999")
    assert status == 404


@pytest.mark.FR07
@pytest.mark.FR15
@pytest.mark.sub("FR07-b")
def test_discussions_page_is_server_rendered_without_emails(guest):
    """The JSP discussions board renders on the server: no /api calls, no e-mail addresses, every public
    discussion from the old JSON board is listed, and the old .html address redirects to it."""
    api_calls = []
    guest.page.on("request", lambda r: api_calls.append(r.url) if "/api/" in r.url and "auth/me" not in r.url else None)
    p = guest.open("discussions.html")
    assert p.url.rstrip("/").endswith("/discussions")
    cards = p.get_by_test_id("discussion")
    status, board = guest.get("api/discussions")
    assert status == 200 and cards.count() == len(board["rows"])
    assert sorted(cards.nth(i).get_attribute("data-event-id") for i in range(cards.count())) == \
        sorted(str(r["event_id"]) for r in board["rows"])
    text = p.locator("main").inner_text()
    assert "@" not in text
    assert api_calls == [], api_calls
    assert p.locator("details.sql").count() == 0
    if cards.count():
        cards.first.locator("summary").click()
        assert cards.first.locator(".comments-container").is_visible()
    assert guest.context.request.get(guest.base + "WEB-INF/jsp/discussions.jsp").status == 404


@pytest.mark.FR05
@pytest.mark.FR06
@pytest.mark.sub("FR05-a")
def test_fr_api_no_longer_returns_statement_text(guest):
    """The FR data route no longer sends query text to the browser, and no page offers 'Show SQL'."""
    status, body = guest.get("api/fr?fr=5")
    assert status == 200 and "sql" not in body
    p = guest.open("explore.html")
    p.wait_for_timeout(800)
    assert "Show SQL" not in p.content()
