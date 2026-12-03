# Browser acceptance suite (FR-01..FR-32)

No SQL anywhere in this directory. Database evidence comes from the app's pages and endpoints.

```bash
pip install -r e2e/requirements.txt
mvn -q clean package
E2E_BROWSER_CHANNEL=chrome python3 -m pytest e2e            # full run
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
* Each run writes `e2e/results/manifest.json` (per-test FR markers, status, build identity).
  Skips are never counted as passes: their reason starts with BLOCKED_ENVIRONMENT, BLOCKED_SQL or
  BLOCKED_DECISION.
* `legacy_quarantine/` holds the old suite (SQL in Python, schema loaded as root). It is not collected.
