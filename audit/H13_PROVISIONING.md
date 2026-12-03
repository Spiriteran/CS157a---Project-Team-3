# H-13 — Provision the isolated test database (MySQL Workbench, done by a person)

**Who:** a team member using their own MySQL admin login in Workbench. AI does not do this, and the harness never uses root.
**Result:** database `city_recreation_test` plus a login that can read and write **only** that database.

## 1. Create the database and load the schema and seed
1. In Workbench, open your local connection with your admin account.
2. Make a **copy** of `schema.sql` outside the repo, for example `~/cs157a-test/schema_test.sql`.
3. In the copy, change the database name on lines 9–10 (`CREATE DATABASE …` and `USE …`) from `city_recreation` to `city_recreation_test`. Do this by hand, then read the whole copy and confirm no other line names `city_recreation`.
   - Do not run a search-and-replace across the file.
   - Do not commit the copy.
4. **File → Open SQL Script** → the copy → **Execute (⚡)**. Confirm `city_recreation_test` appears in the Schemas panel with its 15 tables.
   - The seed contains the agent-written statements S-01..S-06 (`audit/SQL_REMEDIATION_QUEUE.md` B). Loading them **for testing** is fine, but it does not make them compliant. Once the team rewrites the seed, reload from the rewritten version.
   - Time slots are dated relative to the load day (+7 to +9 days). Reload if more than six days have passed since the last load.

## 2. Create the restricted login
5. **Administration → Users and Privileges → Add Account.**
   - Login Name: `cs157a_e2e`. Limit to Hosts Matching: `localhost`.
   - Authentication Type: `caching_sha2_password`. Set a password and keep it out of the repo.
   - **Administrative Roles:** leave everything unticked.
6. **Schema Privileges → Add Entry… → Selected schema: `city_recreation_test`.**
   - Tick only **SELECT, INSERT, UPDATE, DELETE**.
   - Leave CREATE, DROP, ALTER, GRANT OPTION and everything else unticked. The harness never creates or drops anything.
   - Add **no** entry for `city_recreation`, `%`, or any other schema.
7. **Apply.**

## 3. Check it (no SQL needed)
8. Open a new Workbench connection as `cs157a_e2e` with **Default Schema** `city_recreation_test`. It should connect, and the Schemas panel should show only `city_recreation_test`.
9. Edit the connection's Default Schema to `city_recreation` and **Test Connection**. It must fail with "Access denied". If it succeeds, remove the extra privilege before going on.

## 4. Hand the credentials to the harness (shell only, never committed)
```bash
export E2E_DB_NAME=city_recreation_test E2E_DB_USER=cs157a_e2e E2E_DB_PASSWORD='…'
```
```bash
E2E_BROWSER_CHANNEL=chrome python3 -m pytest e2e
```

Before any test runs, the harness checks four things in order and stops (BLOCKED_ENVIRONMENT) if any fails:
1. The name is not `city_recreation` and the user is not root.
2. The user can open `city_recreation_test` and cannot open `city_recreation`. It checks this with the mysql client and sends no statements.
3. It starts its own Tomcat on port 8081 with `DB_REQUIRE_EXPLICIT=1`, so the app refuses the dev defaults.
4. It asks that Tomcat `/api/health/db` for its live connection, from JDBC metadata. The catalog must be `city_recreation_test` and the user `cs157a_e2e@…`.

The effective connection is recorded in `e2e/results/manifest.json` under `build.isolated_effective_db`.

## 5. Between runs
- Tests use unique e-mails, so leftover users don't collide.
- At session start the admin seed account creates fresh future slots on one RESERVATION_ONLY space through the app's own admin endpoint, so repeated runs don't run out of slots. Reload the database (step 1) when you want a clean state, or when the seed is rewritten.
