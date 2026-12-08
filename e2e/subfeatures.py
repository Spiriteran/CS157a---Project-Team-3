"""Subfeature catalog: the independently testable operations inside each FR.

Rule (enforced by audit/tools/make_test_manifest.py and checked by test_aggregation.py):
- A subfeature is PASS only if it has at least one test and every test tagged with it PASSED.
- An FR is PASS only if every one of its subfeatures is PASS.
- SKIPPED/BLOCKED_*/XFAIL/NOT_RUN never count toward PASS; any FAIL makes the FR FAIL.
"""

CATALOG = {
    "FR01": {"a": "partial name match", "b": "city filter", "c": "type filter",
             "d": "availability/date filter", "e": "past date and bad date handled",
             "f": "entry-fee filter (D-18)", "g": "booking filter: not bookable / free / paid (D-18)"},
    "FR02": {"a": "details modal: type, access, price, facility",
             "b": "fee details: entry fee, booking mode and fee, notes, info link (D-18)"},
    "FR03": {"a": "only future slots listed", "b": "closed/occupied slots not reservable",
             "c": "walk-in spaces show no booking times (D-18)"},
    "FR04": {"a": "exactly the public events listed"},
    "FR05": {"a": "access-mode labels", "b": "OPEN_PLAY: no booking UI", "c": "OPEN_PLAY: booking API refuses",
             "d": "paid walk-in (W2) refuses booking (D-18 rev)", "e": "free reservable spaces (R1, R2) book without billing (D-18 rev)",
             "f": "paid reservation (R3, R4) shows the fee and needs billing (D-18 rev)"},
    "FR06": {"a": "pins link to availability", "b": "city select incl. empty city", "c": "Fremont marker",
             "d": "event links to public events",
             "e": "map fee filters (D-18)"},
    "FR07": {"a": "private event 404 for guests", "b": "no e-mails/ids to guests", "c": "no RSVP/comment controls for guests",
             "d": "signed-in stranger gets 404", "e": "member pages require sign-in",
             "f": "private-event images hidden from outsiders (H-14)"},
    "FR08": {"a": "new accounts start GENERAL_USER", "b": "duplicate e-mail and bad phone refused"},
    "FR09": {"a": "legacy auth routes disabled", "b": "session id renewed at sign-in", "c": "sign-out ends session",
             "d": "off-site next rejected", "e": "same-site next kept", "f": "contexts independent"},
    "FR10": {"a": "upgrade with phone code", "b": "wrong code / other phone refused", "c": "2FA asked at later sign-in"},
    "FR11": {"a": "profile shows role and 2FA", "b": "phone change after registration"},
    "FR12": {"a": "preferences persist", "b": "invalid preferences refused"},
    "FR13": {"a": "add, list, remove", "b": "no duplicates", "c": "no cross-account change"},
    "FR14": {"a": "RSVP to public event", "b": "RSVP transitions", "c": "private RSVP needs invitation"},
    "FR15": {"a": "post comment", "b": "length limit", "c": "comments always enabled (hosts cannot disable)"},
    "FR16": {"a": "delete own comment", "b": "others' comment refused"},
    "FR17": {"a": "signed-out booking refused", "b": "general user refused on both routes", "c": "no booking UI for general users"},
    "FR18": {"a": "seeded ineligible users refused", "b": "missing billing refused, then allowed",
             "c": "billing required only for paid reservations; access fee alone never asks for it (D-18 rev)"},
    "FR19": {"a": "billing validation", "b": "setup form then reserve"},
    "FR20": {"a": "hold a slot", "b": "past and closed slots refused"},
    "FR21": {"a": "held slot refused to others", "b": "race: exactly one wins"},
    "FR22": {"a": "confirm and persist", "b": "someone else's lock refused",
             "c": "confirm shows the booking fee and charges nothing (D-18)",
             "d": "re-holding one's own live hold is refused and the original hold still confirms (R-08a path; M-HOLD-2 window shown in REMEDIATION_R5 §3)"},
    "FR23": {"a": "history lists own reservations"},
    "FR24": {"a": "move with space/date/time picker", "b": "others' reservation refused", "c": "started reservation cannot move"},
    "FR25": {"a": "cancel removes event, comments, RSVPs and frees slot", "b": "cancel warning dialog",
             "c": "cancel with event images", "d": "intruder cannot cancel"},
    "FR26": {"a": "create public/private event", "b": "one event per reservation", "c": "edit visibility",
             "d": "invite by exact e-mail", "e": "invite errors: duplicate, self, unknown", "f": "invitee sees and RSVPs"},
    "FR27": {"a": "endpoint gated: sign-in, reservation role, host/author only; unknown event 404", "b": "upload, list, retrieve, delete", "c": "file validation",
             "d": "concurrent first uploads respect the cap (N-05)"},
    "FR28": {"a": "facility and space create persist", "b": "city management", "c": "deactivated space hidden",
             "d": "edit space fee attributes (D-18)", "e": "facility edit, deactivate, reactivate (H-16)",
             "f": "space reactivate (H-17)"},
    "FR29": {"a": "slot create validation and overlap", "b": "RESERVED not writable by admin", "c": "admin changes slot status",
             "d": "concurrent overlapping slot creates: exactly one succeeds (A-08)"},
    "FR30": {"a": "admin cancel frees slot", "b": "admin moves another user's reservation"},
    "FR31": {"a": "role change takes effect", "b": "self-demotion refused", "c": "non-admins refused",
             "d": "demotion preserves CONFIRMED reservations (D-17 rev)",
             "e": "demotion neither releases nor extends holds; they expire normally (D-17 rev)",
             "f": "demoted user cannot confirm a hold; regained eligibility before expiry can (D-17 rev)",
             "g": "restoring the role restores access to preserved reservations (D-17 rev)",
             "h": "demotion and a concurrent confirm serialize on the user row (R-02 rev 2)",
             "i": "two admins demoting each other concurrently: one admin always remains (M-ADM-2)"},
    "FR32": {"a": "admin deletes comment", "b": "stored script never runs", "c": "log viewer", "d": "bookings and admin changes logged",
             "e": "admin deletes an event; the reservation survives (H-18)"},
}


