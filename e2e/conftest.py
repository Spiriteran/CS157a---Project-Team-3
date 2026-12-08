"""Browser acceptance harness for FR-01..FR-32. Contains no SQL.

Two targets:

* readonly  -- tests that change no data run against E2E_BASE_URL (default: the dev/demo
               deployment at http://localhost:8080/spaces-navigator/). They never sign in,
               because a sign-in writes a LOG row.
* isolated  -- tests that change data run only against a private Tomcat this harness starts
               on port 8081, connected to the isolated test database with restricted credentials:
                   E2E_DB_NAME, E2E_DB_USER, E2E_DB_PASSWORD   (provisioned by a person: handoff H-13)
               The harness refuses city_recreation, refuses root, and checks that the user cannot
               open city_recreation. It never creates, loads or rewrites a schema. Without all of
               that, isolated tests are reported BLOCKED_ENVIRONMENT, never run elsewhere.

Every run writes e2e/results/runs/<time>_<rev>_<war>.json: one row per test with its FR markers,
status (PASS / FAIL / BLOCKED_ENVIRONMENT / BLOCKED_SQL / BLOCKED_DECISION / NOT_RUN) and the build
identity. e2e/results/manifest.json ("latest full run") is written only with E2E_WRITE_MANIFEST=1,
so a partial or headed run never replaces it.

Visible runs and evidence (see e2e/README.md, "Watching a run"):
    E2E_HEADFUL=1        open a visible browser window (default: headless)
    E2E_SLOWMO=<ms>      pause this many milliseconds before each browser action
    E2E_SCREENSHOTS=fail|all   full-page screenshot of each browser context at test teardown
    E2E_TRACE=1          Playwright trace (.zip) per browser context; open with `playwright show-trace`
Screenshots and traces go to e2e/results/artifacts/<run time>/ (git-ignored).
"""
import datetime
import hashlib
import json
import os
import re
import shutil
import socket
import subprocess
import time
import urllib.error
import urllib.request
from pathlib import Path

import pytest
from playwright.sync_api import sync_playwright

collect_ignore = ["legacy_quarantine"]

E2E_DIR = Path(__file__).resolve().parent
ROOT = E2E_DIR.parent
WORK = E2E_DIR / ".work"
RESULTS = E2E_DIR / "results"
WAR = Path(os.environ.get("E2E_WAR", ROOT / "target" / "spaces-navigator.war"))
TOMCAT_HOME = Path(os.environ.get("CATALINA_HOME", "/opt/homebrew/opt/tomcat/libexec"))
READONLY_BASE = os.environ.get("E2E_BASE_URL", "http://localhost:8080/spaces-navigator/")

# T-7: the record committed under results/runs is shareable (no absolute local paths, no DB
# account name). The unsanitized record goes to E2E_PRIVATE_DIR, outside the repository.
PRIVATE_DIR = Path(os.environ.get("E2E_PRIVATE_DIR", Path.home() / "cs157a-evidence")).expanduser()

RUN_STAMP = datetime.datetime.now().strftime("%Y%m%d_%H%M%S")
ARTIFACTS = RESULTS / "artifacts" / RUN_STAMP


def _env_int(name):
    raw = os.environ.get(name, "").strip()
    if not raw:
        return 0
    if not raw.isdigit():
        raise pytest.UsageError(f"{name} must be a whole number of milliseconds, got {raw!r}")
    return int(raw)


BROWSER_SETTINGS = {
    "headless": os.environ.get("E2E_HEADFUL") != "1",
    "slow_mo_ms": _env_int("E2E_SLOWMO"),
    "channel": os.environ.get("E2E_BROWSER_CHANNEL") or None,
    "screenshots": os.environ.get("E2E_SCREENSHOTS", "") or None,
    "trace": os.environ.get("E2E_TRACE") == "1",
}
if BROWSER_SETTINGS["screenshots"] not in (None, "fail", "all"):
    raise pytest.UsageError("E2E_SCREENSHOTS must be 'fail' or 'all'")
_FAILED = set()      # node ids whose setup or call failed, for E2E_SCREENSHOTS=fail
ISOLATED_PORT, ISOLATED_SHUTDOWN = 8081, 8006
DEV_DB = "city_recreation"

# Seed accounts (schema.sql). Passwords come from the team's seed notes: hashedpwd<N>.
SEED = {
    "general": ("user1@example.com", "hashedpwd1"),
    "reserver": ("user2@example.com", "hashedpwd2"),
    "reserver2": ("manager1@example.com", "hashedpwd9"),  # RESERVATION_USER with billing and 2FA
    "admin": ("admin1@example.com", "hashedpwd4"),
    "general2": ("user5@example.com", "hashedpwd6"),
}


