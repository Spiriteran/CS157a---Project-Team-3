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

@pytest.mark.sub("FR01-f", "FR01-g", "FR06-e")
def test_fee_filters():
    """Entry-fee and booking filters on search and map (scenarios S1-S5)."""
    blocked_sql("PAY-00/PAY-01", "P1 approved; schema and seed not yet written by a person")


@pytest.mark.sub("FR02-b")
def test_fee_details():
    """Details show entry fee, booking mode and fee, notes and the informational link."""
    blocked_sql("PAY-00/PAY-01", "P1 approved; schema and seed not yet written by a person")


COMBINATIONS = [  # PAYMENT_DEMOTION_PROPOSAL.md section 5: (entry, booking mode, booking fee)
    ("free", "none", "-"), ("paid", "none", "-"),
    ("free", "optional", "free"), ("free", "optional", "paid"),
    ("free", "required", "free"), ("free", "required", "paid"),
    ("paid", "optional", "free"), ("paid", "optional", "paid"),
    ("paid", "required", "free"), ("paid", "required", "paid"),
]


@pytest.mark.sub("FR03-c", "FR05-d", "FR05-e", "FR05-f")
@pytest.mark.parametrize("entry,mode,fee", COMBINATIONS)
def test_bookability_from_booking_mode(entry, mode, fee):
    """Each valid combination shows entry and booking independently; booking refused only for mode none."""
    blocked_sql("PAY-00, R-03, B-04", "bookability still comes from access_mode")


@pytest.mark.sub("FR22-c")
def test_confirm_shows_mock_fee():
    """Confirm step shows the booking fee and the saved card stub, and charges nothing."""
    blocked_sql("PAY-00/PAY-01", "no booking fee attribute yet")


@pytest.mark.sub("FR28-d")
def test_admin_edits_fee_attributes():
    """Admin sets entry fee, booking mode and booking fee with validation."""
    blocked_sql("PAY-00/PAY-01", "P1 approved; schema and seed not yet written by a person")


# ---- demotion (D-17, DEM-01 / DEM-02) --------------------------------------------------------

# ("FR31-d", "FR31-e", "FR31-f", "FR31-g": replaced on 2026-12-03 by test_d17_concurrency.py (D-17 revised: demotion preserves bookings;
# the old expectation "demotion cancels outstanding bookings" is kept in subfeatures.SUPERSEDED).


# ("FR31-h": replaced on 2026-12-03 by test_d17_concurrency.py (D-17 revised: demotion preserves bookings;
# the old expectation "demotion cancels outstanding bookings" is kept in subfeatures.SUPERSEDED).



# FR27-d: moved to test_images.py on 2026-12-03 (image SQL integrated).


# ---- images, admin ---------------------------------------------------------------------------

# FR07-f: moved to test_images.py on 2026-12-03 (image SQL integrated).





# ---- cross-cutting -------------------------------------------------------------------------

def test_pages_navigate_without_json_api():
    """Every page works through server-rendered JSP and form posts; no page calls /api/* with fetch."""
    pending("Servlet/JSP migration in progress: 9 server-rendered views (home, events, discussions, favorites, profile, reservations, my events, admin locations, admin log), 6 static pages left; see REMEDIATION_R6.md section 1")


def test_fresh_seed_meets_course_minimums():
    """A fresh load gives valid demo data: row counts per table, eligible owners, real image files,
    relative future slots, no stale holds (CT-01, SD-07..SD-10, S-04)."""
    pending("seed rework is human work (HUMAN_SQL_ASSIGNMENT.md batch 5)")


@pytest.mark.sub("FR18-c")
def test_billing_only_for_paid_reservations():
    """D-18 rev: a free reservation (R1, R2) confirms without billing; a paid one (R3, R4) needs it; an access
    fee alone never asks for billing."""
    blocked_sql("PAY-01a, PAY-02 (R-03 output)", "no reservation_fee / is_reservable attributes yet")
