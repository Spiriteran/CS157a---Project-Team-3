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

@pytest.mark.sub("FR31-d", "FR31-e", "FR31-f", "FR31-g")
def test_demotion_cancels_outstanding_bookings():
    """Demote a user with two future bookings (one with event, images, RSVPs), a live hold and a
    completed booking: future ones CANCELLED with events gone, hold released, completed one kept,
    role changed, existing session refused; a forced failure leaves everything unchanged."""
    blocked_sql("DEM-01/DEM-02", "no statements list a user's outstanding reservations or release all holds")


@pytest.mark.sub("FR31-h")
def test_demotion_serializes_with_concurrent_confirm():
    """A confirm racing with a demotion of the same user is either cancelled by the demotion or refused
    after it; it is never left CONFIRMED (lock order user -> reservation -> slot -> hold)."""
    blocked_sql("R-02 (rev 2), DEM-01", "no locking eligibility read or demotion statements yet")


@pytest.mark.sub("FR29-d")
def test_concurrent_overlapping_slot_creates():
    """Two admins add overlapping slots to one space at once: exactly one succeeds, the other gets 409."""
    blocked_sql("A-08, A-04/A-05 (rev 2)", "no space-row lock statement yet")


@pytest.mark.sub("FR27-d")
def test_concurrent_first_uploads_respect_cap():
    """Simultaneous first uploads to an empty event or comment never exceed the image cap."""
    blocked_sql("N-03, N-05a/b (rev 2)", "no image statements yet")


# ---- images, admin ---------------------------------------------------------------------------

@pytest.mark.sub("FR07-f")
def test_private_event_images_hidden():
    """An outsider cannot list or fetch images of a private event or its comments."""
    blocked_sql("H-14", "no statements list or look up IMAGE rows")


@pytest.mark.sub("FR28-e")
def test_admin_facility_edit_and_reactivate():
    """Edit a facility, deactivate it (its spaces disappear for guests), reactivate it."""
    blocked_sql("H-16", "no statements update FACILITY rows")


@pytest.mark.sub("FR28-f")
def test_admin_space_reactivate():
    """A deactivated space can be made active again and is bookable afterwards."""
    blocked_sql("H-17", "no statement reactivates a SPACE")


@pytest.mark.sub("FR32-e")
def test_admin_deletes_event_reservation_survives():
    """Admin deletes an event with comments, images and RSVPs; the reservation stays CONFIRMED."""
    blocked_sql("H-18", "no statement deletes an EVENT by id for an admin")


# ---- cross-cutting -------------------------------------------------------------------------

def test_pages_navigate_without_json_api():
    """Every page works through server-rendered JSP and form posts; no page calls /api/* with fetch."""
    pending("Servlet/JSP migration in progress: M0 done, M1 1 of 6 pages (discussions); see ROUTE_MIGRATION_PLAN.md")


def test_fresh_seed_meets_course_minimums():
    """A fresh load gives valid demo data: row counts per table, eligible owners, real image files,
    relative future slots, no stale holds (CT-01, SD-07..SD-10, S-04)."""
    pending("seed rework is human work (HUMAN_SQL_ASSIGNMENT.md batch 5)")
