# PR candidate register (target: `main`)

Nothing is pushed, no PR is open, and nothing is merged. Each of those needs Bradley's approval.

## Branch state

| Ref | Commit | Notes |
|---|---|---|
| `origin/main` | `000e250` (spiriteran) | Ancestor of `bradley-dev`; local `main` is `9df1bea`, one commit behind |
| `bradley-dev` (local) | `9fd82be` | 20 commits ahead of `origin/main`; this session added `5b04643`, `1cdf97d`, `79fcc92` and `9fd82be` |
| `Bradley` (local and origin) | `da2644f` | Base of `bradley-dev`; untouched |

## Candidate: `bradley-dev` → `main`

**Eligible now: No.**

1. **SQL provenance (H-21).** The range `origin/main..bradley-dev` contains agent-written SQL (`a9c5cdc`, `2edff67`, `b9a5ae1`, `d87a824`). The course rule requires SQL to be human-written. This cannot go to main until a person reviews or rewrites those statements.
2. **Unverified behavior (H-13).** Every data-changing FR is BLOCKED_ENVIRONMENT. The rule "isolate verified commits onto a candidate branch" cannot be applied usefully yet. The verified pieces (guest privacy, legacy-route shutdown, search, map) depend on servlets that `a9c5cdc` introduced, so cherry-picking them onto `main` would carry that SQL along.

**When both are cleared:**
- Cut `candidate/fr-verified` from `origin/main`.
- Merge `bradley-dev` with `--no-ff` so teammates' commits keep their authorship.
- Run `pytest e2e` against the isolated DB and attach `e2e/results/manifest.json` to the PR.

The PR body should list the FR statuses from `FR_DECISION_REGISTER.md` and the handoff items still open.

## Attribution and reachability (checked at `9fd82be`)

| Contributor work | Ref | In `bradley-dev`? | Preserved |
|---|---|---|---|
| Rishil Patel: interactive map polish | `origin/feature/interactive-map` `ce60d40` | Yes, merged in `1cdf97d` with original commit and author kept; CSS conflict resolved by keeping both sides' rules | Yes |
| PR #1 / #2 / #3 heads | `553dd94`, `48d8850`, `3d6665f` | Yes | Yes |
| Andrew Song / spiriteran: `Andrew` branch | `origin/Andrew` `e51b9ed`, local `Andrew` `1bdc9d0` | **No.** Not in `main` or `bradley-dev` (AdminServlet/CommunityServlet versions, schema table removals, discussions page) | Yes: both refs untouched and reachable |
| spiriteran: UI and features in main | `000e250` | Yes (ancestor) | Yes |

This session deleted no branch, rewrote no history and amended only its own unpushed commit (`9fd82be`). Where Bradley's code duplicates a feature from the `Andrew` branch (admin console, discussions), it is an alternative implementation; Andrew's version stays on its branch for the team to compare. No commit carries an AI co-author line.
