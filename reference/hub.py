import base64
#!/usr/bin/env python3
import json, mimetypes, os, re, shutil, signal, subprocess, threading, time
import urllib.error, urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import quote, unquote, urlparse

HOME = Path.home()
LLM_DIR, SD_DIR = HOME / "models/llm", HOME / "models/sd"
OUT_DIR, WORK_DIR = HOME / "storage/downloads/ai-out", HOME / "workspace"
PID_FILE, LOG_FILE = HOME / ".llama-server.pid", HOME / ".llama-server.log"
MODEL_FILE, CHAT_FILE = HOME / ".hub-model", HOME / ".hub-chat.json"
DRAW_SCRIPT = HOME / "bin/draw.sh"
SD_BIN = HOME / "stable-diffusion.cpp/build/bin/sd-cli"
HUB_PORT = int(os.environ.get("HUB_PORT", "8090"))
LLM_PORT = int(os.environ.get("PORT", "8080"))
LLM_CTX, LLM_THREADS = os.environ.get("CTX", "6144"), os.environ.get("THREADS", "4")
PROFILES = {
    "general": "Отвечай кратко и по делу на языке пользователя.",
    "code": "Пиши рабочий минимальный код без лишней воды.",
    "bob": (
        "Ты пишешь компактные валидные сценарии .pipe для 3D-движка Bob (размеры в мм). "
        "Возвращай ТОЛЬКО код внутри блока ```pipe ... ``` без пояснений. "
        "Каждая деталь присваивается имени: part = ... (последняя экспортируется в STL). "
        "Нет блоков, импортов, циклов while/for (допустимы списковые включения [f(i) for i in range(n)] и тернарник a if c else b). "
        "НЕ используй OpenSCAD (difference, union, translate, cube, cylinder). "
        "Примитивы: box(sx, sy, sz, at=(x,y,z), rot=(rx,ry,rz)), "
        "cyl(r, h, segs=32, at=..., rot=...), cone(r0, r1, h), sphere(r), torus(R, r), "
        "pipe(ro, ri, h), extrude2d(points, z0, z1), revolve(profile, segs=48), "
        "gear(teeth=N, module=M, h=H, bore=R), thread(r_minor=R0, r_major=R1, pitch=P, turns=T). "
        "Операции через |: | add(shape), | cut(shape), | intersect(shape), "
        "| move(dx, dy, dz), | rot(rx, ry, rz), | scale(sx, sy, sz), | mirror(axis), "
        "| fillet(all, r), | chamfer(all, w), | shell(t), | align_z0(z). "
        "at= принимает точку (x,y,z) или список точек [(x1,y1,z1), (x2,y2,z2)] для серии отверстий. "
        "Следи, чтобы вырезы cut() выступали за грани детали и сетка оставалась watertight (без non-manifold рёбер). "
        "Пример: bracket = box(50, 30, 5) | add(box(5, 30, 32, at=(-22.5, 0, 13.5))) | fillet(all, 1) | cut(cyl(2.4, 12, at=[(4, -8, 0), (4, 8, 0)]))"
    ),
    "sd": "Переведи в английские теги для SD 1.5 (до 55 слов через запятую).",
}
for d in (LLM_DIR, SD_DIR, OUT_DIR, WORK_DIR):
    d.mkdir(parents=True, exist_ok=True)
LOCK, ACTIVE = threading.Lock(), {"proc": None, "label": ""}
Q_LOCK, DRAW_Q, Q_DONE, Q_ALIVE, Q_SEQ = threading.Lock(), [], [], False, 0
Q_CUR = None
DRAW_CMD_RE = re.compile(
    r"^\s*(?:(?:пожалуйста|можешь|давай)\s+[, ]*)?(?:/draw|нарисуй(?:те|-ка|\s+мне)?|нарисовать|сгенерируй(?:те)?(?:\s+(?:картинку|изображение|арт|фото))?|(?:создай|сделай)(?:те)?\s+(?:картинку|изображение|арт|фото))\s*[:,\-]?\s*(.+)$",
    re.I | re.S,
)

BOB_CUR = None
def safe_name(s, d):
    return "".join(c for c in (s or "") if c.isalnum() or c in "-_") or d

def list_llms():
    return sorted(p.name for p in LLM_DIR.glob("*.gguf") if p.is_file())

def list_sd():
    return sorted(p.name for p in SD_DIR.iterdir() if p.is_file() and p.suffix.lower() in {".safetensors", ".ckpt", ".gguf"})

def sel_llm():
    names = list_llms()
    if not names:
        return None
    saved = MODEL_FILE.read_text("utf-8").strip() if MODEL_FILE.exists() else ""
    return saved if saved in names else names[0]

def read_pid():
    try:
        pid = int(PID_FILE.read_text("utf-8").strip())
        os.kill(pid, 0)
        return pid
    except Exception:
        PID_FILE.unlink(missing_ok=True)
        return None