# --------------------------------------------------------------------------- build identity

def build_identity():
    def git(*args):
        return subprocess.run(["git", *args], cwd=ROOT, capture_output=True, text=True).stdout.strip()
    sha = hashlib.sha256(WAR.read_bytes()).hexdigest() if WAR.exists() else None
    return {
        "git_revision": git("rev-parse", "--short", "HEAD"),
        "git_dirty": bool(git("status", "--porcelain", "--", "src")),
        "war": str(WAR),
        "war_sha256": sha,
        "readonly_base_url": READONLY_BASE,
        "isolated_db": os.environ.get("E2E_DB_NAME"),
        "isolated_user": os.environ.get("E2E_DB_USER"),
        "dev_db_opt_in": os.environ.get("E2E_ALLOW_DEV_DB") == "1",
    }


# --------------------------------------------------------------------------- isolation gate

class Blocked(Exception):
    pass


def _mysql_can_open(user, password, database):
    """Connects with the mysql client and selects `database`; sends no statements (stdin is empty)."""
    env = dict(os.environ, MYSQL_PWD=password)
    done = subprocess.run(["mysql", "--user", user, "--database", database, "--batch"],
                          stdin=subprocess.DEVNULL, capture_output=True, text=True, env=env)
    return done.returncode == 0


def check_isolation():
    name, user, password = (os.environ.get(k) for k in ("E2E_DB_NAME", "E2E_DB_USER", "E2E_DB_PASSWORD"))
    if not (name and user and password is not None):
        raise Blocked("E2E_DB_NAME / E2E_DB_USER / E2E_DB_PASSWORD not set (isolated test DB is handoff H-13)")
    if name.lower() == DEV_DB:
        raise Blocked("E2E_DB_NAME is the development database; refusing")
    if user.lower() == "root":
        raise Blocked("E2E_DB_USER is root; a restricted user is required")
    if not _mysql_can_open(user, password, name):
        raise Blocked(f"{user} cannot open {name}")
    if _mysql_can_open(user, password, DEV_DB):
        raise Blocked(f"{user} can open {DEV_DB}; credentials are not restricted")
    if not WAR.exists():
        raise Blocked(f"{WAR} not built (run mvn package)")
    return name, user, password


def _port_busy(port):
    with socket.socket() as s:
        s.settimeout(1)
        return s.connect_ex(("127.0.0.1", port)) == 0


def start_isolated_tomcat(name, user, password):
    if _port_busy(ISOLATED_PORT) or _port_busy(ISOLATED_SHUTDOWN):
        raise Blocked(f"port {ISOLATED_PORT} or {ISOLATED_SHUTDOWN} is busy")
    base = WORK / "tomcat"
    shutil.rmtree(base, ignore_errors=True)
    for d in ("logs", "temp", "webapps", "work"):
        (base / d).mkdir(parents=True)
    shutil.copytree(TOMCAT_HOME / "conf", base / "conf")
    server_xml = base / "conf" / "server.xml"
    cfg = server_xml.read_text().replace('port="8080"', f'port="{ISOLATED_PORT}"') \
                                .replace('port="8005"', f'port="{ISOLATED_SHUTDOWN}"')
    server_xml.write_text(cfg)
    shutil.copy(WAR, base / "webapps" / "spaces-navigator.war")
    env = dict(os.environ, CATALINA_BASE=str(base), CATALINA_HOME=str(TOMCAT_HOME),
               CATALINA_PID=str(base / "tomcat.pid"),
               DB_URL=f"jdbc:mysql://localhost:3306/{name}?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
               DB_USER=user, DB_PASSWORD=password,
               DB_REQUIRE_EXPLICIT="1", EXPOSE_DB_IDENTITY="1")
    subprocess.run([str(TOMCAT_HOME / "bin" / "catalina.sh"), "start"], env=env, check=True, capture_output=True)
    url = f"http://localhost:{ISOLATED_PORT}/spaces-navigator/"
    for _ in range(60):
        try:
            if urllib.request.urlopen(url + "home.html", timeout=2).status == 200:
                break
        except Exception:
            time.sleep(1)
    else:
        stop_tomcat(env)
        raise Blocked("isolated Tomcat did not come up; see e2e/.work/tomcat/logs")
    try:
        verify_db_identity(url, name, user)
    except Blocked:
        stop_tomcat(env)
        raise
    return url, env


