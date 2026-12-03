# Quarantined legacy suite

These files (from commit d87a824) are kept for history but are **not collected** by pytest
(`e2e/conftest.py` sets `collect_ignore`). They break the project rules now in force:

- `conftest.py` loads `schema.sql` as MySQL `root` after rewriting the database name with a regex
  ("unchecked database-name replacement").
- `helpers.py` contains SQL written by an agent session (the `Db` helper and seed tweaks), which the
  course rule "SQL must be human-written" does not allow.

Do not run them. The replacement suite lives in `e2e/` and contains no SQL. Database evidence
comes from the application's own pages and endpoints, which reuse the team's existing queries.
