# Handoff: rehearsal checkpoint (2026-12-03)

**Checkpoint (accepted):** commit `74c71ab` on `bradley-dev` + `city_recreation` restored to the clean pre-test baseline.
The deployed WAR sha256 is `473da7ea11cc…`. Since the checkpoint: no data-changing tests, no app changes, no SQL, no push, no merge.
Work resumes after the team meeting.

| # | Deliverable | File |
|---|---|---|
| 1 | Backup and restore procedure (incl. GTID directive exclusion) | `RESTORE_PROCEDURE.md` |
| 2 | Run records: latest full regression vs. post-restoration read-only check | `../../e2e/results/RUN_RECORDS.md` |
| 3 | Rehearsal runbook (accounts, spaces, future slots, verified workflows) | `REHEARSAL_RUNBOOK.md` |
| 4 | Meeting agenda | `MEETING_AGENDA.md` |
| 5 | Remaining human SQL operations incl. H-21 (no SQL) | `HUMAN_SQL_SUMMARY.md` |
| 6 | Outstanding decisions and instructor questions | `OPEN_QUESTIONS.md` |
| 7 | Commands: start, single FR, full suite, restore | `COMMANDS.md` |
| 8 | Git state | below |

## 8. Local Git state (checked 2026-12-03)

* **Branch** `bradley-dev` at `74c71ab`. No upstream; never pushed. No stash.
* **Relative to `origin/main`:** 23 commits ahead, **1 behind**. `origin/main` gained `c1f4a17` (Rishil, 2026-12-03 08:39, map rework plus a map-query edit).
  * A dry-run merge (nothing written) conflicts in `src/main/webapp/explore.html` and `src/main/webapp/css/app.css`.
  * Not merged: integration waits for the meeting.
* **Local `main`** is stale at `9df1bea`.
* **Source under test:** `git diff 74c71ab -- src` is empty, so the deployed build matches the checkpoint.

**Uncommitted, all documentation or ignore rules from this handoff:**

| Path | Change |
|---|---|
| `.gitignore` | adds `audit/evidence/` and `audit/recovery/` so agent SQL evidence and recovery files cannot be committed |
| `audit/BUG_REGISTER.md` | N-04 resolved by the restore; local backup path removed |
| `audit/FR_DECISION_REGISTER.md` | D-09 superseded; D-16 restore and checkpoint added |
| `audit/REHEARSAL_READINESS.md` | the "before a demo" line named a backup that is not clean; corrected, local path removed |
| `audit/VALIDATION_REPORT.md` | local backup path removed |
| `audit/handoff/` (new) | this handoff |
| `e2e/results/RUN_RECORDS.md` (new) | run index |
| `e2e/results/runs/20261202_235320_74c71ab_473da7ea11cc.json` (new) | post-restoration read-only record (read-only file) |

**Ignored, never to be committed:** `audit/evidence/` and `audit/recovery/`. Neither is in any commit (`git ls-files` shows 0).

### Before anything is pushed: privacy review

The following are **committed locally in `74c71ab`** and would become public on push:

* `e2e/results/manifest.json` and the 8 `b6f18f4` run records: absolute paths under the owner's home directory, including the local backup file name; DB user `root@localhost`. **No password.**
* `audit/TEST_MANIFEST.md`, line 8: the same backup path. This file is generated from the immutable full-run record, so it was left as-is.
* `audit/screenshots/`: demo-data pages only (seed accounts, test-run spaces).

Options, for the owner to decide (T-7): drop these from the push, or sanitize them in a new commit. Either way they stay in `74c71ab` unless that unpushed commit is amended, which needs approval because it rewrites local history. The harness writes absolute paths into future records too; changing that is a code change for after the meeting.

**Kept outside the repo:**

* Backup dumps, their checksums and the restore notes: the owner's backup directory.
* DB connection settings: the dev Tomcat's `bin/setenv.sh`.
