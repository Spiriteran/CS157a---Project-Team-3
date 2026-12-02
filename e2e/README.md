# End-to-end tests

Playwright and pytest against a real Tomcat 11 and MySQL.

## Needs

- Java 17, Maven, MySQL 8 reachable as `root` with no password through the `mysql` client
- Tomcat 11 at `/opt/homebrew/opt/tomcat/libexec` (override with `CATALINA_HOME`)
- Ports 8081 and 8006 free
- `pip install -r e2e/requirements.txt` and `playwright install chromium`

## Run

From the repository root:

```bash
python3 -m pytest e2e
```

The harness rewrites the schema to `city_recreation_e2e`, loads it, runs `mvn clean package`,
starts Tomcat from a private base in `e2e/.work`, and afterwards stops it and drops the database.
It refuses to load a script that still names `city_recreation`.

| Variable | Effect |
|---|---|
| `E2E_SCHEMA` | Schema file to load (default `schema.sql`) |
| `E2E_SKIP_BUILD` | Reuse the existing WAR in `target/` |
| `CATALINA_HOME` | Tomcat 11 installation |
| `E2E_CHROMIUM` | Path to an installed Chromium executable to use instead of Playwright's download |

## Seed dependency

Tests marked `new_seed` need the `fix/sql` seed (slots 11 to 13 and space 11) and are skipped without it.
The other tests create their own spaces, slots and accounts.

## Known failure

A7 (profile preferences) is marked `xfail(strict=True)`: `profile.html` and `/api/user/preferences`
disagree on field names, so nothing is saved correctly from the page. Remove the mark once that is fixed.

## Layout

- `test_suite_a.py`: existing features, journeys A1 to A13
- `test_regressions.py`: eligibility, unbookable slots, cancel, audit log, stored script, redirects, Fremont map
