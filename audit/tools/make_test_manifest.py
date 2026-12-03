"""Writes audit/TEST_MANIFEST.md from e2e/results/manifest.json. Usage: python3 audit/tools/make_test_manifest.py"""
import collections
import json

d = json.load(open("e2e/results/manifest.json"))
b = d["build"]
per = collections.defaultdict(list)
for r in d["results"]:
    for f in r["frs"] or ["(no FR: page smoke)"]:
        per[f].append(r)
out = ["# Test manifest", "",
       f"Generated from `e2e/results/manifest.json` ({d['generated']}) by `audit/tools/make_test_manifest.py`.", "",
       f"Build under test: git `{b['git_revision']}`{' (working tree had uncommitted src changes)' if b['git_dirty'] else ''}, "
       f"WAR sha256 `{b['war_sha256']}`, read-only target {b['readonly_base_url']}. "
       f"Isolated DB: {b['isolated_db'] or 'none (handoff H-13)'}.", "",
       "PASS means the test ran and passed. A BLOCKED_* status means it did not run; skips are never counted as passes. No test is xfail or mocked.", "",
       "## Per requirement", "", "| FR | PASS | BLOCKED_ENVIRONMENT | BLOCKED_SQL | BLOCKED_DECISION | FAIL |", "|---|---|---|---|---|---|"]
for f in sorted(per):
    c = collections.Counter(r["status"] for r in per[f])
    out.append(f"| {f} | {c['PASS']} | {c['BLOCKED_ENVIRONMENT']} | {c['BLOCKED_SQL']} | {c['BLOCKED_DECISION']} | {c['FAIL']} |")
tot = collections.Counter(r["status"] for r in d["results"])
out += ["", f"Totals over {len(d['results'])} cases: " + ", ".join(f"{k} {v}" for k, v in sorted(tot.items())), "",
        "## Every case", "", "| Test | FRs | Kind | Status | Case |", "|---|---|---|---|---|"]
for r in d["results"]:
    out.append(f"| `{r['test'].split('::', 1)[1]}` | {' '.join(r['frs'])} | {' '.join(r['kinds'])} | {r['status']} | {r['case']} |")
out += ["", "The actor and browser actions are in each test's code. The negative cases are the refusals each test asserts. Persistence is checked by reloading the page or reading the data back through the app."]
open("audit/TEST_MANIFEST.md", "w").write("\n".join(out) + "\n")
print("wrote audit/TEST_MANIFEST.md", dict(tot))
