"""
Revisión estática ampliada ("compilador de papel"). Busca los errores de compilación más típicos que se pueden detectar sin
Kotlin: símbolos del proyecto o de Compose/corrutinas usados sin importar, delegados `by` sin getValue/setValue y `.dp`/`.sp`
sin importar. NO sustituye a compilar: no comprueba tipos ni firmas. Uso: python3 tools/deep_check.py
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
files = sorted(p for p in ROOT.glob("**/*.kt") if "/build/" not in str(p))


def strip(src):
    src = re.sub(r'"""(.*?)"""', '""', src, flags=re.S)
    src = re.sub(r'"(\\.|[^"\\\n])*"', '""', src)
    src = re.sub(r"'(\\.|[^'\\\n])'", "''", src)
    src = re.sub(r"/\*.*?\*/", "", src, flags=re.S)
    src = re.sub(r"//[^\n]*", "", src)
    return src


# ---- 1) símbolos públicos del proyecto por paquete ----
top = re.compile(
    r"^(?:@\w+(?:\([^)]*\))?\s+)*((?:(?:public|internal|expect|actual|data|sealed|enum|abstract|open|inline|suspend|const|annotation|value|fun)\s+)*)"
    r"(class|object|interface|typealias|fun|val|var)\s+(?:<[^>]+>\s*)?(?:[\w.<>?, ]+\.)?(\w+)",
    re.M,
)
declared = {}  # nombre -> {paquete}
texts = {}
for f in files:
    raw = f.read_text(encoding="utf-8")
    body = strip(raw)
    texts[f] = body
    pkg = re.search(r"^package\s+([\w.]+)", body, re.M).group(1)
    for m in top.finditer(body):
        if "private" in body[m.start():m.end()].split("(")[0].split():
            continue
        declared.setdefault(m.group(3), set()).add(pkg)

PROJECT_FUNCS = {
    "formatBytes", "formatDuration", "nowMillis", "newId", "localDayNumber", "formatDateTime", "localYearMonth",
    "filterHistory", "groupHistoryByDay", "createHttpFetcher", "buildAppDatabase", "createAppServices",
    "handleNavigationShortcut", "rememberUiState", "rememberSafeScope", "createAndroidDatabase", "createDesktopDatabase",
    "desktopDataDirectory", "describeTreeUri", "drawCat2Logo", "asUiState",
}

# ---- 2) símbolos conocidos de Compose, corrutinas y pruebas -> paquete ----
KNOWN_TYPES = {
    "Composable": "androidx.compose.runtime", "Immutable": "androidx.compose.runtime",
    "CompositionLocalProvider": "androidx.compose.runtime", "DisposableEffect": "androidx.compose.runtime",
    "LaunchedEffect": "androidx.compose.runtime",
    "Modifier": "androidx.compose.ui", "Alignment": "androidx.compose.ui",
    "Color": "androidx.compose.ui.graphics", "Brush": "androidx.compose.ui.graphics", "Path": "androidx.compose.ui.graphics",
    "Column": "androidx.compose.foundation.layout", "Row": "androidx.compose.foundation.layout",
    "Box": "androidx.compose.foundation.layout", "BoxWithConstraints": "androidx.compose.foundation.layout",
    "Arrangement": "androidx.compose.foundation.layout", "PaddingValues": "androidx.compose.foundation.layout",
    "WindowInsets": "androidx.compose.foundation.layout", "ColumnScope": "androidx.compose.foundation.layout",
    "RowScope": "androidx.compose.foundation.layout",
    "LazyColumn": "androidx.compose.foundation.lazy", "LazyListScope": "androidx.compose.foundation.lazy",
    "RoundedCornerShape": "androidx.compose.foundation.shape", "CircleShape": "androidx.compose.foundation.shape",
    "BorderStroke": "androidx.compose.foundation", "Canvas": "androidx.compose.foundation",
    "Text": "androidx.compose.material3", "Icon": "androidx.compose.material3", "Surface": "androidx.compose.material3",
    "MaterialTheme": "androidx.compose.material3", "AlertDialog": "androidx.compose.material3",
    "CircularProgressIndicator": "androidx.compose.material3",
    "ImageVector": "androidx.compose.ui.graphics.vector",
    "TextOverflow": "androidx.compose.ui.text.style", "FontWeight": "androidx.compose.ui.text.font",
    "Flow": "kotlinx.coroutines.flow", "MutableStateFlow": "kotlinx.coroutines.flow", "StateFlow": "kotlinx.coroutines.flow",
    "SharedFlow": "kotlinx.coroutines.flow", "MutableSharedFlow": "kotlinx.coroutines.flow",
    "SharingStarted": "kotlinx.coroutines.flow",
    "Dispatchers": "kotlinx.coroutines", "CoroutineScope": "kotlinx.coroutines", "SupervisorJob": "kotlinx.coroutines",
    "Job": "kotlinx.coroutines", "NonCancellable": "kotlinx.coroutines", "CancellationException": "kotlinx.coroutines",
    "CoroutineStart": "kotlinx.coroutines", "CompletableDeferred": "kotlinx.coroutines",
    "CoroutineExceptionHandler": "kotlinx.coroutines", "Mutex": "kotlinx.coroutines.sync",
    "Test": "kotlin.test", "AfterTest": "kotlin.test",
}
KNOWN_CALLS = {  # nombre usado como llamada o extensión -> paquete
    "remember": "androidx.compose.runtime", "mutableStateOf": "androidx.compose.runtime",
    "mutableStateListOf": "androidx.compose.runtime", "mutableIntStateOf": "androidx.compose.runtime",
    "collectAsState": "androidx.compose.runtime", "rememberCoroutineScope": "androidx.compose.runtime",
    "compositionLocalOf": "androidx.compose.runtime", "staticCompositionLocalOf": "androidx.compose.runtime",
    "derivedStateOf": "androidx.compose.runtime",
    "fillMaxSize": "androidx.compose.foundation.layout", "fillMaxWidth": "androidx.compose.foundation.layout",
    "fillMaxHeight": "androidx.compose.foundation.layout", "padding": "androidx.compose.foundation.layout",
    "size": "androidx.compose.foundation.layout", "width": "androidx.compose.foundation.layout",
    "height": "androidx.compose.foundation.layout", "heightIn": "androidx.compose.foundation.layout",
    "widthIn": "androidx.compose.foundation.layout", "windowInsetsPadding": "androidx.compose.foundation.layout",
    "clip": "androidx.compose.ui.draw", "alpha": "androidx.compose.ui.draw",
    "background": "androidx.compose.foundation", "verticalScroll": "androidx.compose.foundation",
    "rememberScrollState": "androidx.compose.foundation",
    "items": "androidx.compose.foundation.lazy",
    "launch": "kotlinx.coroutines", "withContext": "kotlinx.coroutines", "delay": "kotlinx.coroutines",
    "coroutineScope": "kotlinx.coroutines", "awaitCancellation": "kotlinx.coroutines", "ensureActive": "kotlinx.coroutines",
    "runBlocking": "kotlinx.coroutines", "withLock": "kotlinx.coroutines.sync", "withTimeout": "kotlinx.coroutines",
    "distinctUntilChanged": "kotlinx.coroutines.flow", "stateIn": "kotlinx.coroutines.flow",
    "asStateFlow": "kotlinx.coroutines.flow", "asSharedFlow": "kotlinx.coroutines.flow", "flowOn": "kotlinx.coroutines.flow",
    "combine": "kotlinx.coroutines.flow", "flow": "kotlinx.coroutines.flow",
    "assertEquals": "kotlin.test", "assertTrue": "kotlin.test", "assertFalse": "kotlin.test", "assertNull": "kotlin.test",
    "assertFailsWith": "kotlin.test", "assertContentEquals": "kotlin.test", "assertNotNull": "kotlin.test",
    "assertIs": "kotlin.test",
}
CALL_ONLY = {  # ambiguos por nombre: solo se comprueban en forma de llamada
    "size", "width", "height", "padding", "delay", "flow", "combine", "items", "launch", "background", "remember",
}
COMPOSE_ONLY = {  # modificadores de Compose: solo se comprueban en archivos que usan Compose
    "size", "width", "height", "padding", "background", "clip", "alpha", "fillMaxSize", "fillMaxWidth", "fillMaxHeight",
    "heightIn", "widthIn", "windowInsetsPadding", "verticalScroll", "items",
}

errors = []
for f in files:
    body = texts[f]
    rel = str(f.relative_to(ROOT))
    pkg = re.search(r"^package\s+([\w.]+)", body, re.M).group(1)
    imports = re.findall(r"^import\s+([\w.*]+)(?:\s+as\s+\w+)?", body, re.M)
    explicit = {i.rsplit(".", 1)[1] for i in imports if not i.endswith("*")}
    wildcard = {i[:-2] for i in imports if i.endswith(".*")}
    code = re.sub(r"^(import|package)\s.*$", "", body, flags=re.M)
    local = {m.group(3) for m in top.finditer(code)} | set(re.findall(r"\b(?:class|object|interface)\s+(\w+)", code))

    def imported(name, package):
        return name in explicit or package in wildcard

    # símbolos del proyecto (clases y objetos)
    for name, pkgs in declared.items():
        if pkg in pkgs or name in local or not name[0].isupper():
            continue
        if re.search(r"(?<![\w.])" + re.escape(name) + r"\b", code) and not re.search(r"\b(val|var|fun)\s+" + re.escape(name) + r"\b", code) \
                and not any(imported(name, q) for q in pkgs):
            errors.append(f"{rel}: usa {name} (de {sorted(pkgs)[0]}) sin importarlo")
    for name in PROJECT_FUNCS:
        pk = declared.get(name, set())
        if pkg in pk or name in local or not pk:
            continue
        if re.search(r"(?<![\w.])" + name + r"\s*[({]", code) and not any(imported(name, q) for q in pk):
            errors.append(f"{rel}: usa {name}() (de {sorted(pk)[0]}) sin importarla")

    # Compose, corrutinas y pruebas
    for name, package in KNOWN_TYPES.items():
        if name in local:
            continue
        pattern = (r"@" if name in ("Composable", "Immutable", "Test", "AfterTest") else r"(?<![\w.])") + re.escape(name) + r"\b"
        if re.search(pattern, code) and not imported(name, package):
            errors.append(f"{rel}: usa {name} sin importar {package}.{name}")
    uses_compose = any(i.startswith("androidx.compose") for i in imports)
    for name, package in KNOWN_CALLS.items():
        if name in local or (name in COMPOSE_ONLY and not uses_compose):
            continue
        if name == "launch":
            pattern = r"(?<![\w.])launch\s*[({]|(?i:scope)\w*\??\.launch\b|\bappScope\.launch\b"
        elif name in CALL_ONLY:
            pattern = r"(?<![\w])\.?" + re.escape(name) + r"\s*(\(|\{)" if name not in ("size", "width", "height", "padding", "background") else r"\.\s*" + re.escape(name) + r"\s*\("
        else:
            pattern = r"(?<![\w])" + re.escape(name) + r"\b\s*[\({]|\." + re.escape(name) + r"\b"
        if re.search(pattern, code) and not imported(name, package):
            # miembros del propio tipo con el mismo nombre (p. ej. Modifier.weight) no se listan; aquí solo importables
            errors.append(f"{rel}: usa {name}() sin importar {package}.{name}")

    # delegados y unidades
    for m in re.finditer(r"\b(val|var)\s+\w+(?:\s*:\s*[^=\n]+?)?\s+by\s+(remember|collectAsState|mutableStateOf|mutableIntStateOf|derivedStateOf|animate\w+AsState|\w+\.collectAsState)\b", code):
        if "getValue" not in explicit and "androidx.compose.runtime" not in wildcard:
            errors.append(f"{rel}: delegado `by {m.group(2)}` sin importar androidx.compose.runtime.getValue")
        if m.group(1) == "var" and "setValue" not in explicit and "androidx.compose.runtime" not in wildcard:
            errors.append(f"{rel}: `var ... by` sin importar androidx.compose.runtime.setValue")
    if re.search(r"[\w)\]]\.dp\b", code) and "dp" not in explicit and "androidx.compose.ui.unit" not in wildcard:
        errors.append(f"{rel}: usa .dp sin importar androidx.compose.ui.unit.dp")
    if re.search(r"[\w)\]]\.sp\b", code) and "sp" not in explicit and "androidx.compose.ui.unit" not in wildcard:
        errors.append(f"{rel}: usa .sp sin importar androidx.compose.ui.unit.sp")


# ---- 3) firmas: constructores y funciones de nivel superior del proyecto ----
def balanced(text, start, open_ch="(", close_ch=")"):
    depth = 0
    for i in range(start, len(text)):
        c = text[i]
        if c in "([{":
            depth += 1
        elif c in ")]}":
            depth -= 1
            if depth == 0:
                return i
    return -1


def split_args(text, generics=False):
    parts, depth, cur = [], 0, []
    prev = ""
    for c in text:
        if c in "([{" or (generics and c == "<" and (prev.isalnum() or prev == "?")):
            depth += 1
        elif c in ")]}" or (generics and c == ">" and prev != "-" and depth > 0):
            depth -= 1
        prev = c
        if c == "," and depth == 0:
            parts.append("".join(cur))
            cur = []
        else:
            cur.append(c)
    last = "".join(cur)
    if last.strip():
        parts.append(last)
    return parts


def parse_params(text):
    params = []
    for raw in split_args(text, generics=True):
        seg = re.sub(r"@\w+(\([^)]*\))?", "", raw).strip()
        depth = 0
        colon = -1
        eq = -1
        for i, c in enumerate(seg):
            if c in "([{<" and not (c == "<" and not (i and (seg[i - 1].isalnum() or seg[i - 1] == "?"))):
                depth += 1
            elif c in ")]}" or (c == ">" and (i == 0 or seg[i - 1] != "-") and depth > 0):
                depth -= 1
            elif c == ":" and depth == 0 and colon < 0:
                colon = i
            elif c == "=" and depth == 0 and colon >= 0 and eq < 0:
                prev = seg[i - 1] if i else ""
                if prev not in "<>!=" and seg[i + 1:i + 2] != "=":
                    eq = i
        head = seg[:colon] if colon >= 0 else seg
        words = head.replace("vararg", " ").split()
        if not words:
            continue
        params.append((words[-1], eq >= 0, "vararg" in head))
    return params


sig_re = re.compile(
    r"^(?:@\w+(?:\([^)]*\))?\s+)*(?:(?:public|internal|private|expect|actual|data|sealed|abstract|open|inline|suspend|annotation|value)\s+)*"
    r"(class|fun)\s+(?:<[^>]+>\s*)?(\w+)\s*\(",
    re.M,
)
signatures = {}
for f in files:
    code = texts[f]
    for m in sig_re.finditer(code):
        open_idx = m.end() - 1
        close = balanced(code, open_idx)
        if close < 0:
            continue
        signatures.setdefault(m.group(2), []).append(parse_params(code[open_idx + 1:close]))
# funciones con receptor (extensiones) o miembros se ignoran: sig_re solo captura nombres sin receptor

for f in files:
    code = re.sub(r"^(import|package)\s.*$", "", texts[f], flags=re.M)
    rel = str(f.relative_to(ROOT))
    for name, variants in signatures.items():
        for m in re.finditer(r"(?<![\w.])" + re.escape(name) + r"\s*\(", code):
            line_start = code.rfind("\n", 0, m.start()) + 1
            before = code[line_start:m.start()]
            if re.search(r"\b(class|fun|object|interface|val|var|constructor)\s*(<[^>]*>\s*)?$", before):
                continue
            if re.search(r"\b(fun)\s+<[^>]*>\s*$", before):
                continue
            open_idx = m.end() - 1
            close = balanced(code, open_idx)
            if close < 0:
                continue
            args = split_args(code[open_idx + 1:close])
            trailing_lambda = bool(re.match(r"\s*\{", code[close + 1:close + 40])) and not re.search(r"\)\s*:\s*$", before)
            positional = 0
            named = []
            for a in args:
                nm = re.match(r"\s*(\w+)\s*=(?!=)", a)
                if nm:
                    named.append(nm.group(1))
                else:
                    positional += 1
            ok = False
            reasons = []
            for params in variants:
                names = [p[0] for p in params]
                has_vararg = any(p[2] for p in params)
                if positional + (1 if trailing_lambda else 0) > len(params) and not has_vararg:
                    reasons.append(f"{positional} posicionales para {len(params)} parámetros")
                    continue
                if any(n not in names for n in named):
                    reasons.append("parámetro con nombre inexistente: " + ", ".join(n for n in named if n not in names))
                    continue
                filled = set(names[:positional]) | set(named) | ({names[-1]} if trailing_lambda and names else set())
                if len(set(names[:positional]) & set(named)) and not has_vararg:
                    reasons.append("argumento repetido (posicional y con nombre)")
                    continue
                missing = [p[0] for p in params if not p[1] and not p[2] and p[0] not in filled]
                if missing:
                    reasons.append("faltan argumentos: " + ", ".join(missing))
                    continue
                ok = True
                break
            if not ok:
                line_no = code.count("\n", 0, m.start()) + 1
                errors.append(f"{rel}:{line_no}: llamada a {name}(...) no encaja con ninguna firma: {'; '.join(reasons[:2])}")

errors = sorted(set(errors))
print(f"Archivos revisados: {len(files)}")
if errors:
    print(f"POSIBLES ERRORES DE COMPILACIÓN ({len(errors)}):")
    for e in errors:
        print(" -", e)
    sys.exit(1)
print("Revisión ampliada: sin hallazgos (importaciones, delegados y unidades)")
