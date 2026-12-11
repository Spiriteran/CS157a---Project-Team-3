"""FR-27 images and FR-07 private-image protection, on the team image SQL (N-03, N-04a/b, N-05a/b, N-06, N-13).
Data-changing: isolated fixture only. Contains no SQL. Test files are real PNGs generated here."""
import concurrent.futures as cf
import struct
import uuid
import zlib

import pytest
import requests

import flows

pytestmark = [pytest.mark.isolated]


def png(w=8, h=6, seed=None):
    """A small, valid, fully decodable PNG (distinct bytes per call)."""
    seed = seed if seed is not None else uuid.uuid4().int % 255
    raw = b"".join(b"\x00" + bytes(((x * 31 + y * 17 + seed) % 256) for x in range(w * 3)) for y in range(h))
    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))


@pytest.fixture
def new(clients, isolated_ready):
    return lambda: clients(isolated_ready)


def _http(client):
    s = requests.Session()
    for c in client.context.cookies():
        s.cookies.set(c["name"], c["value"], path=c.get("path", "/"))
    return s


def _upload(session, base, query, data, name="pic.png"):
    r = session.post(base + "api/images?" + query, files={"file": (name, data, "image/png")}, timeout=30)
    try:
        return r.status_code, r.json()
    except ValueError:
        return r.status_code, {"raw": r.text}


def _host_with_event(new, visibility="PUBLIC"):
    """A fresh reservation user who books a slot and hosts an event on it. Returns (client, event_id)."""
    u = new()
    flows.register(u)
    u.login(u.email, flows.PASSWORD)
    flows.upgrade(u, u.phone)
    space = flows.reservable_space(u)
    slot = flows.open_slots(u, space["space_id"])[0]["slot_id"]
    s, booked = flows.book(u, space["space_id"], slot)
    assert s == 201, booked
    title = "Img " + uuid.uuid4().hex[:6]
    s, body = flows.create_event(u, booked["reservationId"], title, visibility)
    assert s in (200, 201), body
    return u, int(flows.my_event_for(u, title)["event_id"])


@pytest.mark.FR27
@pytest.mark.sub("FR27-a")
def test_image_endpoint_gating(new):
    """Guests and general users cannot upload; a reservation user cannot add to someone else's event;
    an unknown event is 404."""
    host, eid = _host_with_event(new)
    guest, general, stranger = new(), new(), new()
    assert _upload(requests.Session(), guest.base, f"event_id={eid}", png())[0] == 401
    flows.register(general)
    general.login(general.email, flows.PASSWORD)
    assert _upload(_http(general), general.base, f"event_id={eid}", png())[0] == 403
    flows.register(stranger)
    stranger.login(stranger.email, flows.PASSWORD)
    flows.upgrade(stranger, stranger.phone)
    assert _upload(_http(stranger), stranger.base, f"event_id={eid}", png())[0] == 403    # not the host
    assert _upload(_http(host), host.base, "event_id=99999999", png())[0] == 404
    assert _upload(_http(host), host.base, "", png())[0] == 400


@pytest.mark.FR27
@pytest.mark.sub("FR27-b")
def test_upload_list_retrieve_delete_through_the_page(new):
    """Host adds an image on the Events page; it is listed, served as image/png, survives a reload,
    and the host removes it; the file is gone afterwards."""
    host, eid = _host_with_event(new)
    p = host.open(f"events#event-card-{eid}")
    p.get_by_test_id(f"image-file-{eid}").set_input_files(files=[{"name": "court.png", "mimeType": "image/png", "buffer": png()}])
    p.get_by_test_id(f"image-upload-{eid}").click()
    p.wait_for_load_state("networkidle")
    s, listing = host.get(f"api/images?event_id={eid}")
    assert s == 200 and len(listing["rows"]) == 1, listing
    iid = listing["rows"][0]["image_id"]
    r = host.context.request.get(host.base + f"api/images/{iid}")
    assert r.status == 200 and r.headers["content-type"].startswith("image/png") and r.body()[:4] == b"\x89PNG"
    p = host.open(f"events#event-card-{eid}")
    p.get_by_test_id(f"image-{iid}").wait_for()
    host.answers.append(True)                                    # confirm() dialog
    p.get_by_test_id(f"image-delete-{iid}").click()
    p.wait_for_load_state("networkidle")
    assert host.get(f"api/images?event_id={eid}")[1]["rows"] == []
    assert host.context.request.get(host.base + f"api/images/{iid}").status == 404


