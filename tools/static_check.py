"""Comprobaciones estáticas (no sustituyen a compilar). Uso: python3 tools/static_check.py"""
import re, sys, glob, os
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
errors, notes = [], []
kt_files = sorted(ROOT.glob("**/*.kt"))

def strip(src):
    src = re.sub(r'"""(.*?)"""', '""', src, flags=re.S)
    src = re.sub(r'"(\\.|[^"\\\n])*"', '""', src)
    src = re.sub(r"'(\\.|[^'\\\n])'", "''", src)
    src = re.sub(r"/\*.*?\*/", "", src, flags=re.S)
    src = re.sub(r"//[^\n]*", "", src)
    return src

# 1) equilibrio de llaves
for f in kt_files:
    s = strip(f.read_text(encoding="utf-8"))
    for o, c in ("{}", "()", "[]"):
        if s.count(o) != s.count(c):
            errors.append(f"{f.relative_to(ROOT)}: desbalance {o}{c} ({s.count(o)} vs {s.count(c)})")

# 2) símbolos declarados por paquete
decl = {}
pat = re.compile(r"^\s*(?:@\w+(?:\([^)]*\))?\s*)*(?:(?:public|internal|private|expect|actual|data|sealed|enum|abstract|open|inline|suspend|const|annotation|value)\s+)*(?:class|object|interface|fun|val|var|typealias)\s+(?:<[^>]+>\s*)?(?:[\w.<>?, ]+\.)?(\w+)", re.M)
for f in kt_files:
    t = f.read_text(encoding="utf-8")
    m = re.search(r"^package\s+([\w.]+)", t, re.M)
    if not m:
        errors.append(f"{f.relative_to(ROOT)}: sin package"); continue
    pkg = m.group(1)
    for n in pat.findall(strip(t)):
        decl.setdefault(pkg, set()).add(n)
    # miembros de enums y objetos usados como import (p. ej. Destination.HOME) no se importan
unresolved = 0
for f in kt_files:
    for imp in re.findall(r"^import\s+(com\.cat2\.[\w.]+)", f.read_text(encoding="utf-8"), re.M):
        pkg, name = imp.rsplit(".", 1)
        if name not in decl.get(pkg, set()):
            errors.append(f"{f.relative_to(ROOT)}: import sin resolver {imp}"); unresolved += 1

# 3) expect/actual
for f in kt_files:
    t = strip(f.read_text(encoding="utf-8"))
    for m in re.finditer(r"expect\s+(?:fun|val|object|class)\s+(?:<[^>]+>\s*)?(\w+)", t):
        name = m.group(1)
        mod = f.relative_to(ROOT).parts[0]
        for tgt in ("androidMain", "desktopMain"):
            found = any(re.search(r"actual\s+(?:fun|val|object|class)\s+" + name + r"\b", strip(g.read_text(encoding="utf-8")))
                        for g in list(ROOT.glob(f"{mod}/src/{tgt}/**/*.kt")) + list(ROOT.glob(f"{mod}/src/jvmShared/**/*.kt")))
            if name == "AppDatabaseConstructor":
                found = True  # lo genera Room (KSP)
            if not found:
                errors.append(f"{f.relative_to(ROOT)}: expect {name} sin actual en {tgt}")

# 4) XML bien formado
xml_files = list(ROOT.glob("androidApp/src/**/*.xml")) + list(ROOT.glob("branding/*.svg"))
for f in xml_files:
    try:
        ET.parse(f)
    except ET.ParseError as e:
        errors.append(f"{f.relative_to(ROOT)}: XML inválido: {e}")

# 5) módulos incluidos vs carpetas y dependencias entre proyectos
settings = (ROOT / "settings.gradle.kts").read_text()
mods = re.findall(r'include\("(:[\w-]+)"\)', settings)
for m in mods:
    if not (ROOT / m[1:] / "build.gradle.kts").exists():
        errors.append(f"módulo {m} sin build.gradle.kts")
for b in ROOT.glob("*/build.gradle.kts"):
    for dep in re.findall(r'project\("(:[\w-]+)"\)', b.read_text()):
        if dep not in mods:
            errors.append(f"{b.relative_to(ROOT)}: depende de {dep}, no incluido")

# 6) alias del catálogo usados en los build.gradle existen
cat = (ROOT / "gradle/libs.versions.toml").read_text()
plugins = set(re.findall(r"^(\w+)\s*=\s*\{ id", cat.split("[plugins]")[1], re.M))
libs = {n.replace("-", ".") for n in re.findall(r"^([\w-]+)\s*=\s*\{ module", cat.split("[libraries]")[1].split("[plugins]")[0], re.M)}
for b in list(ROOT.glob("*/build.gradle.kts")) + [ROOT / "build.gradle.kts"]:
    t = b.read_text()
    for p in re.findall(r"libs\.plugins\.(\w+)", t):
        if p not in plugins: errors.append(f"{b.relative_to(ROOT)}: plugin libs.plugins.{p} no existe")
    for l in re.findall(r"libs\.((?!plugins)[\w.]+)\)", t):
        if l not in libs: errors.append(f"{b.relative_to(ROOT)}: libs.{l} no existe")

# 7) no debe haber código JVM duplicado entre androidMain y desktopMain de un mismo módulo
for mod in ("shared", "media-engine"):
    a = {p.name: p.read_text() for p in (ROOT / mod / "src/androidMain").glob("**/*.kt")}
    d = {p.name: p.read_text() for p in (ROOT / mod / "src/desktopMain").glob("**/*.kt")}
    for name, text in a.items():
        if name in d and d[name] == text:
            errors.append(f"{mod}: {name} duplicado en androidMain y desktopMain (muévelo a src/jvmShared)")

# 8) la versión es la misma en todas partes
props = (ROOT / "gradle.properties").read_text()
vn = re.search(r"^cat2\.versionName=(\S+)", props, re.M)
vc = re.search(r"^cat2\.versionCode=(\d+)", props, re.M)
info = (ROOT / "shared/src/commonMain/kotlin/com/cat2/shared/AppInfo.kt").read_text()
iv = re.search(r'VERSION = "([^"]+)"', info)
if not vn or not vc or not iv:
    errors.append("falta cat2.versionName/cat2.versionCode en gradle.properties o AppInfo.VERSION")
else:
    if vn.group(1) != iv.group(1):
        errors.append(f"versión distinta: gradle.properties={vn.group(1)} AppInfo.VERSION={iv.group(1)}")
    if not re.fullmatch(r"[1-9]\d*\.\d+\.\d+", vn.group(1)):
        errors.append("cat2.versionName debe tener formato X.Y.Z con X >= 1 (requisito del instalador de Windows)")
for needle, path in (("cat2.versionCode", "androidApp/build.gradle.kts"), ("cat2.versionName", "composeApp/build.gradle.kts")):
    if needle not in (ROOT / path).read_text():
        errors.append(f"{path} no lee {needle} de gradle.properties")

print(f"Archivos Kotlin: {len(kt_files)} · XML/SVG: {len(xml_files)} · módulos: {len(mods)}")
if errors:
    print("PROBLEMAS:"); [print(" -", e) for e in errors]; sys.exit(1)
print("Comprobaciones estáticas: OK (llaves, imports del proyecto, expect/actual, XML, módulos, alias de Gradle)")
