# Commands

Run these from the repository root unless a step says otherwise. Values in `<angle brackets>` are local to each machine and are never committed.

## Build and start the application

Requirements: Java 17 or later, Maven, MySQL 8 with `city_recreation`, and **Tomcat 11** (Jakarta Servlet 6.1). Tomcat 9 cannot run this WAR. With Homebrew, Tomcat 11 is under `/opt/homebrew/opt/tomcat/libexec`; the linked `catalina` command may still be Tomcat 9.

```bash
mvn -q -DskipTests package
```

This produces `target/spaces-navigator.war`.

Give the Tomcat instance its database settings in `<tomcat-base>/bin/setenv.sh`, kept outside the repo:

```bash
export DB_URL="jdbc:mysql://localhost:3306/city_recreation?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
export DB_USER=<db-user>
export DB_PASSWORD=<db-password>
# Do not add useAffectedRows=true to DB_URL: the Java treats an update that matches a row
# but changes nothing as a success (1 row). See audit/SQL_INTAKE_R3.md §3.9.
export DB_REQUIRE_EXPLICIT=1    # fail closed: never fall back to built-in defaults
export EXPOSE_DB_IDENTITY=1     # enables GET /api/health/db (localhost only)
```

Deploy and start:

```bash
rm -rf <tomcat-base>/webapps/spaces-navigator && cp target/spaces-navigator.war <tomcat-base>/webapps/
```

```bash
CATALINA_BASE=<tomcat-base> /opt/homebrew/opt/tomcat/libexec/bin/catalina.sh start
```

```bash
curl -s http://localhost:8080/spaces-navigator/api/health/db
```

The health check must report `"catalog":"city_recreation"` and `"require_explicit":true`. Then open `http://localhost:8080/spaces-navigator/home.html`.

To stop: `CATALINA_BASE=<tomcat-base> /opt/homebrew/opt/tomcat/libexec/bin/catalina.sh stop`

## Tests

One-time setup: `pip install pytest playwright`. Use the installed Chrome with `E2E_BROWSER_CHANNEL=chrome`. The target is `E2E_BASE_URL`, default `http://localhost:8080/spaces-navigator/`.

**Read-only. Safe at any time; writes nothing.**

```bash
cd e2e && E2E_BROWSER_CHANNEL=chrome python3 -m pytest -m readonly -q
```

**One FR.** `-m FRnn` selects every test tagged with that FR. The FR's data-changing tests need the opt-in below; without it they report BLOCKED_ENVIRONMENT and nothing is written.

```bash
cd e2e && E2E_BROWSER_CHANNEL=chrome python3 -m pytest -m FR24 -q
```

**Narrower selections:**

* `-m "FR24 and readonly"`: one FR, read-only tests only.
* `-m smoke` (17 tests) or `-m workflow` (14 journeys).
* One test: `python3 -m pytest "test_isolated.py::test_edit_reservation_by_space_date_time"`.

**Complete suite.** It writes to the dev DB: it creates users, slots, spaces, events and reservations. Do this only with the owner's approval, and only after taking a fresh backup:

```bash
cd e2e && E2E_WRITE_MANIFEST=1 E2E_ALLOW_DEV_DB=1 E2E_DEV_BACKUP=<backup-dir>/<fresh-backup>.sql E2E_BROWSER_CHANNEL=chrome python3 -m pytest -m full -q
```

The harness refuses to run unless the backup file exists and `/api/health/db` reports `city_recreation`. Restore clean data afterwards (`RESTORE_PROCEDURE.md`).

**No-DB checks:**

* `bash e2e/run_image_checks.sh`: image file validation (Java; no database).
* `python3 -m pytest e2e/test_aggregation.py -q`: aggregation rules (no browser).

**After a run:**

* `python3 audit/tools/make_test_manifest.py "$PWD/e2e/results/runs/<record>.json"` rebuilds `audit/TEST_MANIFEST.md` (FR and subfeature status) from one run record. Pass the full-regression record explicitly, as an absolute path (the tool rejects a relative one); see `e2e/results/RUN_RECORDS.md`.
* `python3 audit/tools/sql_provenance.py --strict`: SQL change control. It fails if any statement is new and not in the ledger. It is not proof of authorship.

## Restore clean demonstration data

The full procedure, including why the GTID directive is excluded, is in `RESTORE_PROCEDURE.md`. In short: stop Tomcat, take an undo dump, verify the checksum, stream the clean baseline into `city_recreation` without the `SET @@GLOBAL.GTID_PURGED` line, start Tomcat, check `/api/health/db`, and run the read-only suite.

## Watching a run

Add `E2E_HEADFUL=1 E2E_SLOWMO=250` to any command above; `E2E_SCREENSHOTS=fail|all` and `E2E_TRACE=1` save evidence under `e2e/results/artifacts/` (git-ignored). Details: `e2e/README.md`, "Watching a run". Only `E2E_WRITE_MANIFEST=1` replaces `e2e/results/manifest.json`.
