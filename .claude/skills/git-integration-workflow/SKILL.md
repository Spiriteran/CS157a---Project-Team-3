---
name: git-integration-workflow
description: Safely integrate existing and future collaborative Git work using feature branches, reviewable commits, tested integration candidates, and pull requests. Use when starting development, reconciling divergent branches, preparing a public push, resolving merge conflicts, recovering from poor historical Git hygiene, or preparing a release or submission. Preserve teammate attribution and uncommitted work, inspect publication risks, and obtain explicit approval before remote changes. Adapt to the repository's documented branch conventions; do not invent missing history or rewrite shared commits.
---

# Collaborative Git integration

## 1. Establish state before touching code

- Inspect `git status --short --branch`, current HEAD, worktrees, remotes and upstream tracking. Fetch relevant remotes; use current remote refs, not stale local branches.
- Compare exact commit IDs, merge bases, ahead/behind counts, and file-level diffs. Identify teammate branches, existing PRs, and changes not present in the candidate. Distinguish ancestry from equivalent functionality.
- Preserve existing dirty work, untracked files and local checkpoints. Use an isolated worktree or branch where appropriate. Never discard changes, stash blindly, or reset shared history. Record the original state and recovery path.
- Read repository conventions, assignment rules and relevant documentation. Use the actual integration target (normally `main`, or `develop` when specified).

## 2. Develop in reviewable units

- Branch from the intended up-to-date base, with descriptive names such as `fix/reservation-confirmation` or `docs/setup-guide`. Separate unrelated changes and coordinate overlapping files before concurrent edits.
- Keep code style, indentation, interfaces and project conventions. Update relevant tests and documentation alongside the feature.
- Stage explicit paths; inspect the staged diff. Commit coherent, independently understandable changes using imperative present-tense messages describing the effect, e.g. `Prevent confirmation of expired reservation holds`. Avoid generic messages, mixed-purpose commits, and including generated artifacts unless needed.
- Test each unit, record the exact command and result, and ensure a practical rollback exists (usually revert a coherent commit). Document dependencies where a commit cannot be reverted independently. Preserve the real author's identity. Do not manufacture authors or co-authorship.
- Where a repository uses fork-based contributions, synchronize with `upstream`, publish to the contributor's fork, and target the upstream integration branch. Otherwise use the agreed shared-repository feature branch.

## 3. Integrate locally before publication

- Create a local integration candidate from the intended feature branch. Record the source and target SHAs. Merge the latest target into the candidate rather than overwriting teammate changes. Inspect conflicts and reconcile behavior, not merely text; involve owners for ambiguous changes.
- For teammate commits absent from the candidate, determine whether they are genuinely missing, already equivalent, or superseded. Preserve attribution and integrate missing work with owner approval. Do not cherry-pick or merge old commits blindly.
- Build from the exact candidate; run targeted tests for affected features and integration boundaries, plus a full regression when release risk warrants it. Use isolated test data for mutating tests. Report failures, skips, untested paths and environment limitations explicitly.
- Inspect the complete outgoing diff and commits for credentials, secrets, personal information, machine-specific paths, dumps, screenshots, generated files and accidental changes. If sensitive material is already tracked or published, report it and seek an approved remediation; do not silently rewrite history. Never publish real secrets.

## 4. Approval, publication and PR

- Present the candidate SHA, changes, conflicts/resolutions, test evidence, publication findings, remaining gaps, and exact proposed remote branch/PR target. Stop for explicit approval before pushing, opening a PR, or changing a shared branch unless those actions were explicitly authorized for this candidate.
- Fetch again immediately before publication and check for remote movement. If the reviewed candidate is no longer current, re-integrate/retest as needed. Prefer fast-forward pushes. Do not force-push or rewrite shared history.
- Open a PR with a concise summary, scope, test results, known limitations, affected files, attribution and rollback notes. Request review from relevant teammates. Do not merge the PR without separate authorization or an explicit agreed workflow.
- After merge, fetch the target, verify the accepted commit and run appropriate smoke checks. Keep the release/submission archive, report, schema, exports and evidence tied to that commit. Delete only obsolete branches with permission.

## 5. Legacy repository cleanup

- For old work committed directly to personal branches or merged without PRs, establish an honest baseline. Inventory commits and feature ownership; document which historical changes were direct merges. Do not fabricate retrospective PRs, timestamps, commit messages or authors.
- Prefer forward-only corrections, a contribution/feature-to-commit map, a new integration PR and coherent new commits. A PR for current unmerged work is valid; do not imply it reviewed changes already merged.
- If old commits are mixed or hard to revert, document dependencies and a rollback approach; add tests and a known-good checkpoint. Do not claim history has become independently reversible. Only consider interactive rebase/squash for unpublished, solely owned work with explicit approval and a recoverable checkpoint. Preserve attribution; never rewrite shared or teammate history to make it look cleaner.
- Align with course Git slides: feature branches, reviewable PRs, testing, documentation, style consistency and present-tense commit messages. The slides also describe squashing a contributor's own commits before a PR; apply only when safe and appropriate, not retroactively to shared history.

## 6. Handoff format

Report source/target refs and SHAs, worktree state, branch divergence, integration and conflict decisions, commits with author/scope, test commands/results and skips, publication review findings, outstanding blockers, rollback path, and the next approval boundary. Distinguish completed actions from proposed actions. Never claim a push, merge, PR or test occurred without evidence.

## This repository (City Recreational Spaces Navigator, CS157A Team 3)

- Public repository. Integration target is `main`; personal branches are `Bradley`, `Andrew`, `feature/interactive-map`.
- Branch from the intended base as `feat/…`, `fix/…`, `docs/…` or `integration/…`.
- Build with `mvn clean package`; deploy to Tomcat 11. Run mutating browser tests only on a scratch database (see `e2e/README.md`). `schema.sql` names the development database, so load a renamed copy.
- New SQL is written by team members from `audit/SQL_ASSIGNMENT_FINAL.md`; copy received statements verbatim and keep their author line.
- Never commit database dumps, `audit/answers/`, `audit/evidence/`, `audit/recovery/`, or files holding local paths or credentials.
- Do not add AI co-author or attribution lines to commits or pull requests.
