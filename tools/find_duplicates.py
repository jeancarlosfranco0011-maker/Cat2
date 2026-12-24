"""Busca bloques de código repetidos (ventanas de N líneas significativas) entre archivos Kotlin."""
import sys, re
from pathlib import Path
from collections import defaultdict

N = int(sys.argv[1]) if len(sys.argv) > 1 else 8
root = Path(__file__).resolve().parent.parent
windows = defaultdict(set)
for f in root.glob("**/*.kt"):
    lines = [l.strip() for l in f.read_text(encoding="utf-8").splitlines()]
    lines = [l for l in lines if l and not l.startswith(("import ", "package ", "//", "/*", "*", "}", ")"))]
    for i in range(len(lines) - N + 1):
        windows["\n".join(lines[i:i + N])].add(str(f.relative_to(root)))
groups = {tuple(sorted(v)) for v in windows.values() if len(v) > 1}
if not groups:
    print(f"Sin bloques duplicados de {N} líneas entre archivos distintos.")
else:
    for g in sorted(groups):
        print("Duplicado entre:", ", ".join(g))