@pytest.mark.FR27
@pytest.mark.sub("FR27-b")
def test_comment_image_by_author_only_and_delete_rights(new):
    """A comment's author attaches an image to their comment; another user cannot remove it; the host can."""
    host, eid = _host_with_event(new)
    author = new()
    flows.register(author)
    author.login(author.email, flows.PASSWORD)
    flows.upgrade(author, author.phone)
    s, c = author.post("api/events/comments", {"event_id": eid, "body": "photo below"})
    assert s == 201, c
    cid = c["comment_id"]
    assert _upload(_http(host), host.base, f"event_id={eid}&comment_id={cid}", png())[0] == 403   # not the author
    s, up = _upload(_http(author), author.base, f"event_id={eid}&comment_id={cid}", png())
    assert s == 201, up
    listing = host.get(f"api/images?event_id={eid}")[1]
    assert [i["image_id"] for i in listing["comments"][str(cid)]] == [up["image_id"]]
    other = new()
    flows.register(other)
    other.login(other.email, flows.PASSWORD)
    assert other.delete(f"api/images/{up['image_id']}")[0] == 403
    assert host.delete(f"api/images/{up['image_id']}")[0] == 200


@pytest.mark.FR27
@pytest.mark.sub("FR27-d")
def test_concurrent_first_uploads_respect_the_event_cap(new):
    """Eight simultaneous uploads to an event with no images: exactly 5 stored (N-05a serializes on the
    EVENT row inside a READ COMMITTED transaction), 3 refused with 409. Timing evidence, 2 rounds."""
    for _ in range(2):
        host, eid = _host_with_event(new)
        sess = _http(host)
        with cf.ThreadPoolExecutor(8) as ex:
            results = list(ex.map(lambda i: _upload(sess, host.base, f"event_id={eid}", png(seed=i)), range(8)))
        codes = sorted(r[0] for r in results)
        assert codes == [201] * 5 + [409] * 3, results
        assert len(host.get(f"api/images?event_id={eid}")[1]["rows"]) == 5


@pytest.mark.FR07
@pytest.mark.FR27
@pytest.mark.sub("FR07-f")
def test_private_event_images_hidden_from_outsiders(new):
    host, eid = _host_with_event(new, "PRIVATE")
    s, up = _upload(_http(host), host.base, f"event_id={eid}", png())
    assert s == 201, up
    outsider, guest = new(), new()
    flows.register(outsider)
    outsider.login(outsider.email, flows.PASSWORD)
    for c in (outsider, guest):
        assert c.get(f"api/images?event_id={eid}")[0] == 404
        assert c.context.request.get(c.base + f"api/images/{up['image_id']}").status == 404
        assert c.delete(f"api/images/{up['image_id']}")[0] in (401, 404)
    assert host.context.request.get(host.base + f"api/images/{up['image_id']}").status == 200


@pytest.mark.FR27
@pytest.mark.sub("FR27-c")
def test_upload_refuses_non_images_and_leaves_no_row(new):
    """A renamed text file and a truncated PNG are refused (415) and no IMAGE row appears."""
    host, eid = _host_with_event(new)
    sess = _http(host)
    assert _upload(sess, host.base, f"event_id={eid}", b"not an image at all", "fake.png")[0] == 415
    assert _upload(sess, host.base, f"event_id={eid}", png()[:40], "cut.png")[0] == 415
    assert host.get(f"api/images?event_id={eid}")[1]["rows"] == []
