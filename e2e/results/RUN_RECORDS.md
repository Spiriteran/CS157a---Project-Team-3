# Run records

Each pytest session writes `runs/<timestamp>_<git>_<war-sha12>.json`. Since 2026-12-03 the harness replaces `manifest.json` only when `E2E_WRITE_MANIFEST=1` is set, and `--collect-only` writes no record. (Before that, every session overwrote it.) Use this index to find a run. Record files are never edited after they are written; the two below are read-only on disk.

## Records of the rehearsal checkpoint (commit `74c71ab`)

| | Latest full regression | Post-restoration read-only check |
|---|---|---|
| File | `runs/20261202_234455_b6f18f4_473da7ea11cc.json` | `runs/20261202_235320_74c71ab_473da7ea11cc.json` |
| sha256 | `17a11e27e45e256316914235acac2103bf32913ed3f171128a701d993b4c3a68` | `a9658ca2fe2203cfe8b35a0383f0034a600c360d0972835c5e5a1c38b8aa98e1` |
| Selection | `-m full` (106 tests) | `-m readonly` (45 tests) |
| Result | 98 PASS, 6 BLOCKED_SQL, 1 BLOCKED_DECISION, 1 BLOCKED_ENVIRONMENT, 0 FAIL | 45 PASS |
| Git label in record | `b6f18f4`, dirty | `74c71ab`, clean |
| WAR sha256 | `473da7ea11cc…` | `473da7ea11cc…` (same deployed build) |
| Database state | Dev DB containing earlier test data. Data-changing tests enabled (owner opt-in D-15); effective DB checked through `/api/health/db` | Dev DB **after** restoring the clean seed. No data-changing tests; effective DB not queried (read-only runs skip that check) |
| What it supports | Per-FR / subfeature status in `audit/TEST_MANIFEST.md` | The restored seed serves every guest workflow. It is **not** a full regression |

**Why the labels differ:** the full run used the working tree that became `74c71ab`. Same source, same WAR hash; the commit was made afterwards. `git diff b6f18f4 74c71ab -- src/main` is the change set under test.

`manifest.json` equals the full-regression record (same sha256) and was left unchanged by the runs below.

## Collection-only records (not test runs)

These have 0 results. They come from `pytest --collect-only -m <expr>`, which was used to check marker selection (FR01 5, FR24 4, smoke 17, workflow 14, full 106, readonly 45, isolated 61). They show no test outcome.

`runs/20261202_234039…`, `…234040…`, `…234041…`, `…234042…`, `…234043…`, `…234044…`, `…234045…` (all `b6f18f4`).

## Privacy note

The record files contain the build machine's absolute paths (WAR path and, in the full run, the local backup file name) and the DB user name `root@localhost`. They contain no password. Review them before pushing: see `audit/handoff/HANDOFF.md` §8.

## Later runs (2026-12-03, after the checkpoint; no data changed)

| File | Selection | Browser | Result | Notes |
|---|---|---|---|---|
| `runs/20261203_111816_74c71ab_473da7ea11cc.json` | `test_aggregation.py test_pending.py` | not used | 9 PASS, 10 BLOCKED, 2 PENDING (NOT_RUN) | aggregation unit tests plus the new pending coverage list |
| `runs/20261203_111823_74c71ab_473da7ea11cc.json` | `-m "readonly and (FR05 or FR06)"` | headed Chrome, slow-mo 250 ms, screenshots and traces | 6 PASS, 2 BLOCKED_DECISION | demo of headed mode. Its screenshots and traces are under `artifacts/20261203_111823/` (git-ignored) |

Git label `74c71ab` with uncommitted harness changes (`conftest.py`, `subfeatures.py`, `test_aggregation.py`, `test_pending.py`); the app source and WAR are unchanged.

Two records written while editing (one from collect-only, one with an intermediate aggregation-test failure that has since been fixed) were deleted. They were untracked and less than a minute old.
