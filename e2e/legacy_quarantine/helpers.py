"""Database, API and page helpers shared by the end-to-end tests."""
import itertools
import re
import subprocess
import time
import uuid

DB_NAME = "city_recreation_e2e"
PORT = 8081
BASE_URL = f"http://localhost:{PORT}/spaces-navigator/"
PASSWORD = "e2e-Password-1"  # for accounts the tests register themselves
SEED_PASSWORDS = {
    "user1": "hashedpwd1",
    "user2": "hashedpwd2",
    "user3": "hashedpwd3",
    "admin1": "hashedpwd4",
    "user5": "hashedpwd6",
    "user6": "hashedpwd7",
}


def sql_literal(value):
    if value is None:
        return "NULL"
    if isinstance(value, bool):
        return "TRUE" if value else "FALSE"
    if isinstance(value, int):
        return str(value)
    return "'" + str(value).replace("\\", "\\\\").replace("'", "''") + "'"


class Db:
    """Thin wrapper over the mysql client, always pinned to the disposable database."""

    _offsets = itertools.count(1)

    def rows(self, sql, *params):
        statement = sql % tuple(sql_literal(p) for p in params) if params else sql
        done = subprocess.run(
            ["mysql", "-u", "root", "-N", "-B", DB_NAME, "-e", statement],
            capture_output=True, text=True,
        )
        if done.returncode != 0:
            raise AssertionError(f"SQL failed: {statement}\n{done.stderr}")
        return [line.split("\t") for line in done.stdout.splitlines()]

    def value(self, sql, *params):
        rows = self.rows(sql, *params)
        return rows[0][0] if rows else None

    def count(self, sql, *params):
        return int(self.value(sql, *params))

    def insert(self, sql, *params):
        statement = sql % tuple(sql_literal(p) for p in params)
        return int(self.value(statement + "; SELECT LAST_INSERT_ID()"))

    # ----- test data -------------------------------------------------------

    def new_space(self, facility_id=1):
        name = "E2E Space " + uuid.uuid4().hex[:8]
        space_id = self.insert(
            "INSERT INTO SPACE (facility_id, name, space_type, access_mode, price, is_active) "
            "VALUES (%s, %s, 'Basketball Court', 'RESERVATION_ONLY', 9, TRUE)", facility_id, name)
        return space_id, name

    def new_slot(self, space_id=1, status="AVAILABLE", past=False):
        """A one-hour slot about three weeks away, unique per call."""
        hours = 24 * 20 + 2 * next(self._offsets)
        if past:
            hours = -hours
        return self.insert(
            "INSERT INTO TIME_SLOT (space_id, start_time, end_time, status) VALUES "
            "(%s, NOW() + INTERVAL %s HOUR, NOW() + INTERVAL %s HOUR, %s)",
            space_id, hours, hours + 1, status)

    def slot_status(self, slot_id):
        return self.value("SELECT status FROM TIME_SLOT WHERE slot_id = %s", slot_id)

    def reservation(self, reservation_id):
        row = self.rows("SELECT user_id, slot_id, status FROM RESERVATION WHERE reservation_id = %s",
                        reservation_id)[0]
        return {"user_id": int(row[0]), "slot_id": int(row[1]), "status": row[2]}

    def confirmed_on(self, slot_id):
        return self.count("SELECT COUNT(*) FROM RESERVATION WHERE slot_id = %s AND status = 'CONFIRMED'", slot_id)

    def locks_on(self, slot_id):
        return self.count("SELECT COUNT(*) FROM SLOT_LOCK WHERE slot_id = %s", slot_id)

    def add_lock(self, user_id, slot_id, minutes=5):
        self.rows("INSERT INTO SLOT_LOCK (user_id, slot_id, expires_at) VALUES (%s, %s, NOW() + INTERVAL %s MINUTE)",
                  user_id, slot_id, minutes)

    def add_reservation(self, user_id, slot_id):
        return self.insert("INSERT INTO RESERVATION (user_id, slot_id, status) VALUES (%s, %s, 'CONFIRMED')",
                           user_id, slot_id)

    def last_log_id(self):
        return self.count("SELECT COALESCE(MAX(log_id), 0) FROM SYSTEM_LOG")

    def logs_since(self, log_id):
        return [(int(u) if u != "NULL" else None, action) for u, action in self.rows(
            "SELECT user_id, action FROM SYSTEM_LOG WHERE log_id > %s ORDER BY log_id", log_id)]


