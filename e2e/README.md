# Browser acceptance suite (FR-01..FR-32)

No SQL anywhere in this directory. Database evidence comes from the app's pages and endpoints.

```bash
pip install -r e2e/requirements.txt
mvn -q clean package
E2E_WRITE_MANIFEST=1 E2E_BROWSER_CHANNEL=chrome python3 -m pytest e2e   # full run (needs the dev-DB opt-in for data-changing tests; see audit/handoff/COMMANDS.md)
E2E_BROWSER_CHANNEL=chrome python3 -m pytest e2e -m smoke   # smoke
E2E_BROWSER_CHANNEL=chrome python3 -m pytest e2e -m FR24    # one requirement
E2E_BROWSER_CHANNEL=chrome python3 -m pytest e2e -m workflow
```

* `readonly` tests change nothing and run against `E2E_BASE_URL` (default the dev deployment on 8080).
* `isolated` tests change data. They need a human-provisioned test database and restricted user
  (handoff H-13) passed as `E2E_DB_NAME`, `E2E_DB_USER`, `E2E_DB_PASSWORD`. The harness refuses
  `city_recreation`, refuses `root`, and checks the user cannot open `city_recreation`; then it starts
  its own Tomcat on 8081 against that database. Otherwise each isolated test is reported
  `BLOCKED_ENVIRONMENT`.
* Each run writes its own record `e2e/results/runs/<time>_<git>_<war>.json` (per-test FR markers,
  status, build identity, browser settings). `e2e/results/manifest.json` means "latest full run"
  and is replaced **only** when `E2E_WRITE_MANIFEST=1` is set; `--collect-only` writes nothing.
  Skips are never counted as passes: their reason starts with BLOCKED_ENVIRONMENT, BLOCKED_SQL or
  BLOCKED_DECISION.
* `legacy_quarantine/` holds the old suite (SQL in Python, schema loaded as root). It is not collected.

## Watching a run (headed mode)

| Variable | Effect |
|---|---|
| `E2E_HEADFUL=1` | visible browser window (default headless) |
| `E2E_SLOWMO=<ms>` | pause before each browser action, e.g. `250` |
| `E2E_SCREENSHOTS=fail` or `all` | full-page screenshot of every browser context when its test ends |
| `E2E_TRACE=1` | Playwright trace per context; open with `python3 -m playwright show-trace <file>.zip` |
| `E2E_BROWSER_CHANNEL=chrome` | installed Chrome instead of the downloaded Chromium |

* Screenshots and traces go to `e2e/results/artifacts/<run time>/`, which is git-ignored because it can show demo account data.
* The settings actually used are printed in the pytest header (`e2e browser: headless=…`) and stored under `build.browser` in the run record.

```bash
cd e2e
# one requirement, read-only, watched
E2E_HEADFUL=1 E2E_SLOWMO=250 E2E_SCREENSHOTS=all E2E_BROWSER_CHANNEL=chrome python3 -m pytest -m "readonly and FR06" -q
# one test
E2E_HEADFUL=1 E2E_SLOWMO=250 python3 -m pytest "test_readonly.py::test_map_pins_link_to_spaces" -q
# one subfeature (by name) or one journey
E2E_HEADFUL=1 python3 -m pytest -k "fremont_map_marker" -q
E2E_HEADFUL=1 python3 -m pytest -k "test_j03" -q      # journeys change data: dev-DB opt-in and a backup first
```

* `-m readonly` is always safe against the clean demo DB.
* `-m workflow`, `-m isolated` and `-m full` change data. They need `E2E_ALLOW_DEV_DB=1` plus `E2E_DEV_BACKUP=<fresh backup>`, and a restore afterwards (`audit/handoff/RESTORE_PROCEDURE.md`).

## Pending coverage

`test_pending.py` lists required cases that cannot run yet. Each reports BLOCKED_DECISION (D-18 paid access), BLOCKED_SQL (DEM-01/02, H-14, H-16..H-18) or PENDING (Servlet/JSP navigation, fresh seed). Their subfeatures are in `subfeatures.py`, so the affected FRs show PARTIAL until real tests replace them.
