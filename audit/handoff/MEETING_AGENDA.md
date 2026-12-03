# Team meeting agenda: integration and human SQL

Checkpoint: `bradley-dev` at `74c71ab` (local, not pushed), with the clean seed restored.
Pre-read: `REHEARSAL_RUNBOOK.md`, `HUMAN_SQL_SUMMARY.md`, `OPEN_QUESTIONS.md`.

1. **Status (5 min).**
   * Full regression on build `473da7ea…`: 98 PASS, 0 FAIL, 8 blocked. 26 FRs PASS, 6 PARTIAL: FR-11, 24, 25, 27, 28, 32. Records: `e2e/results/RUN_RECORDS.md`.
   * This pass fixed five app bugs (B-22..B-26) and two test bugs (`audit/BUG_REGISTER.md`).

2. **Teammate implementations (15 min).**
   * Andrew: branch `origin/Andrew` (admin, community, discussions, auth/email verification). Its content reached `main` as the squashed commit `000e250` (spiriteran; same e-mail). Confirm the identity.
   * `CommunityServlet` was dropped in agent merge `b9a5ae1`. Decide whether to keep it (T-2).
   * Rishil: map commits `48d8850` and `3d6665f` (in `main`) and `ce60d40` (only in `bradley-dev`). Attribution is correct.
   * Source: `audit/CONTRIBUTION_FINDINGS.md`.

3. **Branch comparison (10 min).**
   * `origin/main` = `c1f4a17` (Rishil), on top of `000e250`. Local `main` is stale at `9df1bea`.
   * `bradley-dev` contains `000e250` but **not** `c1f4a17`: it is 23 commits ahead and 1 behind.
   * Same feature, different implementations:
     * admin console: Andrew's AdminServlet vs. AdminServlet + AdminConsoleServlet
     * discussions: DiscussionServlet versions
     * community vs. User/Event servlets
   * Decide which implementation survives per feature.
   * **New on `origin/main`: `c1f4a17` (Rishil, 2026-12-03).** It reworks the map (`explore.html`, `app.css`) and changes the map query in `FunctionalRequirementServlet` (optional city filter, new sort order). It supersedes much of `ce60d40`.
     * A dry-run merge into `bradley-dev` conflicts in `explore.html` and `app.css`; the servlet merges cleanly.
     * Its SQL edit needs a ledger entry by Rishil.
     * After the merge, the map tests (FR06-a..d) must be re-run.
     * Who resolves the conflicts?

4. **Human SQL remediation (20 min).**
   * Walk through `HUMAN_SQL_SUMMARY.md`: 32 Java operations (booking core first), 9 seed/script operations, 12 new operations, and 175 statements of unestablished authorship.
   * Assign owners; agree on the ledger process (author + replacement commit per ID). Settle "independent vs. reviewed" (instructor question 1).

5. **Remaining FRs (10 min).** Map each partial part to its SQL item:

   | FR | Blocked part | Item |
   |---|---|---|
   | FR-27 | upload / list / delete | N-03..N-06 |
   | FR-25c | cancel with images | N-01 |
   | FR-11b | phone change | N-02 |
   | FR-28b | city management | N-07 |
   | FR-32c/d | log viewer, log checks | N-11 |
   | FR-24c | started reservation cannot move | needs seed data |

   Also decide Q-2, Q-6 and Q-7.

6. **PR eligibility (10 min).**
   * No app-code commit after `origin/main` is eligible: each depends on GENERATED SQL, and the ledger is empty.
   * Rishil's map work now reaches `main` through `c1f4a17` itself. `ce60d40` (no SQL) is mostly superseded by it (T-4).
   * Agree on the path: rewrites land on `bradley-dev` → the checker shows them in the ledger → full suite → candidate branch from `origin/main` with `--no-ff` → PR reviewed by a teammate.
   * Source: `audit/PR_CANDIDATES.md`.

7. **Rehearsal logistics (5 min).** Seed slots expire after 2026-12-11 (T-5). Restore before each run. Decide what goes into the public repo (T-7).

8. **Instructor questions (5 min).** Agree on the list in `OPEN_QUESTIONS.md` and who sends it.
