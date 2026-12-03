# Outstanding decisions and instructor questions

## Team decisions

| ID | Question | Current behavior (until decided) | Blocks |
|---|---|---|---|
| Q-2 | Is PAY_TO_PLAY reservable? (now part of D-18) | Bookable like RESERVATION_ONLY | `test_pay_to_play_policy` (BLOCKED_DECISION); Lap Pool demo |
| Q-6 | May admins book? | Allowed | nothing tested |
| Q-7 | ~~Demotion and existing reservations~~ decided by D-17 (cancel outstanding) | Kept; new bookings and moves refused | J10 covers only the refusal |
| T-1 | Who writes each H-21 replacement and each N-operation? (assignment) | ledger empty | every PR |
| T-2 | Restore Andrew's `CommunityServlet` (`/api/community`, dropped in agent merge `b9a5ae1`), or accept UserServlet/EventServlet as the replacement? Andrew to confirm that "spiriteran" is his account | superseded in `bradley-dev` | attribution, the main merge |
| T-3 | Integration path: `bradley-dev` → `main` (which has `000e250`, Andrew's squashed work) through a candidate branch with `--no-ff` merges? Who reviews? | nothing pushed | PR |
| T-4 | Rishil's new `c1f4a17` on `origin/main` supersedes most of `ce60d40`. Bring `c1f4a17` into `bradley-dev` (conflicts in `explore.html` and `app.css`), and keep or drop the `ce60d40` changes? `c1f4a17` also edits map query text, so Rishil should make the ledger entry | `bradley-dev` is 1 behind `origin/main` | the main merge; FR-06 retest |
| T-5 | Demo data dates: rehearse before 2026-12-09, or have a person write the reviewed seed (S-04) so slots are relative again? | seed slots fixed Dec 9–11 | demos after Dec 11 |
| T-6 | Keep testing on the owner's dev DB (D-15), or provision the restricted test DB (H-13, `H13_PROVISIONING.md`) for teammates? | dev DB + restore | parallel testing by teammates |
| T-7 | Do the run records (absolute local paths, backup file name, DB user name) and the `audit/screenshots` belong in the shared repo? | committed locally in `74c71ab`, not pushed | the push |
| T-8 | Image types: accept WebP once a decoder is added, or stay with JPEG/PNG? (D-14) | JPEG/PNG only | — |
| T-10 | Was the collaborator invitation to the instructor sent (syllabus, due 9/14)? Are meeting minutes, the report and the ERD going into the repo? | not in the repo | course compliance (`audit/COURSE_CHECKLIST.md`) |
| T-11 | G-01: delete R-12/R-13 (no page caller), or keep them as REPLACE tasks? D-17a..g demotion details; D-18 paid-access placement P1/P2/P3 | proposals only | `HUMAN_SQL_ASSIGNMENT.md`, `PAYMENT_DEMOTION_PROPOSAL.md` |
| T-9 | Schema expansions deferred by D-10: FR-02 description/hours/rules, city deactivation | none | FR-02 detail, N-07 |

## Questions for the instructor

1. **Generated SQL review.** May a team member keep an agent-generated statement after reviewing it and recording that, or must every generated statement be rewritten independently? This sets the ledger `kind` and the size of H-21.
2. **Pre-agent SQL of unestablished authorship (175 statements).** Is a teammate's confirmation of authorship enough, or is any further evidence needed?
3. **Seed data.** Do seed rows (users, billing, spaces, slots) count as "SQL" that must be human-written? Must the PBKDF2 hashes in the seed be produced by running our Java helper by hand?
4. **AI-written test harness.** The suite contains no SQL and drives only pages and endpoints. Is an AI-written harness acceptable as evidence for FR completion?
5. **Database permissions and provisioning.** Must the creation of a restricted test user and its grants be done by a person in Workbench (we assume yes; `H13_PROVISIONING.md` is a click-through checklist)?
6. **Squashed teammate commits.** Is a squashed copy of a teammate's branch, made by that teammate (`000e250`), acceptable attribution, or should the original commits be merged?
7. **Partial FRs at the deadline.** Can an FR that is functionally complete except for a part blocked on a human SQL operation be presented as partial?
