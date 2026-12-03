# PR candidate register (target: `main`)

Nothing is pushed, no PR is open, and nothing is merged. Each of those needs Bradley's approval.

## Branch state

| Ref | Commit | Notes |
|---|---|---|
| `origin/main` | `000e250` (spiriteran) | Ancestor of `bradley-dev`; local `main` is `9df1bea`, one commit behind |
| `bradley-dev` (local) | `b6f18f4` + uncommitted verification-gate work | ahead of `origin/main`; the deployed WAR was built from this working tree |
| `Bradley` (local and origin) | `da2644f` | Base of `bradley-dev`; untouched |

## Candidate: `bradley-dev` → `main`

**Eligible now: No.**

1. **SQL provenance (H-21).** The range `origin/main..bradley-dev` contains agent-written SQL (`a9c5cdc`, `2edff67`, `b9a5ae1`, `d87a824`). The course rule requires SQL to be human-written. This cannot go to main until a person reviews or rewrites those statements.
2. **Unverified behavior.** Data-changing tests now run against the owner's dev DB (D-15); see TEST_MANIFEST.md for per-FR status. FRs that are still PARTIAL or BLOCKED_SQL (images H-14, cities H-15, logs H-19, phone change H-4) block a claim of completeness. The verified pieces (guest privacy, legacy-route shutdown, search, map) depend on servlets that `a9c5cdc` introduced, so cherry-picking them onto `main` would carry that SQL along.

**When both are cleared:**
- Cut `candidate/fr-verified` from `origin/main`.
- Merge `bradley-dev` with `--no-ff` so teammates' commits keep their authorship.
- Run `pytest e2e` against the isolated DB and attach `e2e/results/manifest.json` to the PR.

The PR body should list the FR statuses from `FR_DECISION_REGISTER.md` and the handoff items still open.

## Verified commits and dependencies (2026-12-02)

| Commit | Content | Verified by | Depends on | Eligible alone? |
|---|---|---|---|---|
| `ce60d40` (Rishil) | map polish | readonly map tests | `3d6665f` (in main) | **Yes in principle.** No SQL. Rishil can open it from `origin/feature/interactive-map` |
| `5b04643` | accounts/events security on existing queries | full run | `a9c5cdc`, `d87a824` servlets (GENERATED SQL) | No |
| `79fcc92` | front end + ImageStore | full run | `5b04643` | No (inherits) |
| `9fd82be`, `813484c`, `b6f18f4` | tests and docs | n/a | — | Docs could go alone, but they describe code that is not in main |
| working tree (this pass) | B-22..B-26 fixes, fail-closed DB mode, `/api/health/db`, restored tests | full run on WAR `473da7ea…` | all of the above | No |

Every app-code commit after `origin/main` depends on servlets whose SQL is classified GENERATED in
`audit/sql_provenance.json`. None is eligible until those statements are in the human-replacement
ledger (`audit/sql_authorship.json`, currently empty). No candidate branch was cut: it would not be
retestable without the same SQL.

## Attribution and reachability

Superseded by `CONTRIBUTION_FINDINGS.md`. Correction to the earlier table: Andrew's branch commits are
not ancestors of `main` or `bradley-dev`, but their content **is** in both. It reached `origin/main`
as the squashed commit `000e250` (spiriteran, the same e-mail as Andrew Song). His CommunityServlet
was later dropped in the agent merge `b9a5ae1`. No history was changed.
