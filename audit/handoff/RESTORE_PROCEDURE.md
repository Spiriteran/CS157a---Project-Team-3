# Clean demo data: backup and restore procedure

The procedure is written with placeholders. Real file names, checksums and connection settings stay on the owner's machine, in a notes file beside the backups. They are never committed.

## The accepted baseline (2026-12-03)

* **Clean baseline:** the `mysqldump` taken immediately before the first data-changing test run (2026-12-02 23:21). It contains the team's seed and no test rows.
* **Not clean:** a later dump taken before the second test run already holds test rows from the first run. Never restore it for a demo.
* After the restore, checked through the app's guest endpoints: 12 spaces, 4 public events, 0 rows named `e2e*`. All 45 read-only tests pass.
* Commit `74c71ab` plus this database state is the rehearsal checkpoint.

## Backup (before anything changes data)

```bash
mysqldump -u <db-user> -p --single-transaction --routines --set-gtid-purged=OFF city_recreation > <backup-dir>/city_recreation_<yyyymmdd_hhmmss>_<reason>.sql
```

```bash
shasum -a 256 <backup-dir>/*.sql > <backup-dir>/SHA256SUMS
```

`--set-gtid-purged=OFF` keeps the GTID directive out of new dumps. Dumps made before 2026-12-02 23:52 were taken without it and contain the directive.

## Restore

1. Stop the application, so no request writes during the restore:

   ```bash
   <tomcat-base>/run.sh stop
   ```

2. Check the backup's checksum against the one recorded when it was taken:

   ```bash
   shasum -a 256 -c <backup-dir>/SHA256SUMS
   ```

3. Load the dump **without its GTID directive**:

   ```bash
   grep -v '^SET @@GLOBAL.GTID_PURGED' <backup-dir>/<clean-baseline>.sql | mysql -u <db-user> -p city_recreation
   ```

   **Why the GTID line is excluded.** The server has GTID mode on, so dumps taken without `--set-gtid-purged=OFF` start with a server-level directive that resets the server's record of executed transactions. The server has executed transactions since the dump was taken, so the directive fails and the client stops before any table is loaded. Leaving out that one line changes nothing in the data. Every table is still dropped and recreated exactly as dumped. The dump file itself is not edited; the line is filtered while the file is streamed.

   No SQL is written by hand: the input is the `mysqldump` output.

4. Start the application:

   ```bash
   <tomcat-base>/run.sh start
   ```

5. Confirm the effective database. This needs `EXPOSE_DB_IDENTITY=1` on the dev Tomcat, and only answers to localhost:

   ```bash
   curl -s http://localhost:8080/spaces-navigator/api/health/db
   ```

   It must report catalog `city_recreation` and `require_explicit: true`.

6. Check the restored data through the app and read-only tests (no writes):

   ```bash
   curl -s 'http://localhost:8080/spaces-navigator/api/fr?fr=5'
   ```

   Expect 12 spaces, none named `E2E…`.

   ```bash
   cd e2e && E2E_BROWSER_CHANNEL=chrome python3 -m pytest -m readonly -q
   ```

   Expect 45 passed.

## Undo a restore

Before every restore, take a fresh dump (see Backup) named `…_before_restore.sql`. Restoring that dump the same way undoes the restore.

## Limits of this baseline

* Seed time slots are **fixed dates: 2026-12-09 to 2026-12-11**. The seed script writes them relative to the day it is loaded, but a dump freezes them. After 2026-12-11 the restored seed has **no future slot** to book. To get new dates, either:
  * a person reloads the human-reviewed seed, which is an open item (S-04 in `SQL_REMEDIATION_QUEUE.md`), or
  * an admin adds slots in the admin console during the demo.
* Any data-changing test run pollutes this database again. Restore before each demo.
