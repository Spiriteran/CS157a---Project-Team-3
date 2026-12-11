"""Unit tests for the FR/subfeature aggregation rules. No browser, no deployment, no database."""
import pytest

from subfeatures import CATALOG, all_ids, fr_status, subfeature_status

pytestmark = [pytest.mark.readonly]


def test_subfeature_needs_a_test_and_every_test_passing():
    assert subfeature_status([]) == "NOT_RUN"
    assert subfeature_status(["PASS"]) == "PASS"
    assert subfeature_status(["PASS", "PASS"]) == "PASS"
    assert subfeature_status(["PASS", "FAIL"]) == "FAIL"
    assert subfeature_status(["PASS", "BLOCKED_SQL"]) == "BLOCKED_SQL"
    assert subfeature_status(["PASS", "XFAIL"]) == "XFAIL"
    assert subfeature_status(["PASS", "NOT_RUN"]) == "NOT_RUN"
    assert subfeature_status(["BLOCKED_ENVIRONMENT", "FAIL"]) == "FAIL"


def test_fr_passes_only_when_every_subfeature_passes():
    assert fr_status({"FR01-a": "PASS", "FR01-b": "PASS"}) == "PASS"
    assert fr_status({"FR01-a": "PASS", "FR01-b": "NOT_RUN"}) == "PARTIAL"
    assert fr_status({"FR01-a": "PASS", "FR01-b": "XFAIL"}) == "PARTIAL"
    assert fr_status({"FR01-a": "PASS", "FR01-b": "FAIL"}) == "FAIL"
    assert fr_status({"FR01-a": "BLOCKED_SQL", "FR01-b": "BLOCKED_DECISION"}) == "BLOCKED_SQL"
    assert fr_status({}) == "NOT_RUN"


@pytest.mark.parametrize("status", ["XFAIL", "BLOCKED_SQL", "BLOCKED_DECISION", "BLOCKED_ENVIRONMENT", "NOT_RUN"])
def test_no_non_pass_status_counts_as_pass(status):
    assert subfeature_status([status]) != "PASS"
    assert fr_status({"FR02-a": subfeature_status([status])}) != "PASS"


def test_manifest_tool_counts_untested_subfeature_as_not_run():
    import importlib.util
    import pathlib
    spec = importlib.util.spec_from_file_location(
        "mtm", pathlib.Path(__file__).resolve().parents[1] / "audit/tools/make_test_manifest.py")
    mtm = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mtm)
    _, subs, frs = mtm.aggregate([{"subs": ["FR05-a", "FR05-b"], "status": "PASS"}])
    assert subs["FR05-c"] == "NOT_RUN" and frs["FR05"] == "PARTIAL"
    _, subs, frs = mtm.aggregate([{"subs": ["FR04-a"], "status": "PASS"}])   # FR04 has one subfeature
    assert frs["FR04"] == "PASS"


def test_catalog_ids_are_unique_and_well_formed():
    ids = all_ids()
    assert len(ids) == len(set(ids))
    assert all(fr.startswith("FR") and len(fr) == 4 for fr in CATALOG)