def start_llm(name=None):
    if read_pid():
        return True, "Уже запущен"
    chosen = name or sel_llm()
    if not chosen or not (LLM_DIR / chosen).is_file():
        return False, "Нет .gguf в ~/models/llm"
    MODEL_FILE.write_text(chosen, "utf-8")
    subprocess.run(["termux-wake-lock"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    with open(LOG_FILE, "ab") as lf:
        p = subprocess.Popen(
            ["llama-server", "-m", str(LLM_DIR / chosen), "-c", LLM_CTX, "-t", LLM_THREADS, "-ngl", os.environ.get("NGL", "99"), "-fa", "off", "--host", "127.0.0.1", "--port", str(LLM_PORT)],
            stdout=lf, stderr=subprocess.STDOUT, start_new_session=True,
        )
    PID_FILE.write_text(str(p.pid), "utf-8")
    return True, f"Запущен {chosen}"

def stop_llm():
    pid = read_pid()
    if pid:
        try:
            os.kill(pid, signal.SIGTERM)
            for _ in range(25):
                time.sleep(0.2)
                os.kill(pid, 0)
        except OSError:
            pass
    PID_FILE.unlink(missing_ok=True)
    return True, "Остановлен"

def stop_job():
    with LOCK:
        p = ACTIVE["proc"]
    if not p or p.poll() is not None:
        return False, "Нет активной задачи"
    try:
        os.killpg(os.getpgid(p.pid), signal.SIGTERM)
    except OSError:
        pass
    return True, "Задача остановлена"

def run_cmd(cmd, env=None, timeout=300, label="job"):
    p = subprocess.Popen(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True, env=env, start_new_session=True)
    with LOCK:
        ACTIVE["proc"], ACTIVE["label"] = p, label
    try:
        out, err = p.communicate(timeout=timeout)
        return p.returncode, out or "", err or ""
    except subprocess.TimeoutExpired:
        stop_job()
        return -1, "", "Таймаут"
    finally:
        with LOCK:
            ACTIVE["proc"], ACTIVE["label"] = None, ""

def ask_llm(msgs, temp=0.35):
    if not read_pid():
        ok, err = start_llm()
        if not ok:
            return None, err
        time.sleep(3)
    body = json.dumps({"messages": msgs, "temperature": temp, "max_tokens": 384, "chat_template_kwargs": {"enable_thinking": False}}).encode("utf-8")
    req = urllib.request.Request(f"http://127.0.0.1:{LLM_PORT}/v1/chat/completions", data=body, headers={"Content-Type": "application/json"})
    for i in range(20):
        try:
            with urllib.request.urlopen(req, timeout=180) as r:
                return json.loads(r.read().decode("utf-8"))["choices"][0]["message"]["content"], None
        except Exception as exc:
            if "503" in str(exc) and i < 19:
                time.sleep(2)
            elif i == 0:
                time.sleep(2.5)
            else:
                return None, str(exc)

def llm_progress():
    try:
        lines = LOG_FILE.read_text("utf-8", errors="ignore").splitlines()[-25:]
        txt = "\n".join(lines)
        start = txt.rfind("processing task")
        if start == -1:
            return None
        tail = txt[start:]
        if "slot      release:" in tail:
            return None
        matches = re.findall(r"n_gen =\s+(\d+), tg =\s+([\d.]+) t/s", tail)
        if not matches:
            return {"n": 0, "tg": 0.0, "eta": None}
        n, tg = int(matches[-1][0]), float(matches[-1][1])
        eta = round(max(0, 384 - n) / tg) if tg > 0 else None
        return {"n": n, "tg": tg, "eta": eta}
    except Exception:
        return None

def temp_c():
    for z in sorted(Path("/sys/class/thermal").glob("thermal_zone*/temp")):
        try:
            v = float(z.read_text("utf-8").strip())
            if v > 1000:
                v /= 1000.0
            if 15.0 <= v <= 95.0:
                return round(v, 1)
        except Exception:
            pass
    return None

def mem_info():
    try:
        txt = Path("/proc/meminfo").read_text("utf-8")
        a = int(re.search(r"MemAvailable:\s+(\d+)", txt).group(1)) / 1048576
        t = int(re.search(r"MemTotal:\s+(\d+)", txt).group(1)) / 1048576
        return {"avail": round(a, 2), "total": round(t, 2)}
    except Exception:
        return None



def draw_worker():
    global Q_ALIVE, Q_CUR
    was_on = read_pid() is not None
    if was_on:
        stop_llm()
    try:
        while True:
            with Q_LOCK:
                if not DRAW_Q:
                    Q_ALIVE = False
                    break
                job = DRAW_Q.pop(0)
            out_p = OUT_DIR / job["fname"]
            env = os.environ.copy()
            _pin = (HOME / ".sd-model").read_text("utf-8").strip() if (HOME / ".sd-model").exists() else ""
            _use = os.path.basename(_pin or job["sd_model"] or "")
            if _use:
                env["SD_MODEL"] = _use
            env.update({"SIZE": job["size"], "STEPS": job["steps"], "CFG": job["cfg"]})
            for _ in range(12):
                mi = mem_info()
                if mi and mi.get("avail", 0) >= 2.5:
                    break
                time.sleep(0.5)
            steps_n = max(1, int(float(job.get("steps") or 2)))
            est_s = 55 + 26 * steps_n
            with Q_LOCK:
                Q_CUR = {"file": job["fname"], "t0": time.time(), "est": est_s, "steps": steps_n}
            try:
                rc, _, _ = run_cmd([str(DRAW_SCRIPT), job["prompt"], str(out_p)], env=env, timeout=360, label=job["fname"])
            finally:
                with Q_LOCK:
                    Q_CUR = None
            with Q_LOCK:
                Q_DONE.append({"file": job["fname"], "ok": rc == 0 and out_p.exists()})
                del Q_DONE[:-10]
    finally:
        if was_on:
            start_llm()
HTML = r"""<!doctype html><html lang="ru"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><title>AI Hub</title>
<style>
:root{
  --bg:#0b0d0e;--panel:#131618;--well:#090b0c;
  --amber:#d99a26;--amber-dim:#5c4316;--lime:#c4e86b;
  --cyan:#38d9c0;--text:#e6e2d3;--muted:#8a8576;
}
body{
  font-family:ui-monospace,SFMono-Regular,Menlo,monospace;
  background-color:var(--bg);
  background-image:radial-gradient(rgba(217,154,38,.12) 1px,transparent 1px);
  background-size:16px 16px;
  color:var(--text);margin:0 auto;padding:10px;max-width:760px;
}
body::before{
  content:"[ AI-DECK // 8090 ]  TERMUX-NODE";
  display:block;font-size:11px;letter-spacing:.14em;
  color:var(--amber);border:1px solid var(--amber-dim);
  border-left:4px solid var(--lime);background:var(--panel);
  padding:6px 10px;margin-bottom:10px;
  clip-path:polygon(0 0,calc(100% - 10px) 0,100% 10px,100% 100%,0 100%);
}
.box{
  position:relative;background:var(--panel);
  border:1px solid var(--amber-dim);border-left:3px solid var(--amber);
  border-radius:0;padding:10px;margin-bottom:10px;
  clip-path:polygon(0 0,calc(100% - 12px) 0,100% 12px,100% 100%,10px 100%,0 calc(100% - 10px));
}
#st{
  font-size:11px;letter-spacing:.05em;color:var(--cyan);
  border-bottom:1px solid var(--amber-dim);padding-bottom:6px;margin-bottom:6px;
}
input,select,textarea,button{
  width:100%;margin:4px 0;padding:8px 10px;border-radius:0;
  border:1px solid var(--amber-dim);background:var(--well);
  color:var(--text);font-family:inherit;font-size:13px;box-sizing:border-box;
}
input:focus,select:focus,textarea:focus{outline:none;border-color:var(--amber);}
button{
  cursor:pointer;background:#1b1f21;color:var(--amber);
  text-transform:uppercase;letter-spacing:.06em;font-size:12px;font-weight:600;
  clip-path:polygon(0 0,calc(100% - 8px) 0,100% 8px,100% 100%,0 100%);
}
button:active{background:var(--amber);color:#0b0d0e;}
.row{display:flex;gap:6px}.row>*{flex:1}
pre{
  background:var(--well);border:1px solid #2b2e30;border-left:2px solid var(--cyan);
  padding:8px;border-radius:0;white-space:pre-wrap;font-size:12px;
  color:#d9f5ef;overflow:auto;
}
img{max-width:100%;border-radius:0;margin-top:6px;border:1px solid var(--amber-dim)}
.av,.avp{
  display:flex;align-items:center;gap:10px;margin-bottom:10px;
  background:var(--panel);border:1px solid var(--amber-dim);
  border-left:4px solid var(--cyan);padding:8px;
  clip-path:polygon(0 0,calc(100% - 12px) 0,100% 12px,100% 100%,0 100%);
}
.av img,.avp img,.av svg{
  width:60px;height:60px;flex:none;object-fit:cover;margin:0;
  border:1px solid var(--amber);border-bottom:3px solid var(--cyan);background:var(--well);
}
.av.think .eye{fill:var(--amber)}.avp.think img{border-color:var(--amber)}
.av.speak .mouth{animation:talk .18s infinite alternate}
.avp.speak img{border-color:var(--lime);border-bottom-color:var(--lime)}
@keyframes talk{from{transform:scaleY(.35)}to{transform:scaleY(1.6)}}
.mouth{transform-origin:center 38px}
.av img{width:116px!important;height:132px!important;border-radius:10px!important;border-bottom:6px solid var(--cyan)!important;object-position:top center!important}.av{align-items:stretch!important}.mod-h{display:flex;justify-content:space-between;align-items:center;cursor:pointer;user-select:none;font-size:11px;letter-spacing:.1em;color:var(--amber);border-bottom:1px solid var(--amber-dim);padding-bottom:6px;margin-bottom:8px}.mod-h .mod-s{color:var(--cyan);font-size:10px}.box.folded .mod-h{margin-bottom:0;border-bottom:none;padding-bottom:0}.box.folded .mod-b{display:none}@font-face{font-family:'CyberDeck';src:url('/files/chakra-regular.ttf') format('truetype');font-weight:400;font-display:swap}@font-face{font-family:'CyberDeck';src:url('/files/chakra-bold.ttf') format('truetype');font-weight:700;font-display:swap}body,button,select,.mod-h,#st,.avmeta{font-family:'CyberDeck',ui-monospace,monospace!important}body::before{font-family:'CyberDeck',ui-monospace,monospace!important;font-weight:700;letter-spacing:.18em!important}.mod-h{font-weight:700;letter-spacing:.12em!important;font-size:12px!important}button{font-weight:700!important;letter-spacing:.1em!important}textarea,pre,code{font-family:ui-monospace,SFMono-Regular,Menlo,monospace!important}.mod-h{gap:8px!important}.mod-h>span:first-child{min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}.mod-h .mod-s{white-space:nowrap!important;flex:none!important;margin-left:auto!important}button.tri-voice{position:relative!important;width:96px!important;height:86px!important;flex:0 0 96px!important;align-self:center!important;margin:0 0 0 auto!important;padding:0!important;border:none!important;background:transparent!important;clip-path:none!important;display:inline-flex!important;align-items:center!important;justify-content:center!important;color:var(--text)!important}button.tri-voice .tri-bg{position:absolute;inset:0;width:100%;height:100%;pointer-events:none}button.tri-voice span{position:relative;z-index:1;margin-top:20px;font-size:11px;font-weight:700;letter-spacing:.1em}button.tri-voice:active{background:transparent!important;transform:scale(0.95)}button.tri-voice:active span{color:var(--amber)!important}body[data-ui='scan']::after{content:'';position:fixed;inset:0;pointer-events:none;z-index:99;background:repeating-linear-gradient(0deg,rgba(0,0,0,.16) 0,rgba(0,0,0,.16) 1px,transparent 1px,transparent 3px)}body[data-ui='scan'] .box{clip-path:polygon(12px 0,calc(100% - 12px) 0,100% 12px,100% calc(100% - 12px),calc(100% - 12px) 100%,12px 100%,0 calc(100% - 12px),0 12px)!important;border-left:1px solid var(--amber)!important;border-right:1px solid var(--amber)!important}body[data-ui='scan'] .mod-h,body[data-ui='scan']::before{text-shadow:0 0 8px var(--amber)}body[data-ui='corp']{background-image:none!important}body[data-ui='corp']::before,body[data-ui='corp'] .box,body[data-ui='corp'] button:not(.tri-voice),body[data-ui='corp'] .av{clip-path:none!important;border-radius:0!important}body[data-ui='corp'] .box{border:1px solid var(--amber-dim)!important;border-left:6px solid var(--amber)!important}body[data-ui='corp'] button:not(.tri-voice){background:var(--well)!important;border:1px solid var(--amber)!important;text-align:left!important;padding-left:12px!important}body[data-ui='crt']{background-image:repeating-linear-gradient(0deg,transparent 0,transparent 2px,rgba(255,255,255,.045) 2px,rgba(255,255,255,.045) 4px)!important;background-size:auto!important}body[data-ui='crt'],body[data-ui='crt'] button,body[data-ui='crt'] select,body[data-ui='crt'] .mod-h,body[data-ui='crt'] #st{font-family:ui-monospace,SFMono-Regular,Menlo,monospace!important}body[data-ui='crt'] .box,body[data-ui='crt'] button:not(.tri-voice),body[data-ui='crt']::before{clip-path:none!important;border-style:dashed!important;border-color:var(--amber)!important}body[data-ui='crt'] .mod-h,body[data-ui='crt'] #st,body[data-ui='crt']::before{text-shadow:0 0 6px var(--cyan)}body{display:flex!important;flex-direction:column!important}body>#qbar{order:1}body>#av{order:2}body>.box[data-slot='1']{order:10}body>.box[data-slot='2']{order:20}body>.box[data-slot='3']{order:30}body>.box[data-slot='4']{order:40}body>.box[data-slot='5']{order:50}body[data-ui='scan']>#av{order:1;flex-direction:row-reverse!important}body[data-ui='scan']>#qbar{order:2}body[data-ui='scan']>#av button.tri-voice{margin:0 auto 0 0!important}body[data-ui='scan']>.box[data-slot='4']{order:15}body[data-ui='scan']>.box[data-slot='3']{order:18}body[data-ui='corp']>#av{flex-direction:column!important;align-items:center!important;text-align:center}body[data-ui='corp']>#av button.tri-voice{margin:6px 0 0 0!important}body[data-ui='corp']>.box[data-slot='5']{order:25}body[data-ui='crt']>#av{order:3;padding:6px!important}body[data-ui='crt']>#av img{width:72px!important;height:72px!important}body[data-ui='crt']>.box[data-slot='3']{order:15}.mod-ico{color:var(--cyan);margin-right:6px;font-weight:700}body[data-ui='major']{background-image:linear-gradient(rgba(124,255,43,.05) 1px,transparent 1px),linear-gradient(90deg,rgba(124,255,43,.05) 1px,transparent 1px)!important;background-size:6px 6px!important}body[data-ui='major']::before{content:'[ MAJOR OS // ONLINE ]  ////////////';letter-spacing:.12em;border-color:var(--amber)!important;border-left:8px solid var(--amber)!important}body[data-ui='major'] .box{clip-path:polygon(0 0,calc(100% - 16px) 0,100% 16px,100% 100%,14px 100%,0 calc(100% - 14px))!important;border:1px solid var(--amber)!important;border-left:5px solid var(--amber)!important;background-image:linear-gradient(-55deg,var(--amber) 0,var(--amber) 4px,transparent 4px,transparent 9px)!important;background-repeat:no-repeat!important;background-position:right 14px bottom 6px!important;background-size:84px 6px!important}body[data-ui='major']>#av img{border-radius:50%!important;border:3px solid var(--amber)!important;box-shadow:0 0 0 3px var(--bg),0 0 0 5px var(--amber-dim)!important;width:98px!important;height:98px!important}body[data-ui='major'] button:not(.tri-voice){background:linear-gradient(90deg,rgba(124,255,43,.22),rgba(124,255,43,.06))!important;border:1px solid var(--amber)!important;color:var(--text)!important}body[data-ui='major']>.box[data-slot='2']{order:12}body[data-ui='major']>.box[data-slot='3']{order:22}body[data-ui='fui']{background-image:radial-gradient(rgba(255,255,255,.08) 1px,transparent 1px)!important;background-size:14px 14px!important}body[data-ui='fui'] .box{clip-path:polygon(14px 0,calc(100% - 14px) 0,100% 14px,100% calc(100% - 14px),calc(100% - 14px) 100%,14px 100%,0 calc(100% - 14px),0 14px)!important;border:1px solid var(--amber-dim)!important}body[data-ui='fui'] .mod-h{background:var(--amber)!important;color:#050505!important;padding:4px 8px!important;border-bottom:none!important}body[data-ui='fui'] .mod-h .mod-s,body[data-ui='fui'] .mod-ico{color:#050505!important}body[data-ui='fui']>#av{flex-direction:row-reverse!important}body[data-ui='fui']>#av button.tri-voice{margin:0 auto 0 0!important}body[data-ui='fui']>.box[data-slot='3']{order:14}body[data-ui='fui']>.box[data-slot='4']{order:18}body[data-ui='paper']{background-image:linear-gradient(rgba(17,19,21,.05) 1px,transparent 1px),linear-gradient(90deg,rgba(17,19,21,.05) 1px,transparent 1px)!important;background-size:18px 18px!important;color:var(--text)!important}body[data-ui='paper']::before{background:#141618!important;color:#f3f4f2!important;border-color:#141618!important;border-left:6px solid #141618!important}body[data-ui='paper'] .box,body[data-ui='paper']>#av{background:#ffffff!important;border:1.5px solid #141618!important;border-left:5px solid #141618!important;color:#111315!important}body[data-ui='paper'] .mod-h{background:#141618!important;color:#ffffff!important;padding:4px 8px!important;border-bottom:none!important}body[data-ui='paper'] .mod-h .mod-s,body[data-ui='paper'] .mod-ico{color:#e5e7eb!important}body[data-ui='paper'] button:not(.tri-voice){background:#f3f4f2!important;color:#111315!important;border:1.5px solid #141618!important}body[data-ui='paper'] button:not(.tri-voice):active{background:#141618!important;color:#ffffff!important}body[data-ui='paper'] pre,body[data-ui='paper'] input,body[data-ui='paper'] select,body[data-ui='paper'] textarea{background:#f7f8f6!important;color:#111315!important;border:1px solid #9aa0a6!important}body[data-ui='paper'] #st,body[data-ui='paper'] #bmeta,body[data-ui='paper'] .avmeta span:last-child{color:#111315!important}body[data-ui='paper']>.box[data-slot='2']{order:12}body[data-ui='paper']>.box[data-slot='5']{order:16}button.tri-voice span{color:#e6e2d3!important}body[data-ui='paper'] button.tri-voice span{color:#f3f4f2!important}body>.box[data-slot='6']{order:60!important}.tts-row{display:flex!important;align-items:center!important;gap:8px!important;width:100%!important;margin:0 0 6px 0!important}.tts-row>#voice{flex:1 1 auto!important;min-width:0!important;width:auto!important;margin:0!important}.tts-pill{flex:0 0 auto!important;display:inline-flex!important;align-items:center!important;gap:8px!important;margin:0!important;padding:8px 10px!important;background:var(--well)!important;border:1px solid var(--amber-dim)!important;color:var(--text)!important;font-size:11px!important;font-weight:700!important;letter-spacing:.08em!important;text-transform:uppercase!important;white-space:nowrap!important;cursor:pointer!important;clip-path:polygon(0 0,calc(100% - 7px) 0,100% 7px,100% 100%,0 100%)}.tts-pill:has(#tts:checked){border-color:var(--amber)!important;color:var(--amber)!important}.tts-pill>#tts{appearance:none!important;-webkit-appearance:none!important;margin:0!important;width:14px!important;height:14px!important;flex:0 0 14px!important;border:1px solid var(--amber-dim)!important;background:var(--panel)!important;position:relative!important;cursor:pointer!important}.tts-pill>#tts:checked{border-color:var(--amber)!important;background:var(--amber)!important;box-shadow:0 0 6px rgba(217,154,38,.45)!important}.tts-pill>#tts:checked::after{content:'';position:absolute;left:4px;top:1px;width:4px;height:8px;border:solid var(--bg);border-width:0 2px 2px 0;transform:rotate(45deg)}.av-side{display:flex!important;flex-direction:column!important;align-items:center!important;justify-content:center!important;gap:6px!important;margin:0 0 0 auto!important;flex:0 0 auto!important}body[data-ui='scan']>#av .av-side,body[data-ui='fui']>#av .av-side{margin:0 auto 0 0!important}body[data-ui='corp']>#av .av-side{margin:6px 0 0 0!important}.av-side button.tri-voice{margin:0!important}.av-status{display:inline-flex!important;align-items:center!important;justify-content:center!important;gap:6px!important;min-width:96px!important;padding:4px 8px!important;background:var(--well)!important;border:1px solid var(--amber-dim)!important;color:var(--cyan)!important;font-size:10px!important;font-weight:700!important;letter-spacing:.08em!important;text-transform:uppercase!important;white-space:nowrap!important;clip-path:polygon(0 0,calc(100% - 6px) 0,100% 6px,100% 100%,0 100%)}.av-status::before{content:'';width:6px;height:6px;flex:0 0 6px;background:var(--lime);box-shadow:0 0 6px var(--lime)}#av.speak .av-status{border-color:var(--amber)!important;color:var(--amber)!important}#av.speak .av-status::before{background:var(--amber);box-shadow:0 0 8px var(--amber)}body[data-ui='corp'] .av-status,body[data-ui='crt'] .av-status,body[data-ui='corp'] .tts-pill,body[data-ui='crt'] .tts-pill{clip-path:none!important}#dlgbox{order:4!important;position:relative!important;display:flex!important;align-items:stretch!important;margin:8px 0 14px 0!important;padding:0!important;background:var(--well)!important;border:1px solid var(--text)!important;clip-path:polygon(0 0,100% 0,100% calc(100% - 14px),calc(100% - 14px) 100%,0 100%)!important;overflow:visible!important}#dlgbox .dlg-rail{flex:0 0 22px!important;background:var(--text)!important;color:var(--bg)!important;writing-mode:vertical-rl!important;transform:rotate(180deg)!important;display:flex!important;align-items:center!important;justify-content:center!important;font-size:9px!important;font-weight:700!important;letter-spacing:.14em!important;padding:6px 0!important;user-select:none!important}#dlgbox .dlg-main{flex:1 1 auto!important;min-width:0!important;padding:7px 28px 10px 10px!important;display:flex!important;flex-direction:column!important;gap:5px!important;position:relative!important}#dlgbox .dlg-top{display:flex!important;align-items:center!important;justify-content:space-between!important;font-size:9px!important;color:var(--muted)!important;letter-spacing:.1em!important}#dlgbox .dlg-bar{height:3px!important;width:100%!important;background:rgba(255,255,255,.08)!important;overflow:hidden!important}#dlgbox .dlg-fill{height:100%!important;width:12%;background:var(--amber)!important;transition:width .18s linear!important}#dlgbox.streaming .dlg-fill{background:var(--cyan)!important;box-shadow:0 0 8px var(--cyan)!important}#dlgbox .dlg-txt{min-height:42px!important;max-height:112px!important;overflow-y:auto!important;font-size:12px!important;line-height:1.38!important;color:var(--text)!important;white-space:pre-wrap!important;word-break:break-word!important}#dlgbox .dlg-txt::after{content:'▮';margin-left:3px;color:var(--amber);animation:dlgBlink .75s steps(1) infinite}@keyframes dlgBlink{50%{opacity:0}}#dlgbox .dlg-dots{position:absolute!important;right:10px!important;bottom:7px!important;width:16px!important;height:14px!important;pointer-events:none!important;background-image:radial-gradient(var(--text) 1.4px,transparent 1.6px)!important;background-size:5px 5px!important;clip-path:polygon(100% 0,100% 100%,0 100%)!important;opacity:.85!important}#dlgbox .dlg-foot{position:absolute!important;left:0!important;bottom:-13px!important;font-size:8px!important;color:var(--muted)!important;letter-spacing:.12em!important}#gal{display:grid!important;grid-template-columns:repeat(2,minmax(0,1fr))!important;gap:8px!important;align-items:start!important}#gal>div,#gal>figure{margin:0!important;min-width:0!important}#gal img{width:100%!important;height:auto!important;aspect-ratio:1/1;object-fit:cover;display:block}#gfolders{display:flex;flex-wrap:wrap;gap:6px;margin:6px 0 8px 0;align-items:stretch}.gfold{position:relative;flex:0 0 calc(33.333% - 4px);min-width:86px;padding:7px 7px 11px 7px;background:#17191a;border:1px solid #3c4043;cursor:pointer;user-select:none;clip-path:polygon(7px 0,calc(100% - 7px) 0,100% 7px,100% calc(100% - 7px),calc(100% - 7px) 100%,7px 100%,0 calc(100% - 7px),0 7px)}.gfold::before{content:'';position:absolute;inset:2px;pointer-events:none;background:linear-gradient(var(--text),var(--text)) left top/8px 1.5px no-repeat,linear-gradient(var(--text),var(--text)) left top/1.5px 8px no-repeat,linear-gradient(var(--text),var(--text)) right top/8px 1.5px no-repeat,linear-gradient(var(--text),var(--text)) right top/1.5px 8px no-repeat,linear-gradient(var(--text),var(--text)) left bottom/8px 1.5px no-repeat,linear-gradient(var(--text),var(--text)) left bottom/1.5px 8px no-repeat,linear-gradient(var(--text),var(--text)) right bottom/8px 1.5px no-repeat,linear-gradient(var(--text),var(--text)) right bottom/1.5px 8px no-repeat;opacity:.65}.gfold.active{border-color:var(--amber);box-shadow:0 0 0 1px var(--amber)}.gfold.active::before{opacity:1}.gfold-plate{height:38px;background:var(--text);color:#141618;display:flex;align-items:center;justify-content:center;clip-path:polygon(0 0,100% 0,100% calc(100% - 8px),calc(100% - 8px) 100%,0 100%)}.gfold-plate svg{width:34px;height:24px;display:block}.gfold-nm{margin-top:4px;font-size:9px;font-weight:700;letter-spacing:.08em;color:var(--text);white-space:nowrap;overflow:hidden;text-overflow:ellipsis;text-transform:uppercase}.gfold-cnt{font-size:8px;color:var(--muted);letter-spacing:.12em;line-height:1.1}.gfold.active .gfold-nm{color:var(--amber)}.gfold-add{display:flex;flex-direction:column;align-items:center;justify-content:center;border-style:dashed;border-color:var(--amber-dim);min-height:76px;color:var(--amber);font-size:10px;font-weight:700;letter-spacing:.08em}.gmov{width:100%!important;margin-top:4px!important;padding:4px 6px!important;font-size:10px!important}#galToggle{width:100%!important;margin:6px 0 4px 0!important;padding:7px 10px!important;display:flex!important;align-items:center!important;justify-content:space-between!important;background:var(--well)!important;border:1px solid var(--amber-dim)!important;color:var(--amber)!important;font-size:11px!important;font-weight:700!important;letter-spacing:.08em!important;text-transform:uppercase!important;cursor:pointer!important;clip-path:polygon(0 0,calc(100% - 8px) 0,100% 8px,100% 100%,0 100%)}body.gal-hidden #gal,body.gal-hidden #gfolders{display:none!important}body[data-ui='corp'] #galToggle,body[data-ui='crt'] #galToggle{clip-path:none!important}#aveq{position:relative!important;flex:0 0 78px!important;width:78px!important;height:74px!important;align-self:center!important;margin:0 auto!important;padding:8px 6px!important;background:#17191a!important;border:1px solid #3c4043!important;display:flex!important;align-items:center!important;justify-content:center!important;clip-path:polygon(8px 0,calc(100% - 8px) 0,100% 8px,100% calc(100% - 8px),calc(100% - 8px) 100%,8px 100%,0 calc(100% - 8px),0 8px)!important}#aveq::before{content:'';position:absolute;inset:2px;pointer-events:none;background:linear-gradient(var(--text),var(--text)) left top/8px 1.5px no-repeat,linear-gradient(var(--text),var(--text)) left top/1.5px 8px no-repeat,linear-gradient(var(--text),var(--text)) right top/8px 1.5px no-repeat,linear-gradient(var(--text),var(--text)) right top/1.5px 8px no-repeat,linear-gradient(var(--text),var(--text)) left bottom/8px 1.5px no-repeat,linear-gradient(var(--text),var(--text)) left bottom/1.5px 8px no-repeat,linear-gradient(var(--text),var(--text)) right bottom/8px 1.5px no-repeat,linear-gradient(var(--text),var(--text)) right bottom/1.5px 8px no-repeat;opacity:.65}#aveq::after{content:'18';position:absolute;left:9px;bottom:2px;font-size:7px;color:var(--muted);letter-spacing:.1em;line-height:1}#aveq svg{width:64px;height:46px;display:block;overflow:visible}#aveq .eq-top{fill:var(--text);opacity:.26;transition:opacity .12s,fill .12s,transform .12s;transform-box:fill-box;transform-origin:center}#aveq .eq-bot{fill:none;stroke:var(--text);stroke-width:2.1;opacity:.26;transition:opacity .12s,stroke .12s,transform .12s;transform-box:fill-box;transform-origin:center}#aveq.active{border-color:var(--amber)!important}#aveq.active .eq-top{fill:var(--amber)}#aveq.active .eq-bot{stroke:var(--cyan)}</style><link rel="manifest" href="/manifest.json"><meta name="theme-color" content="#d99a26"><meta name="mobile-web-app-capable" content="yes"></head><body>
<div class="box"><div id="st">...</div><button type="button" id="panicbtn" onclick="panicStop()" style="border-color:#e05a47;color:#f87171">СТОП ВСЁ</button><button type="button" id="bkpbtn" onclick="makeBackup()">БЭКАП СКРИПТОВ</button><div id="uibar" style="margin:4px 0"><div class="row"><button type="button" onclick="setUiSkin('deck')">DECK</button><button type="button" onclick="setUiSkin('scan')">SCAN</button><button type="button" onclick="setUiSkin('corp')">CORP</button><button type="button" onclick="setUiSkin('crt')">CRT</button></div><div class="row"><button type="button" onclick="setUiSkin('major')">MAJOR</button><button type="button" onclick="setUiSkin('fui')">FUI</button><button type="button" onclick="setUiSkin('paper')">PAPER</button></div></div><div id="tbar" style="margin:4px 0"><div class="row"><button type="button" onclick="setDeckTheme('amber')">AMBER</button><button type="button" onclick="setDeckTheme('cyan')">CYAN</button><button type="button" onclick="setDeckTheme('red')">RED</button></div><div class="row"><button type="button" onclick="setDeckTheme('lime')">LIME</button><button type="button" onclick="setDeckTheme('violet')">VIOLET</button><button type="button" onclick="setDeckTheme('ice')">ICE</button></div></div><div id="tel" style="font-size:10px;color:#8a8576;margin-bottom:6px"><div id="telt" style="display:flex;justify-content:space-between;margin-bottom:3px"><span>RAM TELEMETRY</span><span>--</span></div><div style="height:5px;background:#090b0c;border:1px solid #5c4316"><div id="telb" style="height:100%;width:0%;background:#38d9c0;transition:width .3s"></div></div></div><select id="llm"></select>
<div class="row"><button onclick="post('/api/llm/start',{model:llm.value})">Старт</button>
<button onclick="post('/api/llm/stop',{})">Стоп LLM</button>
<button onclick="post('/api/job/stop',{})">Стоп задачу</button></div></div>
<div id="qbar" class="row" style="margin-bottom:10px"><button type="button" onclick="foldAll(true)">СВЕРНУТЬ ВСЕ</button><button type="button" onclick="foldAll(false)">РАЗВЕРНУТЬ ВСЕ</button><button type="button" onclick="replayTts()">ПОВТОР TTS</button></div><div id="av" class="av"><img id="avimg" alt="avatar" src="/files/avatar.png?v=1" style="width:116px;height:132px;flex:none;object-fit:cover;object-position:top center;display:block;border-radius:10px;border:1px solid var(--cyan);border-bottom:6px solid var(--cyan);margin:0"><div style="flex:1"><div id="avs" style="font-size:12px;color:#9aa5b4">Готов</div>
<label style="font-size:12px"><input id="tts" type="checkbox" checked style="width:auto"> Озвучивать</label></div>
<button class="tri-voice" type="button" style="width:auto" onclick="mic()"><svg class="tri-bg" viewBox="0 0 120 106" aria-hidden="true"><path d="M53 11 Q60 1 67 11 L110 86 Q116 97 103 97 L17 97 Q4 97 10 86 Z" fill="none" stroke="#8a8576" stroke-width="1.4" opacity="0.6"/><path d="M58 6 Q65 6 70 14 L112 86" fill="none" stroke="var(--amber)" stroke-width="5.5" stroke-linecap="round"/><path d="M35 42 L10 86 Q4 97 17 97 L72 97" fill="none" stroke="#3c4043" stroke-width="5.5" stroke-linecap="round" stroke-linejoin="round"/><path d="M54 15 Q60 6 66 15 L105 83 Q110 92 99 92 L21 92 Q10 92 15 83 Z" fill="#1b1f21" stroke="var(--text)" stroke-width="1.8"/></svg><span>ГОЛОС</span></button></div>
<div class="box"><select id="voice" style="width:auto"><option value="ru_RU-irina-medium.onnx">Ирина (ж)</option><option value="ru_RU-ruslan-medium.onnx">Руслан (м)</option></select><select id="prof"><option value="general">Чат</option><option value="code">Код</option>
<option value="bob">Bob .pipe</option><option value="sd">SD промпт</option></select>
<textarea id="cp" rows="3" placeholder="Запрос"></textarea>
<div class="row"><button onclick="chat()">Отправить</button><button onclick="post('/api/chat/clear',{}).then(()=>{$('co').textContent='';$('cp').value='';try{localStorage.removeItem('deckDraft_cp');}catch(e){}if(typeof curAudio!=='undefined'&&curAudio){curAudio.pause();curAudio=null;}})">Очистить</button></div>
<pre id="co"></pre><button type="button" onclick="sendToBob()" style="margin-top:4px">В 3D-BOB И СОБРАТЬ</button></div>
<div class="box"><div class="row"><input id="bn" value="part"><select id="bf"><option>stl</option><option>glb</option><option>obj</option></select></div>
<label><input id="br" type="checkbox" style="width:auto"> Превью (--render)</label>
<div class="row"><select id="plist" onchange="loadPipe(this.value)"><option value="">ШАБЛОНЫ .PIPE (~/workspace)</option></select><button type="button" style="flex:0 0 auto;width:auto" onclick="refreshPipes()">ОБНОВИТЬ</button></div><button type="button" id="spbtn" onclick="savePipe()">СОХРАНИТЬ .PIPE</button><textarea id="bc" rows="4" placeholder="Код .pipe"></textarea>
<div class="row"><button onclick="bob(false)">Собрать</button><button onclick="bob(true)">Собрать и починить</button></div>
<div id="bpbox" style="display:none;margin:6px 0;font-size:10px;color:#38d9c0"><div id="bptxt" style="display:flex;justify-content:space-between;margin-bottom:3px"></div><div style="height:6px;background:#090b0c;border:1px solid #5c4316"><div id="bpbar" style="height:100%;width:0%;background:#c4e86b;transition:width .25s"></div></div></div><pre id="bo"></pre><img id="bp" hidden><div id="bmeta" style="margin-top:6px;font-size:11px;color:#38d9c0"></div><div id="stlbox" style="display:none;margin-top:8px"><canvas id="stl3d" width="360" height="260" style="width:100%;height:260px;background:#090b0c;border:1px solid #5c4316;touch-action:none;display:block"></canvas><div class="row" style="margin-top:4px"><button type="button" onclick="stlZoom(1.25)">ZOOM +</button><button type="button" onclick="stlZoom(0.8)">ZOOM -</button><button type="button" onclick="stlReset()">СБРОС ВИДА</button><button type="button" onclick="snapZ0()">НА СТОЛ (Z=0)</button><button type="button" onclick="applyTolStep(0.15)">ЗАЗОР +0.15</button><button type="button" onclick="downloadPipe()">СКАЧАТЬ .PIPE</button></div><div class="row" style="margin-top:4px"><button type="button" onclick="stlView(0,1.5708)">TOP</button><button type="button" onclick="stlView(0,0)">FRONT</button><button type="button" onclick="stlView(0.65,0.45)">ISO</button></div></div></div>
<div class="box"><div id="refbox" style="margin:6px 0;padding:6px;border:1px solid var(--amber-dim)"><div class="row"><label style="flex:1;display:flex;align-items:center;justify-content:center;padding:8px;border:1px solid var(--amber);background:var(--well);color:var(--amber);font-size:11px;font-weight:700;cursor:pointer">ФОТО С ТЕЛЕФОНА<input id="sdfile" type="file" accept="image/*" style="display:none" onchange="uploadSdRef(this)"></label><button type="button" style="flex:0 0 auto;width:auto" onclick="clearSdRef()">СБРОС ФОТО</button></div><div id="refstat" style="font-size:10px;color:var(--cyan);margin-top:4px">Режим: с нуля (txt2img)</div><img id="refprev" alt="ref" style="display:none;max-width:120px;max-height:120px;margin-top:4px;border:1px solid var(--cyan)"><div id="cmpbox" style="display:none;margin-top:6px"><div style="position:relative;width:100%;max-width:260px;aspect-ratio:1/1;border:1px solid var(--cyan);overflow:hidden;background:var(--well)"><img id="cmpbefore" alt="до" style="position:absolute;inset:0;width:100%;height:100%;object-fit:cover;display:block"><div id="cmpclip" style="position:absolute;inset:0;width:50%;overflow:hidden;border-right:2px solid var(--amber)"><img id="cmpafter" alt="после" style="width:260px;max-width:none;height:100%;object-fit:cover;display:block"></div></div><label style="display:block;font-size:10px;color:var(--cyan);margin-top:4px">Шторка ПОСЛЕ / ДО: <span id="cmpval">50</span>%<input id="cmpslider" type="range" min="0" max="100" value="50" oninput="moveCmp(this.value)" style="width:100%"></label></div><label style="display:block;font-size:10px;color:var(--muted);margin-top:4px">Сила перерисовки (STRENGTH): <span id="strval">0.65</span><input id="sdstr" type="range" min="0.2" max="0.95" step="0.05" value="0.65" oninput="$('strval').textContent=this.value" style="width:100%"></label></div><div id="sdpre" class="row" style="margin:4px 0"><button type="button" onclick="setSdPre(384,1,1)">ЭСКИЗ 384×1</button><button type="button" onclick="setSdPre(512,2,1)">АВАТАР 512×2</button><button type="button" onclick="setSdPre(512,3,1)">ДЕТАЛЬ 512×3</button></div><button type="button" onclick="promptFromChat()">ПРОМПТ ИЗ ЧАТА</button><select id="sdm"></select>
<div class="row"><input id="sz" value="512"><input id="stp" value="6"><input id="cfg" value="1.5"></div>
<input id="dp" placeholder="Промпт на английском"><input id="dn" value="img">
<button onclick="draw()">В очередь draw.sh</button><div id="dpbox" style="display:none;margin:6px 0;font-size:10px;color:#38d9c0"><div id="dptxt" style="display:flex;justify-content:space-between;margin-bottom:3px"></div><div style="height:6px;background:#090b0c;border:1px solid #5c4316"><div id="dpbar" style="height:100%;width:0%;background:#d99a26;transition:width .4s"></div></div></div><pre id="qo"></pre><div id="gal"></div></div>
<div class="box"><button onclick="files()">Обновить файлы (Downloads/ai-out)</button><button type="button" id="clnbtn" onclick="armBtn(this,'ТОЧНО?',cleanPreviews)">ЧИСТКА ПРЕВЬЮ</button><div id="fbar" class="row" style="margin:4px 0"><button type="button" onclick="setFExt('all')">ВСЕ</button><button type="button" onclick="setFExt('stl')">STL</button><button type="button" onclick="setFExt('png')">PNG</button><button type="button" onclick="setFExt('wav')">WAV</button></div><pre id="fl"></pre></div>
<script>
const $=id=>document.getElementById(id);
async function post(u,b){const r=await fetch(u,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(b)});const d=await r.json();st();return d;}
async function st(){const d=await (await fetch('/api/status')).json();
$('st').textContent=`LLM:${d.pid||'off'} | ОЗУ:${d.mem?d.mem.avail+'/'+d.mem.total+'ГБ':'?'} | Задача:${d.job||'-'}`;
const lh=d.llms.map(x=>`<option ${x===d.sel?'selected':''}>${x}</option>`).join('');if($('llm').dataset.h!==lh){$('llm').innerHTML=lh;$('llm').dataset.h=lh;}
const sh='<option value="">SD по умолчанию</option>'+d.sds.map(x=>`<option value="${x}">${x}</option>`).join('');if($('sdm').dataset.h!==sh){const cur=$('sdm').value;$('sdm').innerHTML=sh;$('sdm').dataset.h=sh;if(cur)$('sdm').value=cur;}
if(d.mem&&$('telb')){const pct=Math.min(100,Math.round((1-d.mem.avail/d.mem.total)*100));$('telb').style.width=pct+'%';$('telb').style.background=d.mem.avail<2.2?'#d99a26':'#38d9c0';$('telt').innerHTML=`<span>RAM USED ${pct}%</span><span>TEMP ${d.temp!==null?d.temp+' C':'N/A'} · FREE ${d.disk!=null?d.disk+'G':'--'}</span>`;}
if($('dpbox')){const c=d.q&&d.q.cur;if(c){$('dpbox').style.display='block';const pc=Math.min(97,Math.max(3,Math.round(c.sec/c.est*100)));const left=Math.max(0,c.est-c.sec);$('dpbar').style.width=pc+'%';$('dptxt').innerHTML=`<span>${c.file} · ${c.stage}</span><span>${c.sec}с / ~${c.est}с (ост. ~${left}с)</span>`;}else{$('dpbox').style.display='none';}}
if($('bpbox')){const b=d.bprog;if(b){$('bpbox').style.display='block';const pc=Math.min(96,Math.max(8,Math.round(b.sec/b.est*100)));$('bpbar').style.width=pc+'%';$('bptxt').innerHTML=`<span>${b.name} · ${b.stage}</span><span>${b.sec}с</span>`;}else{$('bpbox').style.display='none';}}
$('qo').textContent=JSON.stringify(d.q,null,2);
if(busy){const sec=Math.floor((Date.now()-t0)/1000);const pr=d.prog;
$('co').textContent=pr&&pr.n?`ИИ пишет: ${pr.n} ток. · ${pr.tg} т/с · прошло ${sec} с`+(pr.eta!==null?` · осталось до ~${pr.eta} с`:''):`ИИ думает (читает запрос)... ${sec} с`;}}
let busy=false,t0=0;
async function chat(){busy=true;t0=Date.now();setAv('think','Думает...');$('co').textContent='ИИ думает... 0 с';
try{const d=await post('/api/chat',{prompt:$('cp').value,profile:$('prof').value,image:window._chatImg||''}).finally(()=>{window._chatImg='';const _b=$('imgPickLbl');if(_b)_b.textContent='+ ФОТО';});$('co').textContent=d.reply||d.error||'';setAv('','Готов');if(d.reply)speak(d.reply);}
finally{busy=false;}}
async function bob(fix){const d=await post('/api/bob',{name:$('bn').value,fmt:$('bf').value,code:$('bc').value,render:$('br').checked,fix});
if(d.code)$('bc').value=d.code;$('bo').textContent=d.out||'';if(d.preview){$('bp').src='/files/'+d.preview+'?t='+Date.now();$('bp').hidden=false;}if($('bmeta')){$('bmeta').innerHTML='';try{const j=JSON.parse((d.out||'').replace(/^\[\d+\]\s*/,'').split('\n')[0]);const k=j.parts&&Object.keys(j.parts)[0];const pt=k&&j.parts[k];if(pt){const sz=[0,1,2].map(i=>(pt.bbox_max[i]-pt.bbox_min[i]).toFixed(1)).join(' x ');$('bmeta').innerHTML=`<div>${k} · ${sz} · WT: ${pt.watertight?'OK':'NO'} · V=${pt.volume} мм³</div><div>PLA 100%: ${(pt.volume/1000*1.24).toFixed(1)} г · ~20%: ${(pt.volume/1000*1.24*0.42).toFixed(1)} г</div>`;}}catch(e){}if(d.file){const a=document.createElement('a');a.href='/files/'+encodeURIComponent(d.file)+'?dl=1';a.download=d.file;a.textContent='СКАЧАТЬ '+d.file;a.style.cssText='display:inline-block;margin-top:6px;padding:7px 10px;border:1px solid #5c4316;background:#1b1f21;color:#d99a26;text-decoration:none;font-size:12px;font-weight:700';$('bmeta').appendChild(a);}if(d.file)loadStl3d(d.file);}}
async function draw(){await post('/api/draw',{prompt:$('dp').value,name:$('dn').value,sd_model:$('sdm').value,size:$('sz').value,steps:$('stp').value,cfg:$('cfg').value});}
async function files(){
  const d=await (await fetch('/api/files')).json();
  const box=$('fl');if(!box)return;
  box.innerHTML='';
  const sz=d.sizes||{};
  const list=(d.files||[]).filter(x=>fExt==='all'||x.toLowerCase().endsWith('.'+fExt));
  if(!list.length){box.textContent='Пусто';return;}
  list.forEach(x=>{
    const item=document.createElement('div');
    item.style.cssText='padding:6px 0;border-bottom:1px solid #2b2e30';
    const nm=document.createElement('div');
    nm.style.cssText='font-size:12px;color:#e6e2d3;word-break:break-all;margin-bottom:4px';
    nm.textContent=sz[x]!=null?`${x} · ${fmtSz(sz[x])}`:x;
    const row=document.createElement('div');row.className='row';
    const dl=document.createElement('a');dl.textContent='СКАЧАТЬ';
    dl.href='/files/'+encodeURIComponent(x)+'?dl=1';dl.download=x;
    dl.style.cssText='display:flex;align-items:center;justify-content:center;padding:8px;border:1px solid #5c4316;background:#1b1f21;color:#d99a26;text-decoration:none;font-size:12px;font-weight:600';
    const del=document.createElement('button');del.textContent='УДАЛИТЬ';
    del.onclick=()=>armBtn(del,'ТОЧНО?',async()=>{await post('/api/files/delete',{name:x});if(typeof lastGal!=='undefined'){lastGal='';if(typeof loadGal==='function')loadGal();}files();});
    if(/\.stl$/i.test(x)){const b3=document.createElement('button');b3.textContent='3D';b3.onclick=()=>{const cv=$('stl3d');const bx=cv&&cv.closest('.box');if(bx&&bx.classList.contains('folded')){const h=bx.querySelector('.mod-h');if(h)h.click();}if(typeof loadStl3d==='function')loadStl3d(x);if(bx)bx.scrollIntoView({behavior:'smooth',block:'start'});};row.append(b3);}row.append(dl,del);item.append(nm,row);box.append(item);
  });
}
function setAv(m,t){const e=$('av');e.className='av '+m;$('avs').textContent=t;}
function speak(t){
  t=String(t||'').replace(/```[\s\(\S\)]*?```/g,' ').split(/\r?\n/)[0].replace(/[*_#`~>|]+/g,' ').replace(/\s+/g,' ').trim();if(t.length>180){const _c=t.slice(0,180),_i=Math.max(_c.lastIndexOf('.'),_c.lastIndexOf('!'),_c.lastIndexOf('?'));t=_i>=35?_c.slice(0,_i+1):_c.slice(0,_c.lastIndexOf(' ')>35?_c.lastIndexOf(' '):180);}if(!t)return;if(!$('tts').checked||!window.speechSynthesis||!t)return;
speechSynthesis.cancel();const u=new SpeechSynthesisUtterance(t.slice(0,800));u.lang='ru-RU';
u.onstart=()=>setAv('speak','Говорит...');u.onend=()=>setAv('','Готов');
u.onerror=()=>setAv('','Готов');speechSynthesis.speak(u);}
function mic(){const R=window.SpeechRecognition||window.webkitSpeechRecognition;
if(!R){alert('В этом браузере нет голосового ввода');return;}
const r=new R();r.lang='ru-RU';setAv('think','Слушаю...');
r.onresult=e=>{$('cp').value=e.results[0][0].transcript;setAv('','Готов');};
r.onerror=()=>setAv('','Готов');r.start();}
st();setInterval(st,1000);
let curAudio=null;
async function speak(t){if(($('tts')&&!$('tts').checked)||!t)return;
if(curAudio){curAudio.pause();curAudio=null;}
if(typeof setAv==='function')setAv('think','Синтез речи...');
const d=await post('/api/tts',{text:t.slice(0,800),voice:$('voice')?$('voice').value:''});
if(!d.file){if(typeof setAv==='function')setAv('','Ошибка TTS');return;}
curAudio=new Audio('/files/'+d.file+'?t='+Date.now());
curAudio.onplay=()=>{if(typeof setAv==='function')setAv('speak','Говорит...');};
curAudio.onended=()=>{if(typeof setAv==='function')setAv('','Готов');};
curAudio.play().catch(()=>{if(typeof setAv==='function')setAv('','Нажмите для звука');});}
let lastGal='';
async function loadGal(){
  const d=await (await fetch('/api/files')).json();
  const imgs=(d.files||[]).filter(x=>/\.(png|jpg|jpeg|webp)$/i.test(x)&&x!=='avatar.png').reverse();
  const key=imgs.join('|');
  if(key===lastGal)return;
  lastGal=key;
  const box=$('gal');if(!box)return;
  box.innerHTML='';
  imgs.forEach(x=>{
    const w=document.createElement('div');
    w.style.cssText='margin-top:8px;padding-top:8px;border-top:1px solid #2d3748';
    const t=document.createElement('div');
    t.style.cssText='font-size:12px;color:#9aa5b4';t.textContent=x;
    const im=document.createElement('img');
    im.src='/files/'+encodeURIComponent(x)+'?t='+Date.now();
    const row=document.createElement('div');row.className='row';
    const b1=document.createElement('button');b1.textContent='В аватар';b1.onclick=()=>useAv(x);
    const dl=document.createElement('a');dl.textContent='Скачать';
    dl.href='/files/'+encodeURIComponent(x)+'?dl=1';dl.download=x;
    dl.style.cssText='display:flex;align-items:center;justify-content:center;padding:8px;border-radius:8px;border:1px solid #2d3748;background:#243044;color:#edf2f7;text-decoration:none;font-size:13px';
    const b2=document.createElement('button');b2.textContent='Удалить';b2.onclick=()=>armBtn(b2,'ТОЧНО?',()=>delImg(x));const bref=document.createElement('button');bref.textContent='В РЕФ';bref.onclick=()=>useAsRef(x);const bcmp=document.createElement('button');bcmp.textContent='ДО/ПОСЛЕ';bcmp.onclick=()=>showCmp(x);
    row.append(b1,dl,b2);w.append(t,im,row);box.append(w);
  });
}
async function useAv(n){await post('/api/avatar/set',{name:n});document.querySelectorAll('img[alt="avatar"]').forEach(i=>i.src='/files/avatar.png?t='+Date.now());}
async function delImg(n){await post('/api/files/delete',{name:n});lastGal='';loadGal();}
setInterval(loadGal,2000);loadGal();

let stlTris=[],stlYaw=0.65,stlPitch=0.45,stlScale=1,stlDrag=null;
function parseBinStl(buf){
  const dv=new DataView(buf);
  if(buf.byteLength<84)return [];
  const n=dv.getUint32(80,true);
  const maxN=Math.min(n,Math.floor((buf.byteLength-84)/50),18000);
  const out=[];
  let off=84,mnx=1e9,mny=1e9,mnz=1e9,mxx=-1e9,mxy=-1e9,mxz=-1e9;
  for(let i=0;i<maxN;i++){
    const nx=dv.getFloat32(off,true),ny=dv.getFloat32(off+4,true),nz=dv.getFloat32(off+8,true);
    const v=[];
    for(let k=0;k<3;k++){
      const o=off+12+k*12;
      const x=dv.getFloat32(o,true),y=dv.getFloat32(o+4,true),z=dv.getFloat32(o+8,true);
      if(x<mnx)mnx=x;if(x>mxx)mxx=x;
      if(y<mny)mny=y;if(y>mxy)mxy=y;
      if(z<mnz)mnz=z;if(z>mxz)mxz=z;
      v.push([x,y,z]);
    }
    out.push({n:[nx,ny,nz],v});
    off+=50;
  }
  const cx=(mnx+mxx)/2,cy=(mny+mxy)/2,cz=(mnz+mxz)/2;
  const span=Math.max(mxx-mnx,mxy-mny,mxz-mnz,1e-4);
  for(const t of out){
    for(const p of t.v){p[0]=(p[0]-cx)/span;p[1]=(p[1]-cy)/span;p[2]=(p[2]-cz)/span;}
  }
  return out;
}
function rotPt(p,cy,sy,cp,sp){
  const x1=p[0]*cy-p[1]*sy,y1=p[0]*sy+p[1]*cy,z1=p[2];
  return [x1,y1*cp-z1*sp,y1*sp+z1*cp];
}
function drawStl(){
  const cv=$('stl3d');if(!cv||!stlTris.length)return;
  const ctx=cv.getContext('2d'),w=cv.width,h=cv.height;
  ctx.fillStyle='#090b0c';ctx.fillRect(0,0,w,h);
  const cy=Math.cos(stlYaw),sy=Math.sin(stlYaw),cp=Math.cos(stlPitch),sp=Math.sin(stlPitch);
  const s=Math.min(w,h)*0.78*stlScale;
  const proj=[];
  for(const t of stlTris){
    const a=rotPt(t.v[0],cy,sy,cp,sp),b=rotPt(t.v[1],cy,sy,cp,sp),c=rotPt(t.v[2],cy,sy,cp,sp);
    const rn=rotPt(t.n,cy,sy,cp,sp);
    const depth=(a[1]+b[1]+c[1])/3;
    const shade=Math.max(0.18,Math.min(1,0.35+0.65*Math.abs(rn[2]*0.7+rn[0]*0.4-rn[1]*0.3)));
    proj.push({a,b,c,depth,shade});
  }
  proj.sort((u,v)=>v.depth-u.depth);
  ctx.lineWidth=0.6;
  for(const q of proj){
    const g=Math.round(135*q.shade+40),bl=Math.round(125*q.shade+35),r=Math.round(32*q.shade+14);
    ctx.fillStyle=`rgb(${r},${g},${bl})`;
    ctx.strokeStyle='rgba(217,154,38,0.28)';
    ctx.beginPath();
    ctx.moveTo(w/2+q.a[0]*s,h/2-q.a[2]*s);
    ctx.lineTo(w/2+q.b[0]*s,h/2-q.b[2]*s);
    ctx.lineTo(w/2+q.c[0]*s,h/2-q.c[2]*s);
    ctx.closePath();ctx.fill();ctx.stroke();
  }
  const ox=34,oy=h-30,al=22;
  ctx.lineWidth=1.6;ctx.font='10px monospace';
  [[[1,0,0],'#f87171','X'],[[0,1,0],'#c4e86b','Y'],[[0,0,1],'#38d9c0','Z']].forEach(([v,col,lb])=>{
    const rv=rotPt(v,cy,sy,cp,sp);
    const ex=ox+rv[0]*al,ey=oy-rv[2]*al;
    ctx.strokeStyle=col;ctx.fillStyle=col;
    ctx.beginPath();ctx.moveTo(ox,oy);ctx.lineTo(ex,ey);ctx.stroke();
    ctx.fillText(lb,ex+3,ey+3);
  });
}
function stlZoom(f){stlScale=Math.max(0.35,Math.min(4.5,stlScale*f));drawStl();}
function stlReset(){stlYaw=0.65;stlPitch=0.45;stlScale=1;drawStl();}
async function loadStl3d(fn){
  if(!fn||!/\.stl$/i.test(fn))return;
  const r=await fetch('/files/'+encodeURIComponent(fn)+'?t='+Date.now());
  if(!r.ok)return;
  stlTris=parseBinStl(await r.arrayBuffer());
  if(stlTris.length){$('stlbox').style.display='block';stlReset();const bm=$('bmeta');if(bm&&!bm.querySelector('.trcnt')){const d=document.createElement('div');d.className='trcnt';d.textContent='Треугольников STL: '+stlTris.length;bm.appendChild(d);}}
}
async function refreshPipes(){
  const d=await (await fetch('/api/pipes')).json();
  const sel=$('plist');if(!sel)return;
  const cur=sel.value;
  sel.innerHTML='<option value="">ШАБЛОНЫ .PIPE ('+(d.pipes||[]).length+')</option>'+(d.pipes||[]).map(x=>`<option value="${x}">${x}</option>`).join('');
  if(cur)sel.value=cur;
}
async function loadPipe(nm){
  if(!nm)return;
  const d=await (await fetch('/api/pipe?name='+encodeURIComponent(nm))).json();
  if(d.code!==undefined){$('bc').value=d.code;if($('bn'))$('bn').value=d.name||nm.replace(/\.pipe$/,'');}
}
refreshPipes();

function sendToBob(){
  const raw=($('co')?$('co').textContent:'').trim();
  if(!raw)return;
  const m=raw.match(/```(?:pipe|bob|python|txt)?\s*\n([\s\(\S\)]*?)```/i);
  const code=(m?m[1]:raw).trim();
  if($('bc'))$('bc').value=code;
  const nmM=code.match(/^\s*([A-Za-z][A-Za-z0-9_]{1,31})\s*=/m);
  if(nmM&&nmM[1].toLowerCase()!=='part'&&$('bn'))$('bn').value=nmM[1].toLowerCase();
  const bx=$('bc')&&$('bc').closest('.box');
  if(bx&&bx.classList.contains('folded')){
    const h=bx.querySelector('.mod-h');
    if(h)h.click();
  }
  if(bx)bx.scrollIntoView({behavior:'smooth',block:'start'});
  const runBtn=bx&&Array.from(bx.querySelectorAll('button')).find(b=>/СОБРАТЬ/i.test(b.textContent));
  if(runBtn)runBtn.click();
}
if(!document.getElementById('deckUiExt')){const _sc=document.createElement('script');_sc.id='deckUiExt';_sc.src='/static/deck-ui.js?v='+Date.now();document.head.appendChild(_sc);}
async function makeBackup(){const b=$('bkpbtn');if(b)b.textContent='СОХРАНЕНИЕ...';const d=await post('/api/backup',{});if(b)b.textContent=d.ok?`БЭКАП ОК (${d.kb} КБ)`:'ОШИБКА БЭКАПА';}
function foldAll(f){
  const saved={};
  document.querySelectorAll('.box').forEach((box,i)=>{
    if(!box.querySelector('.mod-h'))return;
    box.classList.toggle('folded',f);
    const r=box.querySelector('.mod-s');
    if(r)r.textContent=f?'[ + ]':'[ - ]';
    saved['m'+i]=f;
  });
  try{localStorage.setItem('deckFold',JSON.stringify(saved));}catch(e){}
}
function replayTts(){
  if(typeof curAudio!=='undefined'&&curAudio){curAudio.pause();curAudio=null;}
  const a=new Audio('/files/tts.wav?t='+Date.now());
  if(typeof curAudio!=='undefined')curAudio=a;
  a.onplay=()=>{if(typeof setAv==='function')setAv('speak','Говорит...');};
  a.onended=()=>{if(typeof setAv==='function')setAv('','Готов');};
  a.onerror=()=>{if(typeof setAv==='function')setAv('','Нет tts.wav');};
  a.play().catch(()=>{if(typeof setAv==='function')setAv('','Нажмите для звука');});
}
function setSdPre(sz,st,cfg){
  const box=$('sdm')&&$('sdm').closest('.box');
  if(!box)return;
  const ins=Array.from(box.querySelectorAll('input')).filter(i=>i.type==='number'||/^\d+(?:\.\d+)?$/.test(i.value.trim()));
  if(ins[0])ins[0].value=String(sz);
  if(ins[1])ins[1].value=String(st);
  if(ins[2])ins[2].value=String(cfg);
}
function promptFromChat(){
  const raw=($('co')?$('co').textContent:'').trim();
  if(!raw)return;
  const m=raw.match(/```(?:txt|text|prompt)?\s*\n([\s\(\S\)]*?)```/i);
  const txt=(m?m[1]:raw).replace(/\s+/g,' ').trim();
  const box=$('sdm')&&$('sdm').closest('.box');
  if(!box)return;
  const target=box.querySelector('textarea')||Array.from(box.querySelectorAll('input')).find(i=>/промпт|prompt/i.test(i.placeholder||''));
  if(target)target.value=txt;
}
function stlView(y,p){stlYaw=y;stlPitch=p;drawStl();}
let fExt='all';
function setFExt(e){fExt=e;files();}
function fmtSz(b){if(b==null)return '';return b<1048576?(b/1024).toFixed(1)+' КБ':(b/1048576).toFixed(2)+' МБ';}
const DECK_THEMES={
  amber:{'--bg':'#0b0d0e','--panel':'#131618','--well':'#090b0c','--amber':'#d99a26','--amber-dim':'#5c4316','--cyan':'#38d9c0','--lime':'#c4e86b','--text':'#e6e2d3','--muted':'#8a8576'},
  cyan:{'--bg':'#080d10','--panel':'#0f181d','--well':'#060a0d','--amber':'#38d9c0','--amber-dim':'#18574f','--cyan':'#7dd3fc','--lime':'#34d399','--text':'#e2f1f8','--muted':'#7b99a8'},
  red:{'--bg':'#100909','--panel':'#1a1010','--well':'#0b0606','--amber':'#e05a47','--amber-dim':'#5e231b','--cyan':'#f59e0b','--lime':'#fb7185','--text':'#f5e6e4','--muted':'#9e7b77'},
  lime:{'--bg':'#0a0e09','--panel':'#121910','--well':'#070a06','--amber':'#9be15d','--amber-dim':'#3b5922','--cyan':'#38d9c0','--lime':'#d9f99d','--text':'#e6f2de','--muted':'#7d9470'},
  violet:{'--bg':'#0c0912','--panel':'#161121','--well':'#08060d','--amber':'#c084fc','--amber-dim':'#4f2d73','--cyan':'#22d3ee','--lime':'#f472b6','--text':'#efe6f8','--muted':'#917da6'},
  ice:{'--bg':'#090d12','--panel':'#111822','--well':'#06090e','--amber':'#93c5fd','--amber-dim':'#2d4a6e','--cyan':'#e2e8f0','--lime':'#67e8f9','--text':'#e8f0fa','--muted':'#7d91ab'},
  major:{'--bg':'#060906','--panel':'#0b120a','--well':'#040704','--amber':'#7cff2b','--amber-dim':'#295712','--cyan':'#9eff5e','--lime':'#b8ff8a','--text':'#e6ffe0','--muted':'#6fa360'},
  fui:{'--bg':'#050505','--panel':'#0e0e0e','--well':'#030303','--amber':'#f0f0f0','--amber-dim':'#4a4a4a','--cyan':'#d4d4d4','--lime':'#ffffff','--text':'#f5f5f5','--muted':'#8a8a8a'},
  paper:{'--bg':'#e9ebe7','--panel':'#ffffff','--well':'#f4f5f2','--amber':'#141618','--amber-dim':'#9aa0a6','--cyan':'#1f2937','--lime':'#111315','--text':'#111315','--muted':'#525860'}
};
function setDeckTheme(name){
  const t=DECK_THEMES[name]||DECK_THEMES.amber;
  const r=document.documentElement.style;
  Object.entries(t).forEach(([k,v])=>r.setProperty(k,v));
  try{localStorage.setItem('deckTheme',name);}catch(e){}
}
try{const st=localStorage.getItem('deckTheme');if(st)setDeckTheme(st);}catch(e){}
async function savePipe(){
  const nm=($('bn')&&$('bn').value.trim())||'part';
  const code=$('bc')?$('bc').value:'';
  const b=$('spbtn');
  const d=await post('/api/pipe/save',{name:nm,code});
  if(b)b.textContent=d.ok?`СОХРАНЕНО: ${d.file}`:'ОШИБКА СОХРАНЕНИЯ';
  if(d.ok&&typeof refreshPipes==='function')refreshPipes();
}
function panicStop(){
  const b=$('panicbtn');
  armBtn(b,'ТОЧНО?',async()=>{if(b)b.textContent='СБРОС...';
  if(typeof curAudio!=='undefined'&&curAudio){curAudio.pause();curAudio=null;}
  const d=await post('/api/panic',{});
  if(b)b.textContent=d.mem?`СТОП ВСЁ (${d.mem.avail} ГБ)`:'СТОП ВСЁ';
  });
}
function snapZ0(){
  const ta=$('bc');if(!ta)return;
  const v=ta.value.trimEnd();
  if(!v||/align_z0\s*\(\s*0\s*\)\s*$/.test(v))return;
  ta.value=v+'\n  | align_z0(0)\n';
}
const _armMap=new WeakMap();
function armBtn(el,label,fn){
  if(!el)return fn();
  const st=_armMap.get(el);
  if(st){clearTimeout(st.t);_armMap.delete(el);el.textContent=st.old;return fn();}
  const old=el.textContent;
  el.textContent=label||'ТОЧНО?';
  const t=setTimeout(()=>{_armMap.delete(el);el.textContent=old;},3000);
  _armMap.set(el,{old,t});
}
function setUiSkin(name){
  const v=['deck','scan','corp','crt','major','fui','paper'].includes(name)?name:'deck';
  if(['major','fui','paper'].includes(v)&&typeof setDeckTheme==='function')setDeckTheme(v);
  document.body.setAttribute('data-ui',v);
  if(typeof applyUiLayout==='function')applyUiLayout(v);
  try{localStorage.setItem('deckUi',v);}catch(e){}
}
window.addEventListener('DOMContentLoaded',()=>{try{setUiSkin(localStorage.getItem('deckUi')||'deck');}catch(e){}});try{setUiSkin(localStorage.getItem('deckUi')||'deck');}catch(e){}
const UI_ICONS={
  deck:['◈','▸','⬡','▣','▤','⚙'],
  scan:['◎','⟡','⟁','◈','⊞','⚙'],
  corp:['▪','▸','◆','◧','☰','▪'],
  crt:['$_','>_','[]','##','::','**'],
  major:['>','◎','⊞','◈','≡','*'],
  fui:['//','::','⬡','◫','≡','::'],
  paper:['■','▸','◆','□','≡','▪']
};
function applyUiLayout(v){
  const set=UI_ICONS[v]||UI_ICONS.deck;
  document.querySelectorAll('.box').forEach(box=>{
    const h=box.querySelector('.mod-h>span:first-child');
    if(!h)return;
    const m=h.textContent.match(/\[0([1-6])/);
    if(!m)return;
    const idx=Number(m[1]);
    box.setAttribute('data-slot',String(idx));
    let ic=h.querySelector('.mod-ico');
    if(!ic){ic=document.createElement('span');ic.className='mod-ico';h.prepend(ic);}
    ic.textContent=set[idx-1]||'▸';
  });
}
window._sdUseRef=false;
async function uploadSdRef(inp){
  const f=inp.files&&inp.files[0];if(!f)return;
  $('refstat').textContent='Загрузка...';
  const img=new Image();
  const url=URL.createObjectURL(f);
  img.onload=async()=>{
    const cv=document.createElement('canvas');
    const sz=512;cv.width=sz;cv.height=sz;
    const ctx=cv.getContext('2d');
    const k=Math.max(sz/img.width,sz/img.height);
    const w=img.width*k,h=img.height*k;
    ctx.drawImage(img,(sz-w)/2,(sz-h)/2,w,h);
    URL.revokeObjectURL(url);
    const data=cv.toDataURL('image/png');
    const d=await post('/api/sd/upload',{data});
    if(d.ok){
      window._sdUseRef=true;
      $('refprev').src='/files/ref_init.png?t='+Date.now();
      $('refprev').style.display='block';
      $('refstat').textContent='Режим: img2img (ref_init.png, 512×512 PNG)';
    }else{$('refstat').textContent='Ошибка загрузки';}
  };
  img.src=url;
}
async function clearSdRef(){
  window._sdUseRef=false;
  if($('sdfile'))$('sdfile').value='';
  if($('refprev'))$('refprev').style.display='none';
  if($('refstat'))$('refstat').textContent='Режим: с нуля (txt2img)';if($('cmpbox'))$('cmpbox').style.display='none';
  await post('/api/sd/clear_ref',{});
}
const _origFetch=window.fetch;
window.fetch=function(u,o){
  if(typeof u==='string'&&u.includes('/api/draw')&&o&&typeof o.body==='string'){
    try{
      const b=JSON.parse(o.body);
      b.use_ref=!!window._sdUseRef;
      b.strength=$('sdstr')?parseFloat($('sdstr').value):0.65;
      o=Object.assign({},o,{body:JSON.stringify(b)});
    }catch(e){}
  }
  return _origFetch.call(this,u,o);
};
function moveCmp(v){
  if($('cmpval'))$('cmpval').textContent=v;
  if($('cmpclip'))$('cmpclip').style.width=v+'%';
  const box=$('cmpbox')&&$('cmpbox').firstElementChild;
  if(box&&$('cmpafter'))$('cmpafter').style.width=box.clientWidth+'px';
}
function showCmp(afterName){
  if(!afterName||afterName==='ref_init.png'||afterName==='avatar.png')return;
  if(!$('cmpbox'))return;
  const ts=Date.now();
  $('cmpbefore').src='/files/ref_init.png?t='+ts;
  $('cmpafter').src='/files/'+encodeURIComponent(afterName)+'?t='+ts;
  $('cmpbox').style.display='block';
  moveCmp($('cmpslider')?$('cmpslider').value:50);
}
async function useAsRef(nm){
  const d=await post('/api/sd/set_ref',{name:nm});
  if(!d.ok)return;
  window._sdUseRef=true;
  const ts=Date.now();
  if($('refprev')){$('refprev').src='/files/ref_init.png?t='+ts;$('refprev').style.display='block';}
  if($('refstat'))$('refstat').textContent='Режим: img2img (из '+nm+')';
  if(typeof lastGal!=='undefined'){lastGal='';if(typeof loadGal==='function')loadGal();}
}
async function cleanPreviews(){
  const d=await post('/api/files/cleanup',{});
  const b=$('clnbtn');
  if(b)b.textContent=d.ok?`УДАЛЕНО: ${d.count}`:'ОШИБКА';
  window._sdUseRef=false;
  if($('refprev'))$('refprev').style.display='none';
  if($('cmpbox'))$('cmpbox').style.display='none';
  if(typeof lastGal!=='undefined'){lastGal='';if(typeof loadGal==='function')loadGal();}
  if(typeof files==='function')files();
}
function applyTolStep(delta){
  const ta=$('bc');if(!ta||!ta.value.trim())return;
  const re=/^(\s*(?:inner_r|bore_r|hole_r)\s*=\s*)(\d+(?:\.\d+)?)/gm;
  let changed=false;
  const next=ta.value.replace(re,(_,pre,num)=>{
    changed=true;
    return pre+(parseFloat(num)+delta).toFixed(2);
  });
  if(!changed)return;
  ta.value=next;
  ta.dispatchEvent(new Event('input'));
  if($('bn')&&!/_tol$/.test($('bn').value.trim())){
    $('bn').value=($('bn').value.trim()||'part')+'_tol';
  }
}
function downloadPipe(){
  const ta=$('bc');if(!ta||!ta.value.trim())return;
  const nm=(($('bn')&&$('bn').value.trim())||'part').replace(/[^A-Za-z0-9_.-]+/g,'_');
  const blob=new Blob([ta.value],{type:'text/plain;charset=utf-8'});
  const a=document.createElement('a');
  a.href=URL.createObjectURL(blob);
  a.download=nm.endsWith('.pipe')?nm:nm+'.pipe';
  a.click();
  setTimeout(()=>URL.revokeObjectURL(a.href),1500);
}
async function setDeckAvatar(who,save){
  const w=who==='ruslan'?'ruslan':'irina';
  const d=await post('/api/avatar/select',{who:w});
  const ts=Date.now();
  document.querySelectorAll('#av img').forEach(im=>{im.src='/files/avatar.png?t='+ts;});
  if(save!==false){try{localStorage.setItem('deckAvatar',w);}catch(e){}}
  const vs=$('voice');
  if(vs){
    const opt=Array.from(vs.options).find(o=>(o.value+' '+o.textContent).toLowerCase().includes(w));
    if(opt&&vs.value!==opt.value){vs.value=opt.value;try{localStorage.setItem('deckVoice',opt.value);}catch(e){}}
  }
  const st=$('avpickst');
  if(st)st.textContent=d.ok?('Аватар: '+(w==='ruslan'?'МУЖСКОЙ':'ЖЕНСКИЙ')):'Сначала создайте avatar_'+w+'.png';
}




</script>
</body></html>"""

class H(BaseHTTPRequestHandler):
    def log_message(self, *a): return
    def j(self, c, obj):
        b = json.dumps(obj, ensure_ascii=False).encode("utf-8")
        self.send_response(c); self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(b))); self.end_headers(); self.wfile.write(b)
    def body(self):
        n = int(self.headers.get("Content-Length", "0"))
        return json.loads(self.rfile.read(n).decode("utf-8")) if n else {}
    def do_GET(self):
        p = urlparse(self.path).path
        if p == "/api/sd/loras":
            ldir = HOME / "models/lora"
            cfg_p = HOME / ".sd-loras.json"
            saved_map = {}
            if cfg_p.exists():
                try:
                    for it in json.loads(cfg_p.read_text(encoding="utf-8")):
                        if isinstance(it, dict) and it.get("name"):
                            saved_map[it["name"]] = it
                except Exception:
                    pass
            items = []
            if ldir.is_dir():
                for fp in sorted(ldir.glob("*.safetensors")):
                    nm = fp.name
                    sv = saved_map.get(nm, {})
                    is_lcm = nm.startswith("lcm-lora-sdv1-5")
                    items.append({
                        "name": nm,
                        "mb": round(fp.stat().st_size / (1024 * 1024), 1),
                        "enabled": bool(sv.get("enabled", False)),
                        "weight": float(sv.get("weight", 0.7)),
                        "system": is_lcm,
                    })
            return self.j(200, {"loras": items})
        if p == "/api/sd/status":
            sf = HOME / ".sd-status.json"
            mf = HOME / ".sd-model"
            saved = mf.read_text(encoding="utf-8").strip() if mf.exists() else "sd_turbo.safetensors"
            data = {"running": False, "model": saved, "stage": "IDLE", "cur": 0, "total": 0, "elapsed": 0, "eta": None, "speed": ""}
            if sf.exists():
                try:
                    loaded = json.loads(sf.read_text(encoding="utf-8"))
                    if isinstance(loaded, dict):
                        data.update(loaded)
                except Exception:
                    pass
            data["selected"] = saved
            return self.j(200, data)
        if p == "/api/web/view":
            import re as _re, urllib.parse as _up, urllib.request as _ur
            qs = _up.parse_qs(_up.urlparse(self.path).query)
            u = (qs.get("url") or [""])[0].strip()
            if not u: return self.j(400, {"error": "empty url"})
            if not u.startswith(("http://", "https://")): u = "https://" + u
            try:
                req = _ur.Request(u, headers={"User-Agent": "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36"})
                with _ur.urlopen(req, timeout=20) as resp:
                    final_u = resp.geturl()
                    ct = resp.headers.get("Content-Type", "text/html; charset=utf-8")
                    raw = resp.read(1500000)
                is_raw = (qs.get("raw") or ["0"])[0] == "1"
                if "html" in ct.lower():
                    txt = raw.decode("utf-8", "replace")
                    txt = _re.sub(r"<meta[^>]+http-equiv=[\"\']Content-Security-Policy[\"\'][^>]*>", "", txt, flags=_re.I)
                    style_blk = "" if is_raw else "<style>html,body,main,article,section,header,footer,nav,div,table,tr,td,th,form,ul,li{{background:#0d1014!important;color:#d8dee9!important;border-color:#2a3340!important;box-shadow:none!important}}a,a *{{color:#f5b041!important}}input,select,textarea,button{{background:#151a21!important;color:#e5e9f0!important;border:1px solid #38bdf8!important;border-radius:2px!important}}img,video,svg{{filter:brightness(.86) contrast(1.06)}}pre,code{{background:#12171e!important;color:#7dd3fc!important}}</style>"
                    hook = f"<base href=\"{final_u}\">{style_blk}<script>(function(){{const EX=/\\.(safetensors|gguf|ckpt|pt|bin|onnx|zip|tar\\.gz|tgz|7z|stl|pipe|pdf)(\\?|$)|\\/resolve\\//i;document.addEventListener('click',e=>{{const a=e.target.closest('a[href]');if(!a)return;const h=a.href;if(!/^https?:/i.test(h))return;e.preventDefault();if(EX.test(h))parent.postMessage({{type:'deckDl',url:h}}, '*');else parent.postMessage({{type:'deckNav',url:h}}, '*');}},true);document.addEventListener('submit',e=>{{const f=e.target;const act=f.action||location.href;const ps=new URLSearchParams(new FormData(f)).toString();const nu=act+(act.includes('?')?'&':'?')+ps;e.preventDefault();parent.postMessage({{type:'deckNav',url:nu}}, '*');}},true);}})();</script>"
                    txt = _re.sub(r"(<head[^>]*>)", r"\1" + hook, txt, count=1, flags=_re.I) if _re.search(r"<head[^>]*>", txt, _re.I) else hook + txt
                    raw = txt.encode("utf-8")
                    ct = "text/html; charset=utf-8"
                self.send_response(200)
                self.send_header("Content-Type", ct)
                self.send_header("Content-Length", str(len(raw)))
                self.end_headers()
                self.wfile.write(raw)
                return
            except Exception as ex:
                msg = f"<pre style=color:#f87171;background:#111;padding:12px>Ошибка загрузки: {ex}</pre>".encode("utf-8")
                self.send_response(502)
                self.send_header("Content-Type", "text/html; charset=utf-8")
                self.send_header("Content-Length", str(len(msg)))
                self.end_headers()
                self.wfile.write(msg)
                return
        if p == "/api/web/fetch":
            import html as _ht, re as _re, urllib.parse as _up, urllib.request as _ur
            qs = _up.parse_qs(_up.urlparse(self.path).query)
            u = (qs.get("url") or [""])[0].strip()
            if not u: return self.j(400, {"error": "empty url"})
            if not u.startswith(("http://", "https://")): u = "https://" + u
            try:
                req = _ur.Request(u, headers={"User-Agent": "Mozilla/5.0 AI-Deck/1.0"})
                raw = _ur.urlopen(req, timeout=20).read(600000).decode("utf-8", "replace")
                tm = _re.search(r"<title[^>]*>(.*?)</title>", raw, _re.I | _re.S)
                title = _ht.unescape(_re.sub(r"\s+", " ", tm.group(1))).strip()[:90] if tm else u
                exts = (".safetensors", ".gguf", ".ckpt", ".pt", ".bin", ".onnx", ".zip", ".tar.gz", ".tgz", ".7z", ".json", ".yaml", ".png", ".jpg", ".webp", ".stl", ".pipe", ".pdf")
                files, links, seen = [], [], set()
                for m in _re.finditer(r"<a[^>]+href=[\"\']([^\"\'#]+)[\"\'][^>]*>(.*?)</a>", raw, _re.I | _re.S):
                    href = _up.urljoin(u, _ht.unescape(m.group(1).strip()))
                    if not href.startswith(("http://", "https://")) or href in seen: continue
                    seen.add(href)
                    lbl = _ht.unescape(_re.sub(r"<[^>]+>|\s+", " ", m.group(2))).strip()[:70] or Path(_up.urlparse(href).path).name or href
                    lp = _up.urlparse(href).path.lower()
                    if lp.endswith(exts) or "/resolve/" in lp or "download" in lp:
                        cat = "llm" if lp.endswith(".gguf") else ("tts" if lp.endswith(".onnx") else ("lora" if "lora" in lp and lp.endswith(".safetensors") else ("sd" if lp.endswith((".safetensors", ".ckpt")) else "ai-out")))
                        files.append({"url": href, "name": lbl, "cat": cat})
                    else:
                        links.append({"url": href, "name": lbl})
                return self.j(200, {"url": u, "title": title, "files": files[:30], "links": links[:25]})
            except Exception as ex:
                return self.j(502, {"error": str(ex)})
        if p == "/api/sys/file":
            import mimetypes as _mt, urllib.parse as _up
            qs = _up.parse_qs(_up.urlparse(self.path).query)
            nm = Path((qs.get("name") or [""])[0]).name
            fp = HOME / "storage/downloads/ai-out" / nm
            if not nm or not fp.is_file(): return self.j(404, {"error": "missing"})
            data = fp.read_bytes()
            ct = _mt.guess_type(nm)[0] or "application/octet-stream"
            self.send_response(200)
            self.send_header("Content-Type", ct)
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)
            return
        if p == "/static/deck-ui.js":
            jsf = HOME / "static/deck-ui.js"
            data = jsf.read_bytes() if jsf.is_file() else b""
            self.send_response(200)
            self.send_header("Content-Type", "application/javascript; charset=utf-8")
            self.send_header("Cache-Control", "no-store")
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)
            return
        if p == "/api/sys/storage":
            import shutil as _sh
            du = _sh.disk_usage(str(HOME))
            cats, tot = {}, 0
            for sub in ("llm", "sd", "lora", "tts", "ai-out"):
                d = (HOME / "storage/downloads/ai-out") if sub == "ai-out" else (HOME / "models" / sub)
                arr = []
                if d.is_dir():
                    for f in sorted(d.iterdir()):
                        if f.is_file():
                            sz = f.stat().st_size; tot += sz
                            arr.append({"name": f.name, "mb": round(sz / 1048576, 1)})
                cats[sub] = arr
            rf = 0.0
            for ln in Path("/proc/meminfo").read_text("utf-8").splitlines():
                if ln.startswith("MemAvailable:"): rf = round(int(ln.split()[1]) / 1048576, 2); break
            _bt, _bp = None, None
            try:
                _ps = Path("/sys/class/power_supply/battery")
                if (_ps / "temp").exists(): _bt = round(int((_ps / "temp").read_text().strip()) / 10.0, 1)
                if (_ps / "capacity").exists(): _bp = int((_ps / "capacity").read_text().strip())
            except Exception:
                pass
            if _bt is None:
                try:
                    import subprocess as _sp
                    _bj = json.loads(_sp.check_output(["termux-battery-status"], timeout=2).decode())
                    _bt = round(float(_bj["temperature"]), 1) if "temperature" in _bj else None
                    _bp = int(_bj["percentage"]) if "percentage" in _bj else _bp
                except Exception:
                    pass
            return self.j(200, {"df": round(du.free / 1073741824, 2), "dt": round(du.total / 1073741824, 2), "rf": rf, "bt": _bt, "bp": _bp, "mg": round(tot / 1073741824, 2), "cats": cats})
        if p == "/api/llm/status":
            try:
                out = subprocess.check_output(["pgrep", "-af", "llama-server|online-proxy.py"], text=True, stderr=subprocess.DEVNULL)
            except Exception:
                out = ""
            saved = MODEL_FILE.read_text(encoding="utf-8").strip() if MODEL_FILE.exists() else ""
            probe = out + " " + saved
            if not out.strip():
                mode = "OFF"
            elif "ONLINE-CODE" in probe: mode = "ON-CODE"
            elif "ONLINE" in probe or "online-proxy.py" in probe: mode = "ONLINE"
            elif "1.7B" in probe:
                mode = "1.7B"
            elif "Coder-3B" in probe:
                mode = "CODER"
            elif "4B" in probe:
                mode = "4B"
            else:
                mode = "RUN"
            return self.j(200, {"active": mode, "model": saved})
        if p == "/":
            b = HTML.encode("utf-8")
            self.send_response(200); self.send_header("Content-Type", "text/html; charset=utf-8")
            self.send_header("Content-Length", str(len(b))); self.end_headers(); self.wfile.write(b); return
        if p == "/api/status":
            with Q_LOCK:
                cur_info = None
                if Q_CUR:
                    el = max(0, int(time.time() - Q_CUR["t0"]))
                    st_name = "CLIP промпт" if el < 8 else ("Сэмплинг" if el < 8 + 26 * Q_CUR["steps"] else "VAE декод")
                    cur_info = {"file": Q_CUR["file"], "sec": el, "est": Q_CUR["est"], "stage": st_name}
                q = {"pending": [x["fname"] for x in DRAW_Q], "done": list(Q_DONE), "cur": cur_info}
            with LOCK: job = ACTIVE["label"]
            return self.j(200, {"pid": read_pid(), "sel": sel_llm(), "llms": list_llms(), "sds": list_sd(), "mem": mem_info(), "temp": temp_c(), "disk": round(shutil.disk_usage(HOME).free / (1024 ** 3), 1), "job": job, "q": q, "prog": llm_progress(), "bprog": ({"name": BOB_CUR["name"], "stage": BOB_CUR["stage"], "sec": round(time.time() - BOB_CUR["t0"], 1), "est": BOB_CUR["est"]} if BOB_CUR else None)})
        if p == "/manifest.json":
            return self.j(200, {
                "name": "AI-Deck",
                "short_name": "AI-Deck",
                "id": "/?deck=1798019038", "start_url": "/",
                "display": "standalone",
                "background_color": "#0b0d0e",
                "theme_color": "#d99a26",
                "icons": [{"src": "/files/icon_512.png?v=1798019038", "sizes": "512x512", "type": "image/png", "purpose": "any"}],
            })
        if p == "/api/pipes":
            return self.j(200, {"pipes": sorted(x.name for x in WORK_DIR.glob("*.pipe") if x.is_file())})
        if p == "/api/pipe":
            nm = os.path.basename(unquote(urlparse(self.path).query.replace("name=", "")))
            fp = (WORK_DIR / nm).resolve()
            if nm.endswith(".pipe") and fp.parent == WORK_DIR.resolve() and fp.is_file():
                return self.j(200, {"name": nm[:-5], "code": fp.read_text("utf-8", errors="replace")})
            return self.j(404, {"error": "not found"})
            if not alive:
                mode = "OFF"
            elif "1.7B" in name:
                mode = "1.7B"
            elif "Coder-3B" in name:
                mode = "CODER"
            elif "4B" in name:
                mode = "4B"
            else:
                mode = "RUN"
            return self.j(200, {"active": mode, "model": name})
        if p == "/api/files":
            return self.j(200, {"files": sorted(x.name for x in OUT_DIR.iterdir() if x.is_file() and not x.name.endswith(".ttf")), "sizes": {x.name: x.stat().st_size for x in OUT_DIR.iterdir() if x.is_file() and not x.name.endswith(".ttf")}})
        if p.startswith("/files/"):
            fp = (OUT_DIR / os.path.basename(unquote(p[7:]))).resolve()
            if fp.parent == OUT_DIR.resolve() and fp.is_file():
                b = fp.read_bytes()
                self.send_response(200); self.send_header("Content-Type", mimetypes.guess_type(fp.name)[0] or "application/octet-stream")
                if "dl=1" in urlparse(self.path).query:
                    self.send_header("Content-Disposition", f'attachment; filename="{fp.name}"')
                self.send_header("Content-Length", str(len(b))); self.end_headers(); self.wfile.write(b); return
        self.j(404, {"error": "not found"})
    def do_POST(self):
        global Q_ALIVE, Q_SEQ
        p, d = urlparse(self.path).path, self.body()
        if p == "/api/tts":
            raw_txt = (d.get("text") or "").strip()
            raw_txt = re.sub(r"```[\s\(\S\)]*?```", " Код готов на экране. ", raw_txt)
            raw_txt = re.sub(r"`([^`]+)`", r"\1", raw_txt)
            raw_txt = re.sub(r"[#*_~>]+", " ", raw_txt)
            txt = re.sub(r"\s+", " ", raw_txt).strip()[:800]
            if not txt:
                return self.j(400, {"error": "empty"})
            out_wav = OUT_DIR / "tts.wav"
            vname = os.path.basename((d.get("voice") or "ru_RU-irina-medium.onnx").strip())
            vpath = HOME / "models/tts" / vname
            venv = {**os.environ, "PIPER_MODEL": str(vpath)} if vpath.is_file() else None
            rc, _, err = run_cmd([str(HOME / "bin/say.sh"), txt, str(out_wav)], env=venv, timeout=60, label="piper tts")
            if rc != 0 or not out_wav.exists():
                return self.j(500, {"error": err or "piper error"})
            return self.j(200, {"file": "tts.wav"})
        if p == "/api/files/cleanup":
            removed = []
            for f in list(OUT_DIR.iterdir()):
                if f.is_file() and (f.name.endswith("_preview.png") or f.name == "ref_init.png"):
                    f.unlink()
                    removed.append(f.name)
            return self.j(200, {"ok": True, "count": len(removed)})
        if p == "/api/files/delete":
            nm = os.path.basename((d.get("name") or "").strip())
            fp = (OUT_DIR / nm).resolve()
            if nm and fp.parent == OUT_DIR.resolve() and fp.is_file():
                fp.unlink()
                return self.j(200, {"ok": True})
            return self.j(404, {"error": "not found"})
        if p == "/api/avatar/set":
            nm = os.path.basename((d.get("name") or "").strip())
            fp = (OUT_DIR / nm).resolve()
            if nm and fp.parent == OUT_DIR.resolve() and fp.is_file():
                shutil.copyfile(fp, OUT_DIR / "avatar.png")
                return self.j(200, {"ok": True})
            return self.j(404, {"error": "not found"})
        if p == "/api/sd/loras/save":
            try:
                import urllib.parse as _up
                qs = _up.parse_qs(_up.urlparse(self.path).query)
                raw = (qs.get("cfg") or ["[]"])[0]
                parsed = json.loads(raw)
                clean = []
                for it in parsed if isinstance(parsed, list) else []:
                    nm = pathlib.Path(str(it.get("name") or "")).name
                    if nm.endswith(".safetensors"):
                        w = max(0.05, min(1.5, float(it.get("weight", 0.7))))
                        clean.append({"name": nm, "enabled": bool(it.get("enabled")), "weight": round(w, 2)})
                (HOME / ".sd-loras.json").write_text(json.dumps(clean, ensure_ascii=False), encoding="utf-8")
                return self.j(200, {"ok": True, "count": len(clean)})
            except Exception as exc:
                return self.j(400, {"error": repr(exc)})
        if p == "/api/sd/loras/upload":
            try:
                import urllib.parse as _up, shutil as _sh
                qs = _up.parse_qs(_up.urlparse(self.path).query)
                raw_name = pathlib.Path((qs.get("name") or [""])[0]).name
                if not raw_name:
                    return self.j(400, {"error": "empty name"})
                ldir = HOME / "models/lora"
                ldir.mkdir(parents=True, exist_ok=True)
                dl = HOME / "storage/downloads"
                found = next(dl.rglob(raw_name), None) if dl.exists() else None
                if found and found.is_file():
                    _sh.copy2(found, ldir / raw_name)
                    return self.j(200, {"ok": True, "name": raw_name, "from": str(found)})
                return self.j(404, {"error": f"not in Downloads: {raw_name}"})
            except Exception as exc:
                return self.j(500, {"error": repr(exc)})
        if p == "/api/sd/gif":
            import subprocess as _sp, urllib.parse as _up
            qs = _up.parse_qs(_up.urlparse(self.path).query)
            out_d = HOME / "storage/downloads/ai-out"
            req_n = Path((qs.get("name") or [""])[0]).name
            pngs = sorted([f for f in out_d.glob("*.png") if f.is_file()], key=lambda x: x.stat().st_mtime, reverse=True)
            src_f = (out_d / req_n) if (req_n and (out_d / req_n).is_file()) else (pngs[0] if pngs else None)
            if not src_f: return self.j(404, {"error": "no png"})
            gif_f = out_d / (src_f.stem + ".gif")
            sdm = (HOME / ".sd-model").read_text("utf-8").strip() if (HOME / ".sd-model").exists() else ""
            env = dict(os.environ)
            if sdm and sdm != "online": env["SD_MODEL"] = sdm
            pr = (d.get("prompt") or "").strip() or "anime illustration, subtle motion, dramatic lighting"
            threading.Thread(target=lambda: _sp.run([str(HOME / "bin/gif.sh"), str(src_f), str(gif_f), pr], env=env), daemon=True).start()
            return self.j(200, {"ok": True, "src": src_f.name, "out": gif_f.name})
        if p == "/api/sys/sh":
            import subprocess as _sp
            cmd = (d.get("cmd") or "").strip()
            if not cmd: return self.j(400, {"error": "empty cmd"})
            try:
                r = _sp.run(["bash", "-lc", cmd], cwd=str(HOME), capture_output=True, text=True, timeout=25)
                out = ((r.stdout or "") + (r.stderr or ""))[-16000:]
                return self.j(200, {"rc": r.returncode, "out": out or "(пустой вывод)"})
            except Exception as ex:
                return self.j(200, {"rc": -1, "out": str(ex)})
        if p == "/api/sys/rm":
            import urllib.parse as _up
            qs = _up.parse_qs(_up.urlparse(self.path).query)
            cat = (qs.get("cat") or [""])[0]
            nm = Path((qs.get("name") or [""])[0]).name
            if cat not in ("llm", "sd", "lora", "tts", "ai-out") or not nm:
                return self.j(400, {"error": "bad args"})
            base = (HOME / "storage/downloads/ai-out") if cat == "ai-out" else (HOME / "models" / cat)
            fp = base / nm
            if not fp.is_file(): return self.j(404, {"error": "missing"})
            fp.unlink()
            return self.j(200, {"ok": True, "removed": nm})
        if p == "/api/sd/switch":
            try:
                import urllib.parse as _up
                qs = _up.parse_qs(_up.urlparse(self.path).query)
                mode = (qs.get("mode") or [""])[0].strip().lower() or "turbo"
                smap = {
                    "turbo": "sd_turbo.safetensors",
                    "epic": "epiCRealism-naturalSinVAE.safetensors", "dream": "DreamShaper_8_pruned.safetensors", "anime": "meinamix_meinaV11.safetensors", "book": "Counterfeit-V3.0_fp16.safetensors", "ghost": "GhostMix-V2.0-fp16-BakedVAE.safetensors",
                    "online": "online",
                }
                chosen = smap.get(mode, mode)
                if chosen != "online" and not (SD_DIR / chosen).is_file():
                    return self.j(404, {"error": f"missing: {chosen}"})
                (HOME / ".sd-model").write_text(chosen, encoding="utf-8")
                return self.j(200, {"ok": True, "mode": mode, "model": chosen})
            except Exception as exc:
                return self.j(500, {"error": repr(exc)})
        if p == "/api/llm/switch":
            try:
                import urllib.parse as _up
                qs = _up.parse_qs(_up.urlparse(self.path).query)
                mode = (qs.get("mode") or [""])[0].strip().lower() or "4b"
                mmap = {
                    "1.7b": "Qwen3-1.7B-Q4_K_M.gguf",
                    "fast": "Qwen3-1.7B-Q4_K_M.gguf",
                    "coder": "Qwen2.5-Coder-3B-Instruct-Q4_K_M.gguf",
                    "3d": "Qwen2.5-Coder-3B-Instruct-Q4_K_M.gguf",
                    "4b": "gemma-4-E4B-it-Q4_K_M.gguf",
                    "main": "gemma-4-E4B-it-Q4_K_M.gguf", "online": "ONLINE", "online-code": "ONLINE-CODE",
                }
                if mode not in mmap:
                    return self.j(400, {"error": f"bad mode: {mode}"})
                MODEL_FILE.write_text(mmap[mode], encoding="utf-8")
                subprocess.Popen(
                    ["/data/data/com.termux/files/usr/bin/bash", str(HOME / "bin/llm.sh"), mode],
                    stdout=subprocess.DEVNULL,
                    stderr=subprocess.DEVNULL,
                    start_new_session=True,
                )
                return self.j(200, {"ok": True, "mode": mode, "model": mmap[mode]})
            except Exception as exc:
                return self.j(500, {"error": repr(exc)})
        if p == "/api/backup":
            dst = HOME / "storage/downloads/ai-deck-backup.tar.gz"
            rc, _, err = run_cmd(
                ["tar", "--ignore-failed-read", "-czf", str(dst), "-C", str(HOME),
                 "hub.py", "bin/draw.sh", "bin/say.sh", "bin/bob", "bin/llm.sh", ".sd-model", ".shortcuts/ai-hub.sh", "workspace", ".config/opencode/opencode.json"],
                timeout=30, label="backup"
            )
            if rc != 0 or not dst.exists():
                return self.j(500, {"error": err or "backup error"})
            return self.j(200, {"ok": True, "kb": round(dst.stat().st_size / 1024, 1)})
        if p == "/api/pipe/save":
            nm = re.sub(r"[^A-Za-z0-9_.-]+", "_", os.path.basename((d.get("name") or "part").strip())).removesuffix(".pipe") or "part"
            code = d.get("code") or ""
            if not code.strip():
                return self.j(400, {"error": "empty"})
            fp = (WORK_DIR / f"{nm}.pipe").resolve()
            if fp.parent != WORK_DIR.resolve():
                return self.j(400, {"error": "bad path"})
            fp.write_text(code, "utf-8")
            return self.j(200, {"ok": True, "file": fp.name})
        if p == "/api/panic":
            run_cmd(["pkill", "-9", "-f", "llama-server|sd-cli|qemu-x86_64|opencode"], timeout=10, label="panic")
            with Q_LOCK:
                DRAW_Q.clear()
                Q_CUR = None
            return self.j(200, {"ok": True, "mem": mem_info()})
        if p == "/api/sd/upload":
            b64 = d.get("data") or ""
            if "," in b64:
                b64 = b64.split(",", 1)[1]
            raw = base64.b64decode(b64)
            if not raw or len(raw) > 15 * 1024 * 1024:
                return self.j(400, {"error": "bad image size"})
            dst = OUT_DIR / "ref_init.png"
            dst.write_bytes(raw)
            return self.j(200, {"ok": True, "file": dst.name, "path": str(dst)})
        if p == "/api/sd/set_ref":
            nm = os.path.basename((d.get("name") or "").strip())
            src = (OUT_DIR / nm).resolve()
            if not nm or src.parent != OUT_DIR.resolve() or not src.is_file():
                return self.j(404, {"error": "not found"})
            dst = OUT_DIR / "ref_init.png"
            if src != dst:
                dst.write_bytes(src.read_bytes())
            return self.j(200, {"ok": True, "file": dst.name})
        if p == "/api/sd/clear_ref":
            rf = OUT_DIR / "ref_init.png"
            if rf.exists():
                rf.unlink()
            return self.j(200, {"ok": True})
        if p == "/api/avatar/select":
            which = "ruslan" if d.get("who") == "ruslan" else "irina"
            src = OUT_DIR / f"avatar_{which}.png"
            dst = OUT_DIR / "avatar.png"
            if not src.is_file():
                return self.j(404, {"error": f"missing {src.name}"})
            dst.write_bytes(src.read_bytes())
            return self.j(200, {"ok": True, "who": which, "file": src.name})
        if p == "/api/llm/start":
            if read_pid(): stop_llm()
            ok, msg = start_llm(d.get("model") or None); return self.j(200 if ok else 400, {"msg": msg})
        if p == "/api/llm/stop": return self.j(200, {"msg": stop_llm()[1]})
        if p == "/api/job/stop": return self.j(200, {"msg": stop_job()[1]})
        if p == "/api/chat/clear": CHAT_FILE.unlink(missing_ok=True); return self.j(200, {"ok": True})
        if p == "/api/chat":
            hist = json.loads(CHAT_FILE.read_text("utf-8")) if CHAT_FILE.exists() else []
            prof = d.get("profile") if d.get("profile") in PROFILES else "general"
            m_draw = DRAW_CMD_RE.match(d.get("prompt", "")) or re.search(r"(?:/draw|/img|нарисуй(?:те|-ка)?|нарисовать|сгенерируй(?:те)?|изобрази(?:те)?|визуализируй(?:те)?|покажи(?:те)?\s+(?:картинку|изображение|арт|фото|портрет|обои|аватар)|(?:создай|сделай|придумай|хочу)(?:те)?\s+(?:картинку|изображение|арт|фото|портрет|обои|аватар|рендер)|\bdraw\b)\s*[:\-,]?\s*(.+)$", d.get("prompt", ""), re.I | re.S)
            if m_draw:
                raw_subj = m_draw.group(1).strip()
                if re.search(r"[А-Яа-яЁё]", raw_subj):
                    en_rep, _ = ask_llm([
                        {"role": "system", "content": "Convert this image request into one short English Stable Diffusion Turbo prompt (comma-separated tags, max 25 words, no quotes, no explanations)."},
                        {"role": "user", "content": raw_subj},
                    ])
                    en_prompt = (en_rep or raw_subj).strip().splitlines()[0].strip('"\' ` ')
                else:
                    en_prompt = raw_subj
                Q_SEQ += 1
                fn = f"chat_{Q_SEQ}.png"
                with Q_LOCK:
                    _sdm = (HOME / ".sd-model").read_text("utf-8").strip() if (HOME / ".sd-model").exists() else ""
                    _stp = "4" if (_sdm and "turbo" not in _sdm and _sdm != "online") else "2"
                    DRAW_Q.append({"fname": fn, "prompt": en_prompt, "sd_model": _sdm, "size": "512", "steps": _stp, "cfg": "1.0"})
                    qlen = len(DRAW_Q)
                    go = not Q_ALIVE
                    Q_ALIVE = True
                if go:
                    threading.Thread(target=draw_worker, daemon=True).start()
                msg_out = f"Поставлено в очередь IMG-SD: {fn} (#{qlen}, 512x512, {_stp} шаг.):\n{en_prompt}"
                return self.j(200, {"reply": msg_out})
            _img = d.get("image") or ""
            _ptxt = d.get("prompt", "") or ("Опиши изображение" if _img else "")
            _ucontent = ([{"type": "text", "text": _ptxt}, {"type": "image_url", "image_url": {"url": _img}}] if _img else _ptxt)
            _sys_draw = PROFILES[prof] + "\nЕсли пользователь просит нарисовать, сгенерировать, показать или придумать изображение/арт/фото, добавь в конец ответа ровно одну строку: [DRAW: short English SD 1.5 comma-separated tags, max 25 words]"
            rep, err = ask_llm([{"role": "system", "content": _sys_draw}] + hist[-10:] + [{"role": "user", "content": _ucontent}])
            if err: return self.j(502, {"error": err})
            _tag = re.search(r"\[?DRAW:\s*([^\]\n]+)\]?", rep or "", re.I)
            if _tag:
                _en = _tag.group(1).strip().splitlines()[0].strip("\x27\"` ")
                Q_SEQ += 1
                _fn = f"chat_{Q_SEQ}.png"
                with Q_LOCK:
                    _sdm = (HOME / ".sd-model").read_text("utf-8").strip() if (HOME / ".sd-model").exists() else ""
                    _stp = "4" if (_sdm and "turbo" not in _sdm and _sdm != "online") else "2"
                    DRAW_Q.append({"fname": _fn, "prompt": _en, "sd_model": _sdm, "size": "512", "steps": _stp, "cfg": "1.0"})
                    _ql = len(DRAW_Q)
                    _go = not Q_ALIVE
                    Q_ALIVE = True
                if _go:
                    threading.Thread(target=draw_worker, daemon=True).start()
                rep = re.sub(r"\[DRAW:\s*.+?\]", "", rep, flags=re.I | re.S).strip()
                rep = (rep + "\n\n" if rep else "") + f"Поставлено в очередь IMG-SD: {_fn} (#{_ql}, 512x512, {_stp} шага):\n{_en}"
            hist += [{"role": "user", "content": d.get("prompt", "")}, {"role": "assistant", "content": rep}]
            CHAT_FILE.write_text(json.dumps(hist[-12:], ensure_ascii=False), "utf-8")
            return self.j(200, {"reply": rep})
        if p == "/api/bob":
            global BOB_CUR
            nm, fmt, code = safe_name(d.get("name"), "part"), d.get("fmt") if d.get("fmt") in ("stl", "glb", "obj") else "stl", d.get("code", "")
            logs, prev = [], None
            for step in range(3 if d.get("fix") else 1):
                pp, op = WORK_DIR / f"{nm}.pipe", OUT_DIR / f"{nm}.{fmt}"
                pp.write_text(code, "utf-8")
                cmd = [str(HOME / "bin/bob"), "eval", "--json", "--out", str(op)]
                prev = f"{nm}_preview.png"
                cmd += ["--render", str(OUT_DIR / prev), "--preview"]
                BOB_CUR = {"name": f"{nm}.{fmt}", "stage": f"СБОРКА {step + 1}" + (" + RENDER" if d.get("render") else ""), "t0": time.time(), "est": 25 if d.get("render") else 2}
                rc, out, err = run_cmd(cmd + [str(pp)], timeout=180, label=f"bob {nm}")
                logs.append(f"[{step + 1}] {out}\n{err}".strip())
                if rc == 0 and '"watertight": false' not in out.lower():
                    break
                BOB_CUR = {"name": f"{nm}.{fmt}", "stage": f"LLM ФИКС {step + 1}", "t0": time.time(), "est": 15}
                fixed, ferr = ask_llm([{"role": "system", "content": PROFILES["bob"]}, {"role": "user", "content": f"Исправь:\n{code}\nОшибка:\n{out}\n{err}"}], 0.2)
                if ferr or not fixed:
                    break
                m = re.search(r"```(?:pipe)?\s*([\s\S]*?)```", fixed)
                code = m.group(1).strip() if m else fixed.strip()
            BOB_CUR = None
            return self.j(200, {"out": "\n\n".join(logs), "code": code, "file": f"{nm}.{fmt}" if (OUT_DIR / f"{nm}.{fmt}").exists() else None, "preview": prev if prev and (OUT_DIR / prev).exists() else None})
        if p == "/api/draw":
            Q_SEQ += 1
            fn = f"{safe_name(d.get('name'), 'img')}_{Q_SEQ}.png"
            with Q_LOCK:
                DRAW_Q.append({"fname": fn, "prompt": d.get("prompt", ""), "sd_model": os.path.basename(d.get("sd_model", "")), "size": str(d.get("size", "512")), "steps": str(d.get("steps", "6")), "cfg": str(d.get("cfg", "1.5"))})
                go = not Q_ALIVE
                Q_ALIVE = True
            if go:
                threading.Thread(target=draw_worker, daemon=True).start()
            return self.j(200, {"queued": fn})
        self.j(404, {"error": "not found"})

if __name__ == "__main__":
    print(f"Local AI Hub: http://127.0.0.1:{HUB_PORT}")
    ThreadingHTTPServer(("127.0.0.1", HUB_PORT), H).serve_forever()
