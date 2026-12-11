"""Statement-level SQL change control for this repository.

This is change-control evidence, NOT proof of human authorship. It answers: which SQL
statements in the working tree are (a) known AI-generated, (b) older with unestablished
authorship, (c) new since the baseline, or (d) recorded in the human authorship ledger.

A statement is a run of Java string literals joined with `+` (whitespace-normalized), or one
`;`-terminated statement in a .sql file. Statements are identified by the SHA-256 of their
normalized text; this tool never writes SQL text to its outputs, only hashes and locations.

Classes (worst first):
  GENERATED            introduced by a commit listed in GENERATED_COMMITS (AI agent sessions,
                       per local transcripts). Not approved, even if it existed at da2644f.
  GENERATED_REVIEWED   a GENERATED statement a person reviewed but did not rewrite (ledger kind
                       "reviewed_unchanged"). Recorded, still NOT human-authored.
  NEW_UNRECORDED       not present at the baseline and not in the ledger.
  UNESTABLISHED        present before the agent sessions; authorship not established.
  HUMAN_REPLACEMENT    in the ledger as an independent human rewrite, with author and commit.

Usage:
  python3 audit/tools/sql_provenance.py            # table to stdout, JSON to audit/sql_provenance.json
  python3 audit/tools/sql_provenance.py --strict   # exit 1 if any GENERATED/GENERATED_REVIEWED/NEW_UNRECORDED remain
"""
import hashlib
import json
import pathlib
import re
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
LEDGER = ROOT / "audit" / "sql_authorship.json"
OUT = ROOT / "audit" / "sql_provenance.json"

# commit -> parents it is compared against. Evidence: local Claude Code transcripts of Dec 2 sessions
# 3026521d (2edff67), 4fefef81 (a9c5cdc), 947a595b (b9a5ae1, d87a824).
GENERATED_COMMITS = {
    "a9c5cdc": ["2392e99"],
    "b9a5ae1": ["a9c5cdc", "000e250"],
    "2edff67": ["b9a5ae1"],
    "d87a824": ["b9a5ae1"],
}
PRE_AGENT = "2392e99"   # last Bradley commit before the agent sessions
MAIN_BASE = "000e250"   # origin/main merged by b9a5ae1 (teammates' work)
KW = re.compile(r"\b(SELECT|INSERT|UPDATE|DELETE|REPLACE|CREATE|ALTER|DROP|GRANT|USE)\b")
JAVA_STMT = re.compile(r'"(?:[^"\\]|\\.)*"(?:\s*\+\s*"(?:[^"\\]|\\.)*")*')
LIT = re.compile(r'"((?:[^"\\]|\\.)*)"')


def norm(s):
    return re.sub(r"\s+", " ", s).strip().rstrip(";").strip()


def h(s):
    return hashlib.sha256(norm(s).encode()).hexdigest()[:16]


def java_statements(text):
    for m in JAVA_STMT.finditer(text):
        # Decode Java escapes (\n, \t, \", \\) so a statement kept with its line breaks hashes the same as
        # its one-line form. No baseline or generated revision has an escaped SQL literal (checked 2026-12-03),
        # so this changes no historical classification.
        joined = re.sub(r"\\(.)", lambda e: {"n": "\n", "t": "\t", "r": "\r"}.get(e.group(1), e.group(1)),
                        "".join(LIT.findall(m.group(0))))
        if KW.match(norm(joined)) or KW.search(norm(joined)[:12]):
            yield norm(joined), text.count("\n", 0, m.start()) + 1


def sql_statements(text):
    line = 1
    for part in text.split(";"):
        kept, first = [], None
        for i, l in enumerate(part.split("\n")):
            if l.strip() and not l.strip().startswith("--"):
                kept.append(l)
                if first is None:
                    first = line + i
        stmt = norm("\n".join(kept))
        if stmt and KW.match(stmt):
            yield stmt, first
        line += part.count("\n")


def statements_at(rev):
    """{hash: [(path, line)]} for a git revision, or the working tree when rev is None."""
    out = {}
    if rev is None:
        files = [str(p.relative_to(ROOT)) for p in list(ROOT.joinpath("src/main/java").rglob("*.java"))
                 + list(ROOT.glob("*.sql"))]
        read = lambda f: (ROOT / f).read_text()
    else:
        ls = subprocess.run(["git", "ls-tree", "-r", "--name-only", rev], cwd=ROOT, capture_output=True, text=True).stdout.split()
        files = [f for f in ls if (f.startswith("src/main/java") and f.endswith(".java")) or (f.endswith(".sql") and "/" not in f)]
        read = lambda f: subprocess.run(["git", "show", f"{rev}:{f}"], cwd=ROOT, capture_output=True, text=True).stdout
    for f in files:
        text = read(f)
        gen = java_statements(text) if f.endswith(".java") else sql_statements(text)
        for s, line in gen:
            out.setdefault(h(s), []).append((f, line))
    return out


def main():
    generated = {}
    for commit, parents in GENERATED_COMMITS.items():
        at = statements_at(commit)
        before = set().union(*(statements_at(p).keys() for p in parents))
        for k in at:
            if k not in before:
                generated.setdefault(k, commit)
    pre_agent = set(statements_at(PRE_AGENT))
    from_main = set(statements_at(MAIN_BASE)) - pre_agent
    ledger = json.loads(LEDGER.read_text()) if LEDGER.exists() else {"entries": []}
    by_hash = {e["statement_sha256"]: e for e in ledger["entries"]}
    rows = []
    for k, locs in sorted(statements_at(None).items(), key=lambda kv: kv[1][0]):
        entry = by_hash.get(k)
        if entry and entry.get("kind") == "independent_rewrite":
            cls = "HUMAN_REPLACEMENT"
        elif k in generated:
            cls = "GENERATED_REVIEWED" if entry and entry.get("kind") == "reviewed_unchanged" else "GENERATED"
        elif k in pre_agent or k in from_main:
            cls = "UNESTABLISHED"
        else:
            cls = "NEW_UNRECORDED"
        for path, line in locs:
            rows.append({"hash": k, "path": path, "line": line, "class": cls,
                         "origin_commit": generated.get(k) or ("pre-" + PRE_AGENT if k in pre_agent else "main@" + MAIN_BASE if k in from_main else "after-baseline"),
                         "author": entry.get("author") if entry else None,
                         "replacement_commit": entry.get("replacement_commit") if entry else None,
                         "checklist_id": entry.get("checklist_id") if entry else None})
    OUT.write_text(json.dumps({"generated_commits": GENERATED_COMMITS, "rows": rows}, indent=1))
    counts = {}
    for r in rows:
        counts[r["class"]] = counts.get(r["class"], 0) + 1
    for r in rows:
        print(f"{r['class']:<19} {r['origin_commit']:<15} {r['path']}:{r['line']}  #{r['hash']}")
    print("\nTotals:", counts)
    print("This is change-control evidence only; it does not prove who wrote any statement.")
    if "--strict" in sys.argv and any(c in counts for c in ("GENERATED", "GENERATED_REVIEWED", "NEW_UNRECORDED")):
        sys.exit(1)


if __name__ == "__main__":
    main()
