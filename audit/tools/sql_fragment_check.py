"""Lists SQL-looking Java string literals present in the working tree but absent at a base revision.
Used to show that application changes added no new SQL text. Usage: python3 sql_fragment_check.py [base]"""
import re, subprocess, sys, pathlib
base = sys.argv[1] if len(sys.argv) > 1 else "HEAD"
KW = re.compile(r"\b(SELECT|INSERT|UPDATE|DELETE|FROM|WHERE|JOIN|SET|VALUES|ORDER BY|GROUP BY|ON DUPLICATE|LIMIT|INTERVAL|NOW\(\))\b")
LIT = re.compile(r'"((?:[^"\\]|\\.)*)"')
def frags(text):
    return {m.group(1) for m in LIT.finditer(text) if KW.search(m.group(1))}
old = set()
files = subprocess.run(["git","ls-tree","-r","--name-only",base,"src/main/java"],capture_output=True,text=True).stdout.split()
for f in files:
    old |= frags(subprocess.run(["git","show",f"{base}:{f}"],capture_output=True,text=True).stdout)
new = {}
for p in pathlib.Path("src/main/java").rglob("*.java"):
    for fr in frags(p.read_text()):
        if fr not in old: new.setdefault(fr, []).append(str(p))
for fr, ps in sorted(new.items()):
    print(f"NEW  {fr!r}  in {ps}")
print(f"{len(new)} SQL-looking literal(s) not present at {base}")
