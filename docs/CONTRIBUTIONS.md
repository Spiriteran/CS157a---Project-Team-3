# Team contributions and Git conventions

## From git history

Commit authorship shows who committed, not who wrote each line. Each member should confirm their own row.

| Git author | Work visible in commits |
|---|---|
| RishilPatel05 | interactive facility map, availability on the map, details modal, directions (11-30 to 12-03) |
| Andrew Song (also committed as spiriteran, same address) | initial project, sign-in and account pages, e-mail verification, discussions, `AdminServlet`, `CommunityServlet`, UI refresh (09-22 to 12-01) |
| StanchPillow55 | schema, servlets, booking and administration, JSP pages, tests, SQL integration |

## AI assistance

AI agent sessions were used for application code, tests and documents, including commits made under StanchPillow55 with no marker in the message.

## SQL authorship

- Supplied statement batches are kept verbatim in `sql/team/received/`.
- `audit/sql_authorship.json` records 74 statements that StanchPillow55 supplied and states they wrote: 62 as their own and 12 as reviewed, because their text matches earlier AI-generated SQL. Statements with no entry are not claimed for any member.
- `audit/tools/sql_provenance.py` classifies the current statements against history. It is change tracking, not proof of authorship.
- `audit/SQL_INTAKE_R4.md` records the intake of the first batch, including which statements match earlier agent-generated text.
- Commits `a9c5cdc`, `b9a5ae1`, `2edff67` and `d87a824` contain SQL written in agent sessions.

## Git conventions

- Work on a feature branch from up-to-date `main`; merge through a reviewed pull request.
- One coherent change per commit, with a present-tense message that states the effect.
- Stage explicit paths and read the staged diff.
- Do not rewrite or force-push shared history.
- Never commit credentials, build output, database dumps or test-run records.

## Team coordination and meeting minutes

There are no formal meeting minutes. The team coordinated mainly through Discord and informal in-person discussions, and no records have been reconstructed after the fact.
