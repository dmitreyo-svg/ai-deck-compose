#!/usr/bin/env bash
set -euo pipefail
cd ~/ai-deck-compose

python3 - <<'PY'
import pathlib, re, sys

d = pathlib.Path("app/src/main/java/local/aideck/compose")
need = {
  "FontWeight": "androidx.compose.ui.text.font.",
  "CubicBezierEasing": "androidx.compose.animation.core.",
  "URLEncoder": "java.net.",
  "Offset(": "androidx.compose.ui.geometry.",
  "Size(": "androidx.compose.ui.geometry.",
  "Stroke(": "androidx.compose.ui.graphics.drawscope.",
  "Color(": "androidx.compose.ui.graphics.",
  "SpanStyle(": "androidx.compose.ui.text.",
  "drawWithContent": "androidx.compose.ui.draw.",
  "RecognitionService": "android.speech.",
}
errs = []

for f in sorted(d.glob("*.kt")):
  t = f.read_text()
  head = t.split("@Composable")[0].split("class ")[0].split("object ")[0]
  b = t.count("{") - t.count("}")
  p = t.count("(") - t.count(")")
  if b or p:
    errs.append(f"BRACE: {f.name} {{}}={b} ()={p}")
  if "value = value =" in t:
    errs.append(f"DUP_VALUE: {f.name}")
  if "ifEmpty { androidx" in t:
    errs.append(f"MIXED_TEXT: {f.name}")
  if "klose()" in t:
    errs.append(f"TYPO_KLOSE: {f.name}")
  for sym, pkg in need.items():
    for m in re.finditer(r"(?<![.\w])" + re.escape(sym), t):
      if m.start() < len(head):
        continue
      ok = (pkg + "*") in head or (pkg + sym.rstrip("(")) in head
      if not ok:
        ln = t.count("\n", 0, m.start()) + 1
        errs.append(f"IMPORT: {f.name}:{ln} -> {sym}")

if errs:
  print("\n".join(errs))
  sys.exit(1)
print("KT_OK")
PY

python3 verify_apk.py
git status -s

if [ "${1:-}" != "" ]; then
  TAG="$1"
  git tag "$TAG"
  git push origin "$TAG"
  echo "PUSHED: $TAG"
fi
