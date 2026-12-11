# Status and testing

All 32 requirements pass the automated browser suite: **141 passed, 1 skipped, 0 failed** at commit `99a0ad7`, built from a clean clone and run on a fresh scratch database (`TEST_MANIFEST.md`). After it, one commit reworded source comments and two error messages; 73 tests for the affected pages passed on that build. Other later commits change documents only.

The skipped case, `test_fresh_seed_meets_course_minimums`, is a data-quality placeholder rather than a requirement. Of its points, row counts, eligible accounts and relative slot dates are met; the sample data still names image files that do not exist and keeps expired holds.

## Known limits

- Sample `IMAGE` rows point at files that do not exist; upload images through the application.
- The sample data has no open slot for a free reservation; an administrator adds one on the admin page.
- Verification codes and payments are simulated.

## Running the tests

See `../e2e/README.md`. Run data-changing tests only against a scratch database.
