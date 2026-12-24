#!/usr/bin/env python3
"""
Comprobación previa a compilar Cat2. Muestra qué falta y cómo solucionarlo.
Uso: python3 scripts/preflight.py [android|windows|all]   (por defecto: all)
Código de salida: 0 = sin bloqueos, 1 = hay requisitos que faltan.
"""
import os
import platform
import re
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
target = sys.argv[1] if len(sys.argv) > 1 else "all"
blockers, warnings, ok = [], [], []


def run(cmd):
    try:
        return subprocess.run(cmd, capture_output=True, text=True, timeout=60)
    except Exception:
        return None


# ---- JDK ----
java = shutil.which("java")
if not java:
    blockers.append("No hay Java. Instala JDK 21 (Temurin) y define JAVA_HOME.")
else:
    out = run([java, "-version"])
    text = (out.stderr + out.stdout) if out else ""
    m = re.search(r'version "(\d+)', text)
    major = int(m.group(1)) if m else 0
    (ok if major >= 21 else blockers).append(
        f"Java {major}" if major >= 21 else f"Java {major} es demasiado antiguo: se necesita JDK 21 o superior."
    )
if target in ("windows", "all"):
    (ok if shutil.which("jpackage") else blockers).append(
        "jpackage disponible" if shutil.which("jpackage") else "Falta jpackage: usa un JDK completo (no un JRE) de la versión 21 o superior."
    )

# ---- Gradle ----
wrapper_jar = ROOT / "gradle/wrapper/gradle-wrapper.jar"
if wrapper_jar.exists():
    ok.append("Gradle wrapper presente")
elif shutil.which("gradle"):
    ok.append("Gradle instalado (sin wrapper: ejecuta `gradle wrapper --gradle-version 9.6.0` una vez)")
else:
    blockers.append("No hay Gradle ni wrapper. Instala Gradle 9.6.0 y ejecuta `gradle wrapper --gradle-version 9.6.0`, o abre el proyecto en Android Studio.")

# ---- Android SDK ----
if target in ("android", "all"):
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    props = ROOT / "local.properties"
    if not sdk and props.exists():
        m = re.search(r"^sdk\.dir=(.+)$", props.read_text(), re.M)
        sdk = m.group(1).replace("\\:", ":").replace("\\\\", "\\") if m else None
    if not sdk or not Path(sdk).exists():
        blockers.append("No se encuentra el SDK de Android. Define ANDROID_HOME o crea local.properties con `sdk.dir=/ruta/al/Sdk`.")
    else:
        platform36 = Path(sdk) / "platforms/android-36"
        (ok if platform36.exists() else blockers).append(
            "SDK de Android con plataforma 36" if platform36.exists()
            else f"Falta la plataforma android-36 en {sdk}. Instálala con sdkmanager \"platforms;android-36\" \"build-tools;36.0.0\"."
        )
    if os.environ.get("CAT2_KEYSTORE"):
        ok.append("Firma de release configurada (CAT2_KEYSTORE)")
    else:
        warnings.append("Sin CAT2_KEYSTORE: se generará el APK de depuración (instalable). El de release saldría sin firmar y no se puede instalar.")

# ---- WiX (instalador de Windows) ----
if target in ("windows", "all"):
    if platform.system() != "Windows":
        warnings.append("El instalador EXE/MSI solo se genera en Windows (esta máquina no lo es).")
    else:
        wix = shutil.which("candle.exe") and shutil.which("light.exe")
        (ok if wix else blockers).append(
            "WiX Toolset 3.x en el PATH" if wix
            else "Falta WiX Toolset 3.x (candle.exe y light.exe en el PATH). Instálalo desde wixtoolset.org y reinicia la terminal."
        )

# ---- coherencia del proyecto ----
for script in ("tools/static_check.py", "tools/deep_check.py"):
    result = run([sys.executable, str(ROOT / script)])
    if result is None or result.returncode != 0:
        blockers.append(f"{script} detectó problemas:\n    " + (result.stdout.strip().replace("\n", "\n    ") if result else "no se pudo ejecutar"))
    else:
        ok.append(f"{script} sin hallazgos")

print("== Requisitos cumplidos")
for item in ok:
    print("  [OK]  ", item)
if warnings:
    print("== Avisos")
    for item in warnings:
        print("  [AVISO]", item)
if blockers:
    print("== BLOQUEANTES (hay que resolverlos antes de compilar)")
    for item in blockers:
        print("  [FALTA]", item)
    sys.exit(1)
print("== Todo listo para compilar")
