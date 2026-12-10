# Submission materials (2026-12-09)

Material for the report and `Team3_Project.zip`. The report itself is not drafted here.

| File | Contents |
|---|---|
| `ERD.md` | entity relationship diagram (Mermaid), from the foreign keys of `schema.sql` |
| `RELATIONAL_SCHEMAS.md` | 15 tables: columns, keys, checks, seeded row counts (13 have 10 or more rows; `ROLE` has 3, `SLOT_LOCK` 4) |
| `city_recreation_export.sql` | `mysqldump` of a fresh load; checked by loading it into an empty database |
| `screenshots/` | application pages and create, read, update and delete steps |
| `../audit/TEST_MANIFEST.md` | requirement-by-requirement test results |

Still to be made by a person: MySQL Workbench screenshots of the tables, and of the database before and after the screenshot steps.

## Screenshots

Taken from a fresh scratch database. The seeded image rows were deleted in that database first, because they point at files that do not exist.

| Files | Shows |
|---|---|
| 01 to 06 | guest pages: home, sign-in, registration, explore with map, events, discussions |
| 10 | read: own reservations |
| 11 to 13 | create: availability before, after booking, new row in the list |
| 14 | update: reservation cancelled |
| 15 to 17 | favorites, profile, own events |
| 20 to 22 | event image: before, created, deleted |
| 30 to 32 | administrator console, locations, system log |
| 33 and 34 | create: new space, form and result |

## Setup

See the repository `README.md`.

## Database export

```bash
mysqldump -u root -p --no-tablespaces city_recreation > city_recreation_export.sql
```

Run it against the final database if its data should differ from a fresh load. Seed dates are relative to the day of the load, so an export freezes them.

## Packaging

1. Freeze the commit.
2. From the repository root, archive the tracked source at that commit. This leaves out build output and uncommitted files.

```bash
git archive --format=zip --prefix=Team3_Project/ -o ../Team3_Project.zip HEAD
```

3. Add the report PDF to the archive.

```bash
zip ../Team3_Project.zip -j Team3_Report.pdf
```

4. Unzip into an empty folder, load `schema.sql`, run `mvn clean package` and open the application.

The archive includes `audit/`, which holds local folder paths and e-mail addresses. Decide whether to keep it.

## Contributions, from git history

Commit authorship shows who committed, not who wrote each line.

| Git author | Work visible in commits |
|---|---|
| RishilPatel05 | interactive facility map, availability on the map, details modal, directions (11-30 to 12-03) |
| Andrew Song (also committed as spiriteran, same address) | initial project, sign-in and account pages, e-mail verification, discussions, `AdminServlet`, `CommunityServlet`, UI refresh (09-22 to 12-01) |
| StanchPillow55 | schema, servlets, booking and administration, JSP pages, tests, SQL integration |

Commits under StanchPillow55 include work made in AI agent sessions, with no marker in the commit messages. SQL authorship is recorded separately in `audit/sql_authorship.json`, which the team fills in. Each member confirms their own row before it goes into the report.
