# Contribution findings (2026-12-02, read-only git inspection; history unchanged)

Evidence is commit metadata, ancestry (`git merge-base --is-ancestor`) and blob comparison.
Git metadata shows who committed text, not who wrote it; nothing here establishes SQL authorship.

## Identities

| Git identity | E-mail | Taken as |
|---|---|---|
| Andrew Song | superandrew06@gmail.com | Andrew |
| spiriteran / Spiriteran | superandrew06@gmail.com (same address) | Andrew (same e-mail; inference, confirm with him) |
| RishilPatel05 / Rishil Patel (GitHub noreply) | rishilpatel05@gmail.com | Rishil |
| StanchPillow55 | bgoochi12@gmail.com | Bradley (includes the agent-generated commits a9c5cdc, b9a5ae1, 2edff67, d87a824) |

## Andrew: the contradiction, resolved

Both earlier statements were partly right because they measured different things.

* **By commit reachability:** Andrew's branch commits 1bdc9d0, 9f99332, 0e00fd0, 859f7f7, 7e780b3, 6e5ae72 and
  e51b9ed are **not** ancestors of `main`, `origin/main` or `bradley-dev`. Only 906aa1a (Andrew Song) and
  915573e/9bda252 (spiriteran) are reachable from them.
* **By content:** 000e250 "changed ui + completed features" (spiriteran, 2026-12-01) **is** in `origin/main` and in
  `bradley-dev` (through merge b9a5ae1). It re-adds Andrew's branch work as a squashed copy:
  * AdminServlet, CommunityServlet and DiscussionServlet differ from `origin/Andrew` by 2 lines each (the
    `@WebServlet` annotation, replaced by web.xml mappings).
  * AuthServlet differs by 23 lines and ReservationServlet by 12.
  * discussions.html and register.html were reworked further.

  So Andrew's work reached `main` as copied content under the spiriteran identity, not as a merge.
* **Local `main` is stale:** the local branch stops at 9df1bea. `origin/main` is at 000e250.
* **What survives in `bradley-dev`:**
  * AdminServlet, DiscussionServlet, AuthServlet and ReservationServlet still exist. Agent commits rewrote them
    heavily (a9c5cdc, d87a824, 5b04643).
  * **CommunityServlet (`/api/community`) was dropped in merge b9a5ae1**, an agent-generated merge. Its
    favorites, RSVP and comment calls were superseded by UserServlet and EventServlet from a9c5cdc. In
    `origin/main`, discussions.html, events.html, explore.html and favorites.html still call `api/community`.
    `bradley-dev` does not.

## Rishil

| Commit | Author | Reachable from | Notes |
|---|---|---|---|
| 48d8850 Add interactive facility map | RishilPatel05 | origin/main, bradley-dev | |
| 3d6665f Add interactive map with space availability | RishilPatel05 | origin/main, bradley-dev | |
| 9280cef / 9df1bea merges of PR #2 and #3 | Rishil Patel (GitHub web merge) | origin/main, bradley-dev | PR head was `Spiriteran/feature/interactive-map` (Andrew's fork), but the commits are Rishil's |
| ce60d40 Polish interactive recreational spaces map | RishilPatel05 | bradley-dev only (merge 1cdf97d) | not in main |

The attribution is consistent: every map commit is authored by Rishil, and nothing of his was squashed or
re-authored. The PR branch name makes the PRs look like Andrew's; the commits say otherwise.
