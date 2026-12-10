# Proposed pull request (not opened)

- **From:** `integration/final-closeout`
- **Into:** `main`
- **Title:** Integrate final features: paid access, account deactivation, admin editing and JSP pages

## Summary
- Access fee, reservability and reservation fee are independent; only a paid reservation needs billing and a payment placeholder.
- Administrators can deactivate and reactivate accounts, change e-mail and phone, edit comments and move any reservation.
- Every page is served by a servlet and rendered by a JSP. The old static `.html` files are removed; their addresses still work.
- `CommunityServlet` and `ProfileServlet` are removed; `UserServlet` and `EventServlet` cover them.
- Directions and map changes from `main` are kept.

## Before merging
- **Reload the database from `schema.sql`.** Existing databases are not compatible.

## Tests
140 passed, 1 skipped, 32 of 32 requirements, at commit `228c299` on a scratch database (`audit/TEST_MANIFEST.md`). The skip is an old seed-data check. Later commits change documents only.

## Known limits
- Seeded image rows point at files that do not exist.
- The availability page shows a "Guest view" notice to signed-in users, and its footer names `city_recreation` whatever database is configured.
- SQL authorship records are not filled in.

## Rollback
Revert the merge commit and reload the previous `schema.sql`.