class Client:
    """One browser context: its page, its API requests (same cookies) and the dialogs it saw."""

    def __init__(self, browser):
        self.context = browser.new_context(base_url=BASE_URL)
        self.page = self.context.new_page()
        self.page.set_default_timeout(10_000)
        self.dialogs = []  # (type, message, default value)
        self.answers = []  # queued replies: False dismisses, str fills a prompt
        self.page.on("dialog", self._on_dialog)
        self.user_id = None
        self.email = None

    def _on_dialog(self, dialog):
        self.dialogs.append((dialog.type, dialog.message, dialog.default_value))
        answer = self.answers.pop(0) if self.answers else True
        if answer is False:
            dialog.dismiss()
        elif isinstance(answer, str):
            dialog.accept(answer)
        elif dialog.type == "prompt":
            dialog.accept(dialog.default_value)
        else:
            dialog.accept()

    def get(self, path):
        return self._reply(self.context.request.get(path))

    def post(self, path, body=None):
        return self._reply(self.context.request.post(path, data=body or {}))

    def delete(self, path):
        return self._reply(self.context.request.delete(path))

    @staticmethod
    def _reply(response):
        try:
            return response.status, response.json()
        except Exception:
            return response.status, {"raw": response.text()}

    def login(self, email, password):
        status, body = self.post("api/auth/login", {"email": email, "password": password})
        assert status == 200, f"login failed for {email}: {status} {body}"
        if body.get("requires2fa"):
            status, body = self.post("api/auth/verify-2fa", {"code": body["code"]})
            assert status == 200, f"2FA failed for {email}: {status} {body}"
        self.email = email
        self.user_id = body["user"]["userId"]
        return self

    def wait_dialog(self, pattern, timeout=10):
        """Waits for a dialog whose message matches pattern and returns that message."""
        deadline = time.time() + timeout
        while time.time() < deadline:
            for _, message, _ in self.dialogs:
                if re.search(pattern, message):
                    return message
            self.page.wait_for_timeout(100)
        raise AssertionError(f"no dialog matching {pattern!r}; saw {self.dialogs}")


def wait_until(client, predicate, message, timeout=10):
    deadline = time.time() + timeout
    while time.time() < deadline:
        if predicate():
            return
        client.page.wait_for_timeout(150)
    raise AssertionError(message)


def unique_email(prefix="e2e"):
    return f"{prefix}-{uuid.uuid4().hex[:10]}@example.com"


def register_user(client, db, role="RESERVATION_USER", eligible=True):
    """Registers and email-verifies a fresh account, then signs the client in."""
    email = unique_email()
    status, body = client.post("api/auth/register", {
        "email": email, "password": PASSWORD, "confirmPassword": PASSWORD,
        "phone": "408-555-0100", "role": role})
    assert status == 201, body
    status, body = client.post("api/auth/verify-email", {"email": email, "code": body["code"]})
    assert status == 200, body
    if eligible:
        db.rows("UPDATE `USER` SET twofa_enabled = TRUE, billing_address = '1 Test Way', "
                "payment_method_stub = 'TEST-CARD' WHERE email = %s", email)
    return client.login(email, PASSWORD)


def book(client, db, slot_id):
    """Books a slot through the reservations API and returns the reservation id."""
    status, body = client.post("api/reservations/lock", {"slot_id": slot_id})
    assert status == 201, body
    status, body = client.post("api/reservations", {"slot_id": slot_id})
    assert status == 201, body
    return body["reservation_id"]
