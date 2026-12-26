import json, pathlib, sys, zipfile

spec = json.loads(pathlib.Path("web_spec.json").read_text())
src_dir = pathlib.Path("app/src/main/java/local/aideck/compose")
kt = "\n".join(f.read_text() for f in sorted(src_dir.glob("*.kt")))
errs = []

for hx in spec["root_hex"]:
  argb = "0xFF" + hx[1:].upper()
  if argb.lower() not in kt.lower():
    errs.append(f"MISSING_COLOR {hx} ({argb})")

for r in [
  "/api/status", "/api/chat", "/api/tts", "/api/llm/switch",
  "/api/sd/switch", "/api/sd/gif", "/api/sd/upload", "/api/sd/set_ref",
  "/api/sd/loras/upload", "/api/sys/dl", "/api/sys/rm",
]:
  if r not in kt:
    errs.append(f"MISSING_ROUTE {r}")

for tok in [
  'put("name", d.pvName)',
  'put("data", b64)',
  "/api/sd/loras/upload?name=",
  "/api/sys/rm?cat=ai-out&name=",
]:
  if tok not in kt:
    errs.append(f"MISSING_CONTRACT {tok}")

apk = pathlib.Path("app/build/outputs/apk/debug/app-debug.apk")
if apk.is_file():
  with zipfile.ZipFile(apk) as z:
    if "classes.dex" not in z.namelist():
      errs.append("APK_NO_DEX")
    mf = z.read("AndroidManifest.xml")
    for perm in [
      "RECORD_AUDIO", "INTERNET", "RecognitionService", "RECOGNIZE_SPEECH"
    ]:
      if perm.encode() not in mf and perm.encode("utf-16le") not in mf:
        errs.append(f"APK_MANIFEST_MISSING {perm}")

if errs:
  print("\n".join(errs))
  sys.exit(1)
print("VERIFY_OK")
