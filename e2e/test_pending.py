"""Coverage requirements that are not implemented yet. Contains no SQL and touches nothing.

Each test only reports why it cannot run, so the manifest shows the gap instead of hiding it:
BLOCKED_DECISION (design not approved), BLOCKED_SQL (waiting for a human statement, see
audit/HUMAN_SQL_ASSIGNMENT.md) or PENDING (app work not built; reported as NOT_RUN).
Replace each with a real test when its blocker is cleared. None of these ever counts as a pass.
"""
import pytest

from conftest import blocked_sql

pytestmark = [pytest.mark.readonly]


def pending(why):
    pytest.skip(f"PENDING: {why}")


# ---- paid access (D-18, PAYMENT_DEMOTION_PROPOSAL.md section 3) -------------------------------

# Fee filters, fee details, bookability and billing rules: test_closeout.py (2026-12-08).


# ---- demotion (D-17, DEM-01 / DEM-02) --------------------------------------------------------

# ("FR31-d", "FR31-e", "FR31-f", "FR31-g": replaced on 2026-12-03 by test_d17_concurrency.py (D-17 revised: demotion preserves bookings;
# the old expectation "demotion cancels outstanding bookings" is kept in subfeatures.SUPERSEDED).


# ("FR31-h": replaced on 2026-12-03 by test_d17_concurrency.py (D-17 revised: demotion preserves bookings;
# the old expectation "demotion cancels outstanding bookings" is kept in subfeatures.SUPERSEDED).



# FR27-d: moved to test_images.py on 2026-12-03 (image SQL integrated).


# ---- images, admin ---------------------------------------------------------------------------

# FR07-f: moved to test_images.py on 2026-12-03 (image SQL integrated).





# ---- cross-cutting -------------------------------------------------------------------------

def test_fresh_seed_meets_course_minimums():
    """A fresh load gives valid demo data: row counts per table, eligible owners, real image files,
    relative future slots, no stale holds (CT-01, SD-07..SD-10, S-04)."""
    pending("seed rework is human work (HUMAN_SQL_ASSIGNMENT.md batch 5)")
