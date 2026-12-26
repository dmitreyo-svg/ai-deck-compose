import pathlib, urllib.request

base = "http://" + "127.0.0.1:8090"
for path in ["/api/status", "/api/sys/storage", "/api/sd/loras"]:
  try:
    with urllib.request.urlopen(base + path, timeout=3) as r:
      print(path, "->", r.status, len(r.read()), "B")
  except Exception as e:
    print(path, "-> ERR:", e)

log = pathlib.Path.home() / "hub.log"
if log.is_file():
  lines = log.read_text(errors="replace").splitlines()[-40:]
  bad = [ln for ln in lines if "Traceback" in ln or "Error:" in ln]
  print("LOG_ERRORS:", len(bad))
  for ln in bad[-5:]:
    print(" ", ln)
