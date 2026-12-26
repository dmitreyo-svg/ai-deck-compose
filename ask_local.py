import json, pathlib, subprocess, sys, time, urllib.request

args = sys.argv[1:]
use_coder = False
if args and args[0] == "--coder":
  use_coder = True
  args = args[1:]

file_path, start, end = args[0], int(args[1]), int(args[2])
task = " ".join(args[3:])

llm_dir = pathlib.Path.home() / "models" / "llm"
model_name = (
  "Qwen2.5-Coder-3B-Instruct-Q5_K_M.gguf"
  if use_coder
  else "Qwen3-1.7B-Q4_K_M.gguf"
)
model_path = str(llm_dir / model_name)
base = "http://" + "127.0.0.1:8001" + "/v1"

cur = ""
try:
  cur = json.loads(
    urllib.request.urlopen(base + "/models", timeout=2).read()
  )["data"][0]["id"]
except Exception:
  pass

if model_name not in cur:
  subprocess.run(["pkill", "-f", "llama-server.*8001"], check=False)
  time.sleep(1)
  log = open(pathlib.Path.home() / ".llama-8001.log", "w")
  subprocess.Popen(
    [
      "llama-server",
      "-m", model_path,
      "--host", "127.0.0.1",
      "--port", "8001",
      "-c", "4096",
      "-np", "1",
      "-t", "6",
      "-ctk", "q8_0",
      "-ctv", "q8_0",
      "--cors-origins", "localhost",
    ],
    stdout=log,
    stderr=log,
    start_new_session=True,
  )
  for _ in range(60):
    try:
      urllib.request.urlopen(base + "/models", timeout=2).read()
      break
    except Exception:
      time.sleep(1)

lines = pathlib.Path(file_path).expanduser().read_text().splitlines()
snippet = "\n".join(
  f"{i}: {lines[i-1]}" for i in range(start, min(end, len(lines)) + 1)
)

body = json.dumps({
  "temperature": 0.0,
  "max_tokens": 512,
  "messages": [
    {
      "role": "system",
      "content": (
        "Отвечай только точным фрагментом кода или короткой причиной бага "
        "строго по переданным строкам. Не выдумывай синтаксис и shell-команды."
      ),
    },
    {"role": "user", "content": f"Задача: {task}\n\nКод:\n{snippet}"},
  ],
}).encode()

req = urllib.request.Request(
  base + "/chat/completions",
  data=body,
  headers={"Content-Type": "application/json"},
)
res = json.loads(urllib.request.urlopen(req, timeout=180).read())
print(res["choices"][0]["message"]["content"])
