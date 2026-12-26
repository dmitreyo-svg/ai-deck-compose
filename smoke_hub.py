#!/usr/bin/env python3
import json, shutil, urllib.request
from pathlib import Path

BASE = "http://" + "127.0.0.1" + ":8090"

with urllib.request.urlopen(BASE + "/api/status", timeout=5) as r:
    st = json.loads(r.read().decode())
assert "q" in st and "bprog" in st and "job" in st, f"bad /api/status keys: {list(st)}"
print("STATUS OK:", {"job": st["job"], "q_pending": len(st["q"].get("pending", [])), "bprog": bool(st["bprog"])})

body = json.dumps({"text": "Проверка связи.", "voice": "ru_RU-irina-medium.onnx"}).encode()
req = urllib.request.Request(BASE + "/api/tts", data=body, headers={"Content-Type": "application/json"})
with urllib.request.urlopen(req, timeout=30) as r:
    tts = json.loads(r.read().decode())
assert r.status == 200 and tts.get("file"), f"bad /api/tts: {tts}"
with urllib.request.urlopen(BASE + "/files/" + tts["file"], timeout=10) as r:
    wav = r.read()
assert len(wav) > 44 and wav[:4] == b"RIFF", f"bad wav: {len(wav)}"
print("TTS OK:", tts["file"], len(wav), "bytes")

home = Path.home()
tools = {
    "bob": (home / "bin/bob").exists(),
    "sculta": (home / "bin/sculta").exists(),
    "openscad": bool((home / "bin/openscad").exists() or shutil.which("openscad")),
    "admesh": bool((home / "bin/admesh").exists() or shutil.which("admesh")),
}
print("TOOLS:", tools)