def stop_tomcat(env):
    subprocess.run([str(TOMCAT_HOME / "bin" / "catalina.sh"), "stop", "10", "-force"], env=env, capture_output=True)


EFFECTIVE_DB = {}


def verify_db_identity(url, name, user):
    """Asks the running test deployment which database it is connected to (JDBC metadata, no SQL)."""
    try:
        with urllib.request.urlopen(url + "api/health/db", timeout=10) as r:
            ident = json.loads(r.read())
    except urllib.error.HTTPError as e:
        raise Blocked(f"test deployment cannot report its database ({e.code}: {e.read()[:200]!r})")
    except Exception as e:
        raise Blocked(f"test deployment cannot report its database ({e})")
    EFFECTIVE_DB.update(ident)
    if str(ident.get("catalog", "")).lower() != name.lower():
        raise Blocked(f"test deployment is connected to {ident.get('catalog')!r}, expected {name!r}")
    if not str(ident.get("user", "")).lower().startswith(user.lower() + "@"):
        raise Blocked(f"test deployment connects as {ident.get('user')!r}, expected {user!r}")
    if not ident.get("require_explicit"):
        raise Blocked("test deployment is not in fail-closed DB mode")


# --------------------------------------------------------------------------- fixtures

@pytest.fixture(scope="session")
def pw():
    with sync_playwright() as p:
        yield p


@pytest.fixture(scope="session")
def browser(pw):
    # E2E_BROWSER_CHANNEL=chrome uses the installed Google Chrome instead of a downloaded build.
    # E2E_HEADFUL=1 / E2E_SLOWMO=<ms>: watch the run (BROWSER_SETTINGS, recorded in the run file).
    opts = {"headless": BROWSER_SETTINGS["headless"], "slow_mo": BROWSER_SETTINGS["slow_mo_ms"]}
    if BROWSER_SETTINGS["channel"]:
        opts["channel"] = BROWSER_SETTINGS["channel"]
    b = pw.chromium.launch(**opts)
    yield b
    b.close()


@pytest.fixture(scope="session")
def readonly_base():
    try:
        urllib.request.urlopen(READONLY_BASE + "home.html", timeout=5)
    except Exception as e:
        pytest.skip(f"BLOCKED_ENVIRONMENT: {READONLY_BASE} not reachable ({e})")
    return READONLY_BASE


@pytest.fixture(scope="session")
def isolated_base():
    # Owner opt-in (approved in chat on 2026-12-02): run data-changing tests against the owner's
    # single-user dev deployment. Still fail-closed: the deployment must report, via JDBC metadata,
    # that it is connected to E2E_DEV_DB_NAME (default city_recreation), and E2E_DEV_BACKUP must
    # name an existing backup taken before the run. Nothing here restores the database.
    if os.environ.get("E2E_ALLOW_DEV_DB") == "1":
        backup = os.environ.get("E2E_DEV_BACKUP", "")
        try:
            if not backup or not Path(backup).expanduser().is_file():
                raise Blocked("E2E_ALLOW_DEV_DB=1 needs E2E_DEV_BACKUP=<existing backup file>")
            EFFECTIVE_DB["dev_backup"] = backup
            EFFECTIVE_DB["dev_backup_sha256"] = hashlib.sha256(
                Path(backup).expanduser().read_bytes()).hexdigest()
            dev_name = os.environ.get("E2E_DEV_DB_NAME", "city_recreation")
            verify_db_identity(READONLY_BASE, dev_name, os.environ.get("E2E_DEV_DB_USER", "root"))
        except Blocked as e:
            pytest.skip(f"BLOCKED_ENVIRONMENT: {e}")
        yield READONLY_BASE
        return
    try:
        name, user, password = check_isolation()
        url, env = start_isolated_tomcat(name, user, password)
    except Blocked as e:
        pytest.skip(f"BLOCKED_ENVIRONMENT: {e}")
    yield url
    stop_tomcat(env)


