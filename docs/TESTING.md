# Status and testing

All 32 requirements pass the automated browser suite: **140 passed, 1 skipped** at commit `228c299`, on a fresh scratch database (`TEST_MANIFEST.md`). Later changes to application code are limited to hiding the guest notice from signed-in users and removing the database name from page footers; the 43 affected tests passed.

The skipped case, `test_fresh_seed_meets_course_minimums`, is a data-quality placeholder rather than a requirement. Of its points, row counts, eligible accounts and relative slot dates are met; the sample data still names image files that do not exist and keeps expired holds.

## Known limits

- Sample `IMAGE` rows point at files that do not exist; upload images through the application.
- The sample data has no open slot for a free reservation; an administrator adds one on the admin page.
- Verification codes and payments are simulated.

## Running the tests

See `../e2e/README.md`. Run data-changing tests only against a scratch database.
