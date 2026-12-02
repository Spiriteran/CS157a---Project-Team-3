"""Harness: disposable database, private Tomcat 11 base on port 8081, Playwright fixtures.

The live city_recreation database is never loaded into or read from.
"""
import os
import re
import shutil
import socket
import subprocess
import time
import urllib.request
from pathlib import Path

import pytest
from playwright.sync_api import sync_playwright

from helpers import BASE_URL, DB_NAME, PORT, SEED_PASSWORDS, Client, Db, register_user

E2E_DIR = Path(__file__).resolve().parent
ROOT = E2E_DIR.parent
WORK = E2E_DIR / ".work"
SCHEMA = Path(os.environ.get("E2E_SCHEMA", ROOT / "schema.sql")).resolve()
TOMCAT_HOME = Path(os.environ.get("CATALINA_HOME", "/opt/homebrew/opt/tomcat/libexec"))
SHUTDOWN_PORT = 8006
LIVE_NAME = re.compile(r"\bcity_recreation\b", re.IGNORECASE)


def port_busy(port):
    with socket.socket() as s:
        s.settimeout(1)
        return s.connect_ex(("127.0.0.1", port)) == 0


def mysql(sql):
    done = subprocess.run(["mysql", "-u", "root"], input=sql, capture_output=True, text=True)
    if done.returncode != 0:
        raise RuntimeError(done.stderr)


def disposable_schema():
    """Returns the schema script retargeted at the disposable database, or refuses."""
    script = LIVE_NAME.sub(DB_NAME, SCHEMA.read_text())
    if LIVE_NAME.search(script):
        raise RuntimeError("schema still names the live database; refusing to load it")
    targets = re.findall(r"^\s*(?:USE|CREATE DATABASE(?: IF NOT EXISTS)?|DROP DATABASE(?: IF EXISTS)?)\s+`?(\w+)`?",
                         script, re.IGNORECASE | re.MULTILINE)
    if not targets or any(t != DB_NAME for t in targets):
        raise RuntimeError(f"schema must target only {DB_NAME}, found {targets}")
    return script


def catalina_base():
    base = WORK / "tomcat"
    shutil.rmtree(base, ignore_errors=True)
    for name in ("logs", "temp", "webapps", "work"):
        (base / name).mkdir(parents=True)
    shutil.copytree(TOMCAT_HOME / "conf", base / "conf")
    server_xml = base / "conf" / "server.xml"
    config = server_xml.read_text()
    config = config.replace('port="8080"', f'port="{PORT}"')
    config = config.replace('<Server port="8005"', f'<Server port="{SHUTDOWN_PORT}"')
    if f'port="{PORT}"' not in config or f'<Server port="{SHUTDOWN_PORT}"' not in config:
        raise RuntimeError("could not move Tomcat's ports; check conf/server.xml")
    server_xml.write_text(config)
    return base


@pytest.fixture(scope="session", autouse=True)
def server():
    for port in (PORT, SHUTDOWN_PORT):
        if port_busy(port):
            pytest.exit(f"port {port} is already in use; stop that process first", returncode=2)
    script = disposable_schema()
    if not os.environ.get("E2E_SKIP_BUILD"):
        subprocess.run(["mvn", "-q", "-B", "clean", "package"], cwd=ROOT, check=True)
    base = catalina_base()
    shutil.copy(ROOT / "target" / "spaces-navigator.war", base / "webapps")
    env = dict(
        os.environ,
        CATALINA_HOME=str(TOMCAT_HOME),
        CATALINA_BASE=str(base),
        CATALINA_PID=str(base / "tomcat.pid"),
        DB_URL=f"jdbc:mysql://localhost:3306/{DB_NAME}?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
        DB_USER="root",
        DB_PASSWORD="",
    )
    catalina = str(TOMCAT_HOME / "bin" / "catalina.sh")
    started = False
    try:
        mysql(f"DROP DATABASE IF EXISTS {DB_NAME};")
        mysql(script)
        subprocess.run([catalina, "start"], env=env, check=True, capture_output=True)
        started = True
        wait_for_app(base)
        yield
    finally:
        if started:
            subprocess.run([catalina, "stop", "10", "-force"], env=env, capture_output=True)
        mysql(f"DROP DATABASE IF EXISTS {DB_NAME};")


def wait_for_app(base):
    deadline = time.time() + 60
    while time.time() < deadline:
        try:
            with urllib.request.urlopen(BASE_URL + "api/auth/me", timeout=3) as response:
                if response.status == 200:
                    return
        except OSError:
            time.sleep(1)
    raise RuntimeError(f"app did not start; see {base / 'logs'}")


@pytest.fixture(scope="session")
def db(server):
    return Db()


@pytest.fixture(scope="session")
def chromium(server):
    with sync_playwright() as playwright:
        # E2E_CHROMIUM points at an already installed browser when Playwright's own build is absent
        browser = playwright.chromium.launch(executable_path=os.environ.get("E2E_CHROMIUM") or None)
        yield browser
        browser.close()


@pytest.fixture
def client(chromium):
    """Factory for isolated browser contexts (separate cookies and cache)."""
    made = []

    def make():
        made.append(Client(chromium))
        return made[-1]

    yield make
    for c in made:
        c.context.close()


@pytest.fixture
def guest(client):
    return client()


@pytest.fixture
def new_user(client, db):
    def make(role="RESERVATION_USER", eligible=True):
        return register_user(client(), db, role, eligible)

    return make


@pytest.fixture
def seed_user(client):
    def make(name):
        return client().login(f"{name}@example.com", SEED_PASSWORDS[name])

    return make


@pytest.fixture
def admin(seed_user):
    return seed_user("admin1")


def pytest_configure(config):
    config.addinivalue_line("markers", "new_seed: needs the fix/sql seed (slots 11-13, space 11)")


@pytest.fixture(scope="session", autouse=True)
def has_new_seed(db):
    """Read once, before any test inserts slots of its own."""
    return bool(db.count("SELECT COUNT(*) FROM TIME_SLOT WHERE slot_id = 11"))


@pytest.fixture(autouse=True)
def require_new_seed(request, has_new_seed):
    if request.node.get_closest_marker("new_seed") and not has_new_seed:
        pytest.skip(f"needs the fix/sql seed; {SCHEMA} has no slot 11")