@pytest.fixture(scope="session")
def isolated_ready(isolated_base, browser):
    """The isolated deployment, plus 16 fresh future slots on one space with a reservation fee,
    created through the admin endpoint (the app's own code path) so reruns never run dry."""
    import random
    admin = Client(browser, isolated_base)
    try:
        admin.login(*SEED["admin"])
        status, fr5 = admin.get("api/fr?fr=5")
        target = next((r for r in fr5.get("rows", []) if r.get("reservable") and float(r.get("reservation_fee") or 0) > 0), None)
        if target is None:
            pytest.skip("BLOCKED_ENVIRONMENT: test seed has no space with a reservation fee")
        rng = random.Random()
        made, tries = 0, 0
        base_day = datetime.date.today() + datetime.timedelta(days=30 + rng.randrange(300))
        while made < 16 and tries < 60:
            tries += 1
            day = base_day + datetime.timedelta(days=tries // 8)
            hour = 6 + (tries % 8) * 2
            start = f"{day} {hour:02d}:00"
            end = f"{day} {hour + 1:02d}:00"
            st, _ = admin.post("api/admin/slots", {"space_id": int(target["space_id"]), "start_time": start,
                                                   "end_time": end, "status": "AVAILABLE"})
            made += st == 201
        if made < 4:
            pytest.skip(f"BLOCKED_ENVIRONMENT: could only create {made} test slots")
    finally:
        admin.close()
    return isolated_base


class Client:
    """One independent browser context (its own cookies), its page, and its dialogs."""

    _serial = 0

    def __init__(self, browser, base):
        self.base = base
        self.context = browser.new_context(base_url=base)
        Client._serial += 1
        self.serial = Client._serial
        if BROWSER_SETTINGS["trace"]:
            self.context.tracing.start(screenshots=True, snapshots=True)
        self.page = self.context.new_page()
        self.page.set_default_timeout(10_000)
        self.dialogs = []
        self.answers = []
        self.page.on("dialog", self._on_dialog)
        self.email = None

    def _on_dialog(self, dialog):
        self.dialogs.append((dialog.type, dialog.message))
        answer = self.answers.pop(0) if self.answers else True
        if answer is False:
            dialog.dismiss()
        elif isinstance(answer, str):
            dialog.accept(answer)
        else:
            dialog.accept()

    def open(self, path):
        self.page.goto(self.base + path)
        self.page.wait_for_load_state("networkidle")
        return self.page

    def get(self, path):
        return self._reply(self.context.request.get(self.base + path))

    def post(self, path, body=None):
        return self._reply(self.context.request.post(self.base + path, data=body or {}))

    def delete(self, path):
        return self._reply(self.context.request.delete(self.base + path))

    @staticmethod
    def _reply(r):
        try:
            return r.status, r.json()
        except Exception:
            return r.status, {"raw": r.text()}

    def login(self, email, password):
        """Signs in through login.html, completing the simulated 2FA step if it appears."""
        p = self.open("login.html")
        p.get_by_test_id("login-email").fill(email)
        p.get_by_test_id("login-password").fill(password)
        p.get_by_test_id("login-submit-btn").click()
        twofa = p.get_by_test_id("login-twofa-code")
        try:
            twofa.wait_for(state="visible", timeout=3000)
            banner = p.get_by_test_id("login-demo-2fa-banner").inner_text()
            twofa.fill(re.search(r"\b(\d{4,6})\b", banner).group(1))
            p.get_by_test_id("login-verify-2fa-btn").click()
        except Exception:
            pass
        p.wait_for_function("() => !location.pathname.endsWith('login.html')", timeout=8000)
        self.email = email
        return self

    def me(self):
        status, body = self.get("api/auth/me")
        return body.get("user") if body.get("authenticated") else None

    def close(self):
        current = os.environ.get("PYTEST_CURRENT_TEST", "session").split(" ")[0]
        mode = BROWSER_SETTINGS["screenshots"]
        shot = mode == "all" or (mode == "fail" and current in _FAILED)
        stem = re.sub(r"[^A-Za-z0-9_.-]+", "_", current)[-120:] + f"__c{self.serial}"
        if shot or BROWSER_SETTINGS["trace"]:
            ARTIFACTS.mkdir(parents=True, exist_ok=True)
        if shot:
            try:
                self.page.screenshot(path=str(ARTIFACTS / f"{stem}.png"), full_page=True)
            except Exception:
                pass   # evidence only; never turn a result into an error
        if BROWSER_SETTINGS["trace"]:
            try:
                self.context.tracing.stop(path=str(ARTIFACTS / f"{stem}.zip"))
            except Exception:
                pass
        self.context.close()


@pytest.fixture
def clients(browser):
    made = []

    def make(base):
        c = Client(browser, base)
        made.append(c)
        return c
    yield make
    for c in made:
        c.close()


def blocked_sql(handoff, why):
    pytest.skip(f"BLOCKED_SQL: {why} (handoff {handoff})")


def blocked_decision(question, why):
    pytest.skip(f"BLOCKED_DECISION: {why} ({question})")


# --------------------------------------------------------------------------- manifest

@pytest.hookimpl(tryfirst=True)
def pytest_collection_modifyitems(config, items):
    from subfeatures import CATALOG
    for item in items:
        item.add_marker(pytest.mark.full)
        for mark in item.iter_markers("sub"):
            for sid in mark.args:
                fr, _, key = sid.partition("-")
                if fr not in CATALOG or key not in CATALOG[fr]:
                    raise pytest.UsageError(f"{item.nodeid}: unknown subfeature {sid}")
                item.add_marker(getattr(pytest.mark, fr))


_rows = []


@pytest.hookimpl(hookwrapper=True)
def pytest_runtest_makereport(item, call):
    outcome = yield
    rep = outcome.get_result()
    if rep.when == "call" or (rep.when == "setup" and rep.outcome != "passed"):
        if hasattr(rep, "wasxfail"):
            status = "XFAIL" if rep.skipped else "FAIL"   # an expected failure never counts as a pass
        elif rep.passed:
            status = "PASS"
        elif rep.skipped:
            reason = str(rep.longrepr[2]) if isinstance(rep.longrepr, tuple) else str(rep.longrepr)
            m = re.search(r"(BLOCKED_[A-Z]+)", reason)
            status = m.group(1) if m else "NOT_RUN"
        else:
            status = "FAIL"
        if status == "FAIL":
            _FAILED.add(item.nodeid)
        frs = sorted({m.name for m in item.iter_markers() if re.fullmatch(r"FR\d\d", m.name)})
        subs = sorted({a for m in item.iter_markers("sub") for a in m.args})
        kinds = sorted({m.name for m in item.iter_markers()} & {"smoke", "workflow", "readonly", "isolated"})
        doc = (item.function.__doc__ or "").strip().splitlines()
        _rows.append({"test": item.nodeid, "frs": frs, "subs": subs, "kinds": kinds, "status": status,
                      "case": doc[0] if doc else "", "detail": "" if rep.passed else str(rep.longrepr)[-600:]})


def pytest_report_header(config):
    s = BROWSER_SETTINGS
    return (f"e2e browser: headless={s['headless']} slow_mo_ms={s['slow_mo_ms']} channel={s['channel']} "
            f"screenshots={s['screenshots']} trace={s['trace']} manifest_write={os.environ.get('E2E_WRITE_MANIFEST') == '1'}")


def sanitize_record_text(text):
    """Shareable form of a run record: repo paths become relative, other local paths and the
    DB account name are replaced by placeholders. Hashes (WAR, backup) are kept as evidence."""
    rec = json.loads(text)
    eff = (rec.get("build") or {}).get("effective_db")
    if isinstance(eff, dict):
        if "user" in eff:
            eff["user"] = "<redacted>"
        if eff.get("dev_backup"):
            eff["dev_backup"] = "<private>/" + Path(eff["dev_backup"]).name
    out = json.dumps(rec, indent=2)
    for path, label in ((str(ROOT) + "/", ""), (str(ROOT), "."), (str(Path.home()), "<home>")):
        out = out.replace(json.dumps(path)[1:-1], label).replace(path, label)
    return out


def pytest_sessionfinish(session):
    if session.config.option.collectonly:
        return   # nothing ran; an empty record would only add noise
    RESULTS.mkdir(exist_ok=True)
    build = build_identity()
    build["effective_db"] = dict(EFFECTIVE_DB) or None   # what the deployment under test reported
    build["selection"] = session.config.option.markexpr or ""
    build["args"] = [str(a) for a in session.config.args]
    build["keyword"] = session.config.option.keyword or ""
    build["browser"] = dict(BROWSER_SETTINGS)
    out = {"generated": datetime.datetime.now().isoformat(timespec="seconds"), "build": build, "results": _rows}
    raw = json.dumps(out, indent=2)
    text = sanitize_record_text(raw)
    # manifest.json means "latest full run": replace it only when asked, never from a partial run
    if os.environ.get("E2E_WRITE_MANIFEST") == "1":
        (RESULTS / "manifest.json").write_text(text)
    # keep every run, keyed by build, so results are never attributed to a different build
    stamp = RUN_STAMP
    sha = (build.get("war_sha256") or "nowar")[:12]
    (RESULTS / "runs").mkdir(exist_ok=True)
    name = f"{stamp}_{build['git_revision']}_{sha}.json"
    (RESULTS / "runs" / name).write_text(text)
    if raw != text:
        try:
            (PRIVATE_DIR / "runs").mkdir(parents=True, exist_ok=True)
            (PRIVATE_DIR / "runs" / name).write_text(raw)
        except OSError:
            pass   # the shareable record is the one the manifest tools read