# Superseded acceptance criteria, kept so historical run records stay interpretable.
# Key: subfeature id -> (text it had, decision that replaced it, date).
SUPERSEDED = {
    "FR31-d": ("demotion cancels outstanding bookings and their events (D-17)", "D-17 rev", "2026-12-03"),
    "FR31-e": ("demotion releases holds (D-17)", "D-17 rev", "2026-12-03"),
    "FR31-f": ("demotion keeps completed and cancelled history (D-17)", "D-17 rev", "2026-12-03"),
    "FR31-g": ("demotion rolls back completely on failure (D-17)", "D-17 rev", "2026-12-03"),
    "FR31-h": ("demotion and a concurrent confirm serialize on the user (D-17)", "D-17 rev (same intent, R-02 rev 2)", "2026-12-03"),
    "FR27-a": ("endpoint gated and reports pending SQL (501)", "N-03..N-13 integrated", "2026-12-03"),
    "FR05-d": ("paid walk-in refuses booking (D-18 first version)", "D-18 rev: still W2", "2026-12-03"),
    "FR05-f": ("mixed: paid entry plus optional paid booking (D-18 first version)", "D-18 rev: R4 (no OPTIONAL mode)", "2026-12-03"),
}


def all_ids():
    return [f"{fr}-{k}" for fr, subs in CATALOG.items() for k in subs]


STATUS_RANK = ["FAIL", "XFAIL", "BLOCKED_SQL", "BLOCKED_DECISION", "BLOCKED_ENVIRONMENT", "NOT_RUN", "PASS"]


def subfeature_status(statuses):
    """statuses: list of per-test statuses for one subfeature."""
    if not statuses:
        return "NOT_RUN"
    if "FAIL" in statuses:
        return "FAIL"
    if all(s == "PASS" for s in statuses):
        return "PASS"
    blocking = [s for s in statuses if s != "PASS"]
    return min(blocking, key=STATUS_RANK.index)


def fr_status(sub_statuses):
    """sub_statuses: {sub_id: status}. PASS only if every subfeature passed."""
    vals = list(sub_statuses.values())
    if not vals:
        return "NOT_RUN"
    if "FAIL" in vals:
        return "FAIL"
    if all(v == "PASS" for v in vals):
        return "PASS"
    if any(v == "PASS" for v in vals):
        return "PARTIAL"
    return min(vals, key=STATUS_RANK.index)
