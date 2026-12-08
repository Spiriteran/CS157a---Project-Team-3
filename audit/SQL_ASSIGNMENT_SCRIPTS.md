# SQL assignment: standalone scripts (2026-12-08)

**Completed 2026-12-08.** S-1 to S-10 were supplied and applied. All three scripts run on a fresh load, and every commented-out bad insert in `constraint_tests.sql` is rejected by its intended constraint. The tables below record what was asked.

The application does not read these scripts. They are the SQL you hand in and run in Workbench.
Style: one comment per statement describing what it does.

Checked by running each script against a fresh load of the current `schema.sql` in a throwaway database.
References to "your 12-08 statement" are lines in `sql/team/received/SQL_R7_SUPPLIED_20261208.sql`.

## Required: these statements failed

All fail with `Unknown column 'access_mode'`.

| # | File and line | Requirement | What the statement must now do | You already wrote it? | Check |
|---|---|---|---|---|---|
| S-1 | `functional_requirements.sql:27` | FR-2 details of one space | return the access fee, reservable flag, reservation fee and description instead of access mode and price; hide inactive space, facility or city | yes, line 116; put a space id in place of `?` | space 3 gives 1 row |
| S-2 | `functional_requirements.sql:83` | FR-5 spaces with access labels | list active spaces with the three access columns. If the script should print a label, derive it from the fees and the reservable flag (table below) | the columns, yes, line 136; the label, no | 12 rows |
| S-3 | `functional_requirements.sql:104` | FR-6 map | map columns with the new access fields, active only, coordinates present, one city | yes, line 156; it has no city filter, `ORDER BY` or closing `;`, so add the city and the `;` | San Jose gives 4 rows |
| S-4 | `general_user_functional_requirements.sql:43` | FR-13 favorite spaces | new access columns, plus whether the space is still available | yes, line 242; put a user id in place of `?` | user 1 gives 2 rows |
| S-5 | `constraint_tests.sql:7` | test setup | create the test space using only columns that still exist | no | the insert succeeds; the rest of the script already runs |

Labels the application shows, if you want S-2 to match:

| Access fee | Reservable | Reservation fee | Category |
|---|---|---|---|
| 0 | no | 0 | Open play |
| 0 | yes | 0 | Free to reserve |
| any fee above 0 in either column | | | Pay to play |

## Recommended: these run, but no longer match the application

| # | File and line | Difference | Your statement |
|---|---|---|---|
| S-6 | `functional_requirements.sql:10` | search does not hide inactive cities | line 180 |
| S-7 | `general_user_functional_requirements.sql:3` | sign-in does not read the activation flag or billing columns | line 14 |

## Recommended: test the new constraints

`constraint_tests.sql` has nothing for the three checks added today. Follow the file's pattern (a failing insert left commented out):

| # | Case that must be rejected |
|---|---|
| S-8 | negative access fee |
| S-9 | negative reservation fee |
| S-10 | a non-reservable space with a reservation fee above 0 |

The script inserts a test city and facility but then uses id 1 rather than the new rows. It runs, so changing that is optional.

## Feasibility: one script per role

**Feasible and low risk.** No code, build or test depends on these files. Only comments and documents mention them.

| File | Contents | State today |
|---|---|---|
| `schema.sql` | tables, constraints, sample data | exists |
| `functional_requirements.sql` | guest, FR-1 to FR-7 | runs on a fresh load |
| `general_user_functional_requirements.sql` | general user, FR-8 to FR-16 | runs on a fresh load |
| `reservation_user_functional_requirements.sql` | reservation user, FR-17 to FR-27 | **built 12-08**, runs on a fresh load |
| `admin_user_functional_requirements.sql` | administrator, FR-28 to FR-32 | **built 12-08**, runs on a fresh load |

**The two new files are built** from the statements the application runs. Each `?` is replaced by a sample value, one-line statements have line breaks, locking sequences are wrapped in `START TRANSACTION` / `COMMIT`, and `SET @... = LAST_INSERT_ID()` carries new ids forward. Run each on a fresh load of `schema.sql`. Queries that check for a conflict correctly return no rows.

Cautions:
- `ADMIN_USER_SQL_PROPOSAL.md` and `RESERVATION_USER_SQL_PROPOSAL.md` are old drafts (the admin one still uses `access_mode`). Copy from the application, not from them.
- The files would mix statements from several batches and some of unrecorded authorship. They should carry no author lines unless the team supplies them.
- Shared statements (log writing, row locks) appear in every sequence that runs them.

**Folding today's changes into `schema.sql`** is also feasible, and is what "the rest goes into schema.sql" would mean. Today the four changes sit after the sample data as `ALTER` and `UPDATE`. To fold them in, edit `CREATE TABLE USER`, `CREATE TABLE SPACE` and the two `INSERT INTO SPACE` blocks, then delete the four statements at the end. That is yours to write. I can verify it by comparing the tables and rows produced before and after, and then apply the same change to `workbench_setup.sql`.
