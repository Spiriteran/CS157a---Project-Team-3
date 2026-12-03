# Course alignment checklist (checked 2026-12-03)

Sources: `Project_Final Report & Demo.pdf`, the Fall 2026 syllabus, the 3-Tier slides. Nobody has contacted the instructor.

## Deliverables

| Item | Requirement | State in the repo | Owner / risk |
|---|---|---|---|
| Final report (PDF) | functional requirements, corrected ERD, schemas, implementation with screenshots of query/insert/update/delete | **not in the repo** | team |
| ERD | corrected and updated from the design report (handoff lists the fixes: `payment_method_stub`, `billing_address`, `expires_at`, CITY.state, reservation multiplicity, IMAGE XOR) | not in the repo; the D-18 paid-access model would change SPACE | team; waits on D-18 |
| ≥ 10 tables × ≥ 10 tuples | "at least 10 tables … each table must contain at least 10 tuple instances" | 15 tables; 13 have ≥ 10 rows, ROLE 3 and SLOT_LOCK 4 (H-11). Passes the "10 tables" reading; a stricter reading wants every shown table to have ≥ 10 | CT-01 (person counts in Workbench) |
| Workbench screenshots | each table's content | not taken | team, after the seed rework |
| `Team3_Project.zip` | report PDF, exported MySQL database files, all source code | not built. The export must be the **clean** seed, not a test-run DB | team; due **Dec 10, 11:59 pm** (report PDF), Canvas |
| Final code in GitHub | syllabus final-exam slot: "Final revision code due in Github at 1pm" on 12/10 | `bradley-dev` is unpushed; `origin/main` is at `c1f4a17` | **earliest deadline: Dec 10, 1:00 pm** |
| Peer evaluation | the syllabus lists it in the 12/10 final-exam slot; the team's note says Dec 12 | — | confirm the date in Canvas |
| Demo | every member demos their own code (12 min + 2 Q&A) | rehearsal runbook exists (`handoff/REHEARSAL_RUNBOOK.md`) | each member |
| Meeting minutes | syllabus: all artifacts, **including meeting minutes**, stored in GitHub | **none in the repo** | team |

## Rules

| Rule | State |
|---|---|
| SQL written by people; AI-generated homework answers count as cheating | 56 generated occurrences to be replaced (`HUMAN_SQL_ASSIGNMENT.md`); ledger empty |
| Spring Boot and REST API not allowed; JSP taught, scriptlets discouraged | **not compliant**: 15 JSON routes called by `fetch` (`ROUTE_MIGRATION_PLAN.md`) |
| MySQL required; BCNF expected | MySQL; the D-18 placement options are written to keep BCNF |
| Verbal verification of contributions | each member must be able to explain their SQL and code |

## Repository and contributions

* **Repository.** `Spiriteran/CS157a---Project-Team-3`, **public**, created early in the term (the syllabus required a public repo and a collaborator invitation to the instructor by 9/14). Whether the invitation was sent cannot be checked from here (T-10).
* **Name.** The repo name uses "Team-3"; the zip must be named `Team3_Project.zip` (no hyphen). Use the zip name exactly as the instructions give it.
* **Branches** (local view): `main` (stale, `9df1bea`), `bradley-dev` (`74c71ab`, unpushed, 23 ahead and 1 behind `origin/main`), `fix/sql`, `fix/app`, `Andrew`, `Bradley`. Remote branches: `origin/main` `c1f4a17`, `origin/Andrew`, `origin/Bradley`, `origin/feature/interactive-map`.
* **Commit authors** across all refs: StanchPillow55 27; Andrew Song 5; Spiriteran / spiriteran 6 (same person per T-2, to be confirmed); RishilPatel05 / Rishil Patel 6. Details in `CONTRIBUTION_FINDINGS.md`.
* **Public-repo privacy (T-7).** The committed run records in `74c71ab` contain local absolute paths, a backup file name and the DB user name, and would become public on push. Decide before pushing.
* Nothing was pushed, merged, deleted or rewritten.
