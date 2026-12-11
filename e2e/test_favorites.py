"""FR-13 favorites: a favorite / unfavorite toggle on the explore page.
Signed-in users of every role can toggle; guests see no button and the API refuses them.
Data-changing: runs only through the isolated fixture. Contains no SQL."""
import os

import pytest

import flows

pytestmark = [pytest.mark.isolated, pytest.mark.FR13]


@pytest.fixture
def new(clients, request):
    # E2E_FAV_BASE: run against an already-running deployment (e.g. the owner's 8080 demo) without
    # the isolated slot setup. Each test restores any favorite it removed, so the data ends as it began.
    base = os.environ.get("E2E_FAV_BASE")
    if base:
        return lambda: clients(base)
    ready = request.getfixturevalue("isolated_ready")
    return lambda: clients(ready)


def _fav_ids(client):
    status, body = client.get("api/user/favorites")
    assert status == 200
    return {int(r["space_id"]) for r in body["rows"]}


def _first_space_id(client):
    status, body = client.get("api/fr?fr=5")
    assert status == 200 and body["rows"]
    return int(body["rows"][0]["space_id"])


def test_guest_has_no_favorite_button_and_api_refuses(new):
    c = new()
    p = c.open("explore.html")
    p.get_by_test_id("space-tile").first.wait_for()
    p.get_by_test_id("search-row").first.wait_for()
    assert p.locator("[data-fav-space]").count() == 0
    assert p.locator("#search-result th", has_text="Favorite").count() == 0
    p.get_by_test_id("space-tile").first.click()
    p.locator("#modal-body .detail-row").first.wait_for()
    assert p.locator("#modal-body [data-fav-space]").count() == 0
    sid = _first_space_id(c)
    assert c.get("api/user/favorites")[0] == 401
    assert c.post("api/user/favorites", {"space_id": sid})[0] == 401
    assert c.delete(f"api/user/favorites?space_id={sid}")[0] == 401


@pytest.mark.sub("FR13-a")
@pytest.mark.parametrize("who", ["general", "general2", "reserver", "reserver2", "admin"])
def test_signed_in_user_can_favorite_and_unfavorite(new, who):
    c = new()
    flows.login_seed(c, who)
    sid = _first_space_id(c)
    was_favorite = sid in _fav_ids(c)
    c.delete(f"api/user/favorites?space_id={sid}")          # known start: not a favorite
    try:
        _toggle_round_trip(c, sid)
    finally:
        if was_favorite:                                     # put the seed favorite back
            c.post("api/user/favorites", {"space_id": sid})


def _toggle_round_trip(c, sid):

    p = c.open("explore.html")
    btn = p.locator(f"#spaces-result [data-fav-space='{sid}']")
    btn.wait_for()
    assert "Favorite" in btn.inner_text() and btn.get_attribute("aria-pressed") == "false"

    btn.click()
    p.wait_for_function(f"() => document.querySelector(\"#spaces-result [data-fav-space='{sid}']\")"
                        ".getAttribute('aria-pressed') === 'true'")
    assert "Favorited" in btn.inner_text()
    assert sid in _fav_ids(c)
    # the search-table button for the same space follows
    assert p.locator(f"#search-result [data-fav-space='{sid}']").get_attribute("aria-pressed") == "true"

    p = c.open("explore.html")                               # state survives a reload
    btn = p.locator(f"#spaces-result [data-fav-space='{sid}']")
    btn.wait_for()
    assert btn.get_attribute("aria-pressed") == "true"

    p.locator(f"#search-result [data-fav-space='{sid}']").click()   # unfavorite from the table
    p.wait_for_function(f"() => document.querySelector(\"#spaces-result [data-fav-space='{sid}']\")"
                        ".getAttribute('aria-pressed') === 'false'")
    assert sid not in _fav_ids(c)
    assert not [d for d in c.dialogs if d[0] == "alert"], c.dialogs


def test_pages_and_scripts_are_revalidated(new):
    """Redeploys must reach the browser: no stale explore.html / auth.js from the heuristic cache."""
    c = new()
    for path in ("explore.html", "favorites.html", "js/auth.js", "css/app.css"):
        r = c.context.request.get(c.base + path)
        assert r.status == 200 and "no-cache" in r.headers.get("cache-control", ""), path


@pytest.mark.sub("FR13-a")
def test_favorites_page_is_server_rendered_and_removes_by_form(new):
    """favorites.html is rendered by FavoritesPageServlet (JSP): the list comes with the page, and
    Remove is a CSRF-checked form post followed by a redirect back (no fetch on this page)."""
    c = new()
    flows.login_seed(c, "general2")
    sid = _first_space_id(c)
    was_favorite = sid in _fav_ids(c)
    c.post("api/user/favorites", {"space_id": sid})
    try:
        r = c.context.request.get(c.base + "favorites.html")
        assert r.status == 200 and f'data-testid="fav-remove-{sid}"' in r.text()
        assert "fetch(" not in r.text()
        forged = c.context.request.post(c.base + "favorites.html",
                                        form={"action": "remove", "space_id": str(sid), "csrfToken": "x"})
        assert forged.status == 403 and sid in _fav_ids(c)

        p = c.open("favorites.html")
        p.get_by_test_id(f"fav-remove-{sid}").click()
        p.wait_for_load_state("load")
        assert p.url.endswith("favorites.html")
        assert p.get_by_role("status").inner_text().strip() == "Removed from favorites."
        assert p.get_by_test_id(f"fav-remove-{sid}").count() == 0
        assert sid not in _fav_ids(c)
    finally:
        if was_favorite:
            c.post("api/user/favorites", {"space_id": sid})
