"""Writes audit/TEST_MANIFEST.md from an e2e results file.

Usage: python3 audit/tools/make_test_manifest.py [e2e/results/manifest.json]

Aggregation (e2e/subfeatures.py): a subfeature is PASS only if at least one test covers it and
every such test PASSED; an FR is PASS only if every subfeature is PASS. FAIL dominates;
XFAIL, BLOCKED_* and NOT_RUN never count as PASS. A subfeature with no test is NOT_RUN.
"""
import collections
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "e2e"))
from subfeatures import CATALOG, all_ids, fr_status, subfeature_status  # noqa: E402


def aggregate(results):
    per_sub = collections.defaultdict(list)
    for r in results:
        for sid in r.get("subs", []):
            per_sub[sid].append(r["status"])
    subs = {sid: subfeature_status(per_sub.get(sid, [])) for sid in all_ids()}
    frs = {fr: fr_status({sid: subs[sid] for sid in subs if sid.startswith(fr + "-")}) for fr in CATALOG}
    return per_sub, subs, frs


def main():
    src = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "e2e/results/manifest.json"
    d = json.loads(src.read_text())
    b = d["build"]
    per_sub, subs, frs = aggregate(d["results"])
    eff = b.get("effective_db") or {}
    out = ["# Test manifest", "",
           f"Generated from `{src.relative_to(ROOT)}` ({d['generated']}) by `audit/tools/make_test_manifest.py`.", "",
           f"* Build: git `{b['git_revision']}`{' + uncommitted src changes' if b['git_dirty'] else ''}, "
           f"WAR sha256 `{b['war_sha256']}`",
           f"* Selection: `-m {b.get('selection') or '(none)'}` {' '.join(b.get('args', []))}",
           f"* Deployment: {b['readonly_base_url']}; effective database reported by `/api/health/db`: "
           f"`{eff.get('catalog', 'not checked')}` as `{eff.get('user', '?')}` "
           f"(fail-closed: {eff.get('require_explicit', '?')})",
           f"* Data-changing tests ran against the owner's dev DB (opt-in, approved in chat): {b.get('dev_db_opt_in')}; "
           f"backup `{eff.get('dev_backup', '-')}` sha256 `{eff.get('dev_backup_sha256', '-')}`", "",
           "Rule: an FR is PASS only when every subfeature passed. XFAIL, BLOCKED_* and NOT_RUN never count as passes.", "",
           "## Requirements", "", "| FR | Status | Subfeatures |", "|---|---|---|"]
    for fr in CATALOG:
        cells = ", ".join(f"{sid.split('-')[1]} {subs[sid]}" for sid in subs if sid.startswith(fr + "-"))
        out.append(f"| {fr} | **{frs[fr]}** | {cells} |")
    tally = collections.Counter(frs.values())
    out += ["", "FR totals: " + ", ".join(f"{k} {v}" for k, v in sorted(tally.items())), "",
            "## Subfeatures", "", "| Subfeature | What | Status | Tests |", "|---|---|---|---|"]
    for sid in all_ids():
        fr, key = sid.split("-")
        out.append(f"| {sid} | {CATALOG[fr][key]} | {subs[sid]} | {len(per_sub.get(sid, []))} |")
    uncovered = [s for s in all_ids() if not per_sub.get(s)]
    out += ["", f"Subfeatures with no test in this run: {', '.join(uncovered) or 'none'}", ""]
    tot = collections.Counter(r["status"] for r in d["results"])
    out += [f"## Every case ({len(d['results'])}: " + ", ".join(f"{k} {v}" for k, v in sorted(tot.items())) + ")", "",
            "| Test | Subfeatures | Kind | Status | Case |", "|---|---|---|---|---|"]
    for r in d["results"]:
        out.append(f"| `{r['test']}` | {' '.join(r.get('subs', [])) or '-'} | {' '.join(r['kinds'])} | {r['status']} | {r['case']} |")
    (ROOT / "audit/TEST_MANIFEST.md").write_text("\n".join(out) + "\n")
    print("wrote audit/TEST_MANIFEST.md", dict(tally), dict(tot))


if __name__ == "__main__":
    main()
