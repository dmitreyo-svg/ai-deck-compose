package local.aideck.compose
import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NativeDeckScreen() {
  val ctx = LocalContext.current
  val sp = remember { ctx.getSharedPreferences("aideck_v3", 0) }
  val sc = rememberCoroutineScope()
  val ids = remember {
    listOf("01","02","03","04","05","06","07","08","09")
  }
  var st by remember { mutableStateOf("ГОТОВ") }
  var badge by remember { mutableStateOf("--G · --°C") }
  var llms by remember { mutableStateOf(listOf<String>()) }
  var selLlm by remember { mutableStateOf("") }
  var sds by remember { mutableStateOf(listOf<String>()) }
  var selSd by remember {
    mutableStateOf(sp.getString("sdm", "") ?: "")
  }
  var prompt by remember { mutableStateOf("") }
  var ttsOn by remember { mutableStateOf(true) }
  var vWho by remember { mutableStateOf("Ирина (ж)") }
  var prof by remember { mutableStateOf("Чат") }
  var reply by remember { mutableStateOf("") }
  var bobCode by remember { mutableStateOf("") }
  var bobOut by remember { mutableStateOf("") }
  var drawP by remember { mutableStateOf("") }
  var files by remember { mutableStateOf(listOf<String>()) }
  var fExt by remember { mutableStateOf("all") }
  var pvName by remember { mutableStateOf("") }
  var pvBmp by remember {
    mutableStateOf<Bitmap?>(null)
  }
  var mp by remember {
    mutableStateOf<android.media.MediaPlayer?>(null)
  }

  var shCmd by remember { mutableStateOf("") }
  var shOut by remember { mutableStateOf("") }
  var hfQ by remember { mutableStateOf("") }
  var hfCat by remember { mutableStateOf("gguf") }
  var hfRes by remember {
    mutableStateOf(listOf<String>())
  }
  var webUrl by remember { mutableStateOf("https://google.com") }
  var styled by remember { mutableStateOf(true) }
  var wRef by remember { mutableStateOf<WebView?>(null) }
  var vDown by remember { mutableStateOf(false) }
  var rms by remember { mutableFloatStateOf(0f) }
  var crtOff by remember { mutableStateOf(false) }
  var avBmp by remember { mutableStateOf<Bitmap?>(null) }
  var skin by remember {
    mutableStateOf(sp.getString("skin", "DECK") ?: "DECK")
  }
  var folded by remember {
    mutableStateOf(
      ids.filter { sp.getBoolean("f_$it", it != "04") }.toSet()
    )
  }
  fun tog(k: String) {
    folded = if (k in folded) folded - k else folded + k
    sp.edit().putBoolean("f_$k", k in folded).apply()
  }
  fun shortM(v: String): String {
    val n = v.substringAfterLast('/').substringBeforeLast('.')
    if (n.isEmpty()) return "--"
    if (n.startsWith("online", true)) return "ONLINE"
    return n.take(9).uppercase()
  }
  fun cleanTts(raw: String): String {
    var t = raw
      .replace(Regex("```.*?```", RegexOption.DOT_MATCHES_ALL), " ")
      .replace(Regex("`[^`\\n]+`"), " ")
      .replace(Regex("\\[?DRAW:[^\\]\\n]*\\]?"), " ")
      .replace(Regex("https?://\\S+"), " ")
      .replace(Regex("[*_#>~]+"), " ")
      .replace(Regex("\\s+"), " ").trim()
    val lead = Regex(
      "^(конечно|хорошо|да|привет|вот|итак)[!,.\\s—-]+",
      RegexOption.IGNORE_CASE
    )
    while (lead.containsMatchIn(t)) {
      t = lead.replace(t, "").trim()
    }
    return t.split(Regex("(?<=[.!?])\\s+"))
      .take(2).joinToString(" ").take(220).trim()
  }
  fun speak(raw: String) {
    val q = cleanTts(raw)
    if (!ttsOn || q.isEmpty()) return
    sc.launch(Dispatchers.IO) {
      val b = JSONObject().put("text", q)
      NativeApi.post("/api/tts", b, 15000)
    }
  }
  fun sendChat(txt: String) {
    val q = txt.trim()
    if (q.isEmpty()) return
    st = "ДУМАЕТ..."; reply = "ИИ думает..."
    sc.launch(Dispatchers.IO) {
      val b = JSONObject().put("prompt", q)
        .put("profile", "general").put("image", "")
      val r = NativeApi.post("/api/chat", b, trackChat = true)
      val o = r?.optString("reply")
        ?.ifEmpty { r.optString("error") } ?: "Остановлено."
      withContext(Dispatchers.Main) {
        reply = o; st = "ГОТОВ"; speak(o)
      }
    }
  }
  val voice = remember {
    NativeVoice(
      ctx = ctx,
      onRms = { rms = it },
      onPart = { if (it.isNotEmpty()) prompt = it },
      onDone = {
        vDown = false; rms = 0f
        if (it.isNotEmpty()) { prompt = it; sendChat(it) }
        else st = "ГОТОВ"
      }
    )
  }
  val micAsk = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission()
  ) { ok -> st = if (ok) "ГОТОВ" else "НЕТ MIC" }
  DisposableEffect(Unit) {
    onDispose {
      voice.cancel(); NativeApi.cancelChat()
      runCatching { mp?.release() }
    }
  }
  LaunchedEffect(Unit) {
    avBmp = withContext(Dispatchers.IO) {
      runCatching {
        URL("${NativeApi.BASE}/files/avatar.png?v=1")
          .openStream().use { BitmapFactory.decodeStream(it) }
      }.getOrNull()
    }
    while (true) {
      val d = withContext(Dispatchers.IO) {
        NativeApi.get("/api/status", 1800)
      }
      if (d != null) {
        val m = d.optJSONObject("mem")
        val av = m?.optDouble("avail") ?: 0.0
        val tp = d.optString("temp", "--")
        val dk = d.optString("disk", "--")
        badge = "${av}G · ${tp}°C · ${dk}%"
        d.optJSONArray("llms")?.let { la ->
          llms = (0 until la.length()).map { la.getString(it) }
        }
        if (selLlm.isEmpty()) selLlm = d.optString("sel")
        d.optJSONArray("sds")?.let { sa ->
          sds = (0 until sa.length()).map { sa.getString(it) }
        }
      }
      delay(3000)
    }
  }
  val crt by animateFloatAsState(
    if (crtOff) 1f else 0f, tween(560), label = "crt"
  )
  LaunchedEffect(crtOff) {
    if (crtOff) {
      delay(580)
      (ctx as? Activity)?.finishAndRemoveTask()
    }
  }
  val sy = if (crt < 0.45f) 1f - crt * 2.2f else 0.01f
  val sx = if (crt < 0.45f) 1f else 1f - (crt - 0.45f) * 1.82f
  Column(
    Modifier.fillMaxSize().background(Color.Black)
      .graphicsLayer(
        scaleX = sx.coerceAtLeast(0f),
        scaleY = sy.coerceAtLeast(0f)
      )
      .background(DkBg)
      .windowInsetsPadding(WindowInsets.safeDrawing)
      .imePadding()
      .verticalScroll(rememberScrollState())
      .padding(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Row(
      Modifier.fillMaxWidth().background(DkPan, tagShape(8f))
        .border(1.dp, DkBrd, tagShape(8f))
        .drawBehind {
          drawRect(DkAmb, size = androidx.compose.ui.geometry.Size(5f, size.height))
        }
        .padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
      Arrangement.SpaceBetween,
      Alignment.CenterVertically
    ) {
      Text(
        "[ AI-DECK // 8090 ] TERMUX-NODE",
        color = DkAmb, fontFamily = Mono,
        fontSize = 10.sp, fontWeight = FontWeight.Bold
      )
      Text(
        badge, color = DkCyn, fontFamily = Mono,
        fontSize = 8.sp, maxLines = 1,
        modifier = Modifier.background(DkWell)
          .border(1.dp, DkBrd).padding(4.dp, 2.dp)
      )
    }
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(3.dp)
    ) {
      ids.forEach { id ->
        Box(
          Modifier.weight(1f).height(26.dp)
            .background(if (id !in folded) Color(0xFF2B210B) else DkWell)
            .border(1.dp, if (id !in folded) DkAmb else DkAmbDim)
            .clickable { tog(id) },
          Alignment.Center
        ) {
          Text(id, color = DkTxt, fontFamily = Mono, fontSize = 9.sp)
        }
      }
      Box(
        Modifier.width(24.dp).height(26.dp)
          .background(DkWell).border(1.dp, DkAmb)
          .clickable {
            val allF = folded.size < ids.size
            folded = if (allF) ids.toSet() else emptySet()
            ids.forEach { sp.edit().putBoolean("f_$it", allF).apply() }
          },
        Alignment.Center
      ) { Text("-", color = DkAmb, fontFamily = Mono, fontSize = 11.sp) }
    }
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(8.dp),
      Alignment.CenterVertically
    ) {
      OffRocker(
        onTap = { voice.cancel(); crtOff = true },
        onHold = {
          sc.launch(Dispatchers.IO) {
            NativeApi.post("/api/shutdown", JSONObject(), 1500)
          }
          voice.cancel(); crtOff = true
        }
      )
      DeckKey(
        "ПОВТОР TTS", Modifier.weight(1f).height(32.dp),
        border = DkAmbDim, textCol = DkAmb
      ) {
        if (reply.isNotEmpty()) {
          sc.launch(Dispatchers.IO) {
            val b = JSONObject().put("text", cleanTts(reply))
            NativeApi.post("/api/tts", b, 15000)
          }
        }
      }
    }
    Row(
      Modifier.fillMaxWidth().background(DkPan, cutShape(12f))
        .border(1.dp, DkBrd, cutShape(12f)).padding(8.dp),
      Arrangement.SpaceBetween,
      Alignment.CenterVertically
    ) {
      Box(
        Modifier.size(112.dp, 132.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(DkWell)
          .border(1.dp, DkCyn, RoundedCornerShape(10.dp))
          .drawBehind {
            drawLine(
              DkCyn, Offset(0f, size.height - 3f),
              Offset(size.width, size.height - 3f), 10f
            )
          },
        Alignment.Center
      ) {
        val bm = avBmp
        if (bm != null) {
          Image(
            bm.asImageBitmap(), null,
            Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
          )
        } else {
          Text("AI", color = DkAmb, fontFamily = Mono, fontSize = 18.sp)
        }
      }
      EqPanel(
        active = vDown || st == "ДУМАЕТ...",
        rms = rms,
        modelTag = shortM(selLlm),
        onStop = {
          NativeApi.cancelChat(); voice.cancel(); st = "ГОТОВ"
        },
        onCycleModel = {
          if (llms.isNotEmpty()) {
            val nx = llms[(llms.indexOf(selLlm) + 1) % llms.size]
            selLlm = nx
            sc.launch(Dispatchers.IO) {
              val b = JSONObject().put("model", nx).put("llm", nx)
              NativeApi.post("/api/llm/switch", b)
            }
          }
        }
      )
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
          Modifier.width(102.dp).background(DkWell, tagShape(6f))
            .border(1.dp, DkAmbDim, tagShape(6f))
            .padding(vertical = 4.dp),
          Alignment.Center
        ) {
          Text(
            "■ $st", color = DkAmb, fontFamily = Mono,
            fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1
          )
        }
        Spacer(Modifier.height(6.dp))
        TriVoiceKey(
          down = vDown, rms = rms,
          onDown = {
            val p = Manifest.permission.RECORD_AUDIO
            val ok = ContextCompat.checkSelfPermission(ctx, p) ==
              PackageManager.PERMISSION_GRANTED
            if (!ok) { micAsk.launch(p); return@TriVoiceKey }
            vDown = true; st = "СЛУШАЮ"; voice.start()
          },
          onUp = { c ->
            vDown = false
            if (c) { voice.cancel(); st = "ГОТОВ" }
            else { st = "РАСПОЗНАЮ"; voice.stop() }
          }
        )
      }
    }
    Row(
      Modifier.fillMaxWidth().height(72.dp)
        .background(DkWell, tagShape(12f))
        .border(1.dp, DkTxt, tagShape(12f))
    ) {
      Box(
        Modifier.width(22.dp).fillMaxHeight().background(DkTxt),
        Alignment.Center
      ) {
        Text(
          "AT // 04_32", color = DkBg,
          fontFamily = Mono, fontSize = 7.sp,
          fontWeight = FontWeight.Bold, maxLines = 1,
          softWrap = false,
          modifier = Modifier.graphicsLayer(
            rotationZ = -90f
          )
        )
      }
      Column(
        Modifier.weight(1f).fillMaxHeight()
          .drawBehind {
            val w = size.width; val h = size.height
            for (r in 0..2) for (c in 0..r) {
              drawCircle(
                DkTxt.copy(0.8f), 1.8f,
                Offset(w - 10f - c * 6f, h - 8f - (2 - r) * 6f)
              )
            }
          }.padding(8.dp)
      ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
          Text("04 · IDLE", color = DkMut, fontFamily = Mono, fontSize = 8.sp)
          Text("00%", color = DkMut, fontFamily = Mono, fontSize = 8.sp)
        }
        Spacer(Modifier.height(3.dp))
        Box(Modifier.fillMaxWidth().height(3.dp).background(Color(0xFF1F2326))) {
          Box(Modifier.fillMaxWidth(0.14f).fillMaxHeight().background(DkAmb))
        }
        Spacer(Modifier.height(6.dp))
        Text(
          reply.ifEmpty { "КАНАЛ ГОТОВ..." },
          color = DkTxt, fontFamily = Mono, fontSize = 11.sp, maxLines = 2
        )
      }
    }
}
    fun bg(k: String) =
      if (k in folded) "[ + ]" else "[ - ]"
    val h1 = "[01 // SYS-CTRL] · МОДЕЛЬ И ОЗУ"
    DeckSection(h1, bg("01"), "01" in folded, {
      tog("01")
    }) {
      val lp = listOf(
        "1.7B" to "1.7", "CODER" to "coder",
        "4B" to "4b", "ONLINE" to "online",
        "ON-CODE" to "online"
      )
      Row(
        Modifier.fillMaxWidth(),
        Arrangement.spacedBy(4.dp)
      ) {
        lp.forEach { (lbl, k) ->
          DeckKey(lbl, Modifier.weight(1f)) {
            val nx = if (k == "online") "online"
            else llms.firstOrNull {
              it.contains(k, true)
            } ?: k
            selLlm = nx
            sc.launch(Dispatchers.IO) {
              val j = JSONObject().put("model", nx)
                .put("llm", nx)
              NativeApi.post("/api/llm/switch", j)
            }
          }
        }
      }
      Text(
        "LLM:${if (selLlm.isEmpty()) "off" else "on"} | $badge",
        color = Color(0xFFC4E86B),
        fontFamily = Mono, fontSize = 9.sp
      )
      DeckKey("СТОП ВСЁ", Modifier.fillMaxWidth(), DkRed) {
        NativeApi.cancelChat()
        voice.cancel()
        st = "ГОТОВ"
        sc.launch(Dispatchers.IO) {
          NativeApi.post("/api/panic", JSONObject(), 2000)
        }
      }
      DeckKey("БЭКАП СКРИПТОВ", Modifier.fillMaxWidth()) {
        sc.launch(Dispatchers.IO) {
          NativeApi.post("/api/backup", JSONObject(), 5000)
        }
      }
      Row(
        Modifier.fillMaxWidth(),
        Arrangement.spacedBy(4.dp)
      ) {
        DeckKey("СТАРТ", Modifier.weight(1f)) {
          sc.launch(Dispatchers.IO) {
            NativeApi.post("/api/llm/start", JSONObject())
          }
        }
        DeckKey("СТОП LLM", Modifier.weight(1f)) {
          sc.launch(Dispatchers.IO) {
            NativeApi.post("/api/llm/stop", JSONObject())
          }
        }
        DeckKey("СТОП ЗАДАЧУ", Modifier.weight(1f)) {
          sc.launch(Dispatchers.IO) {
            NativeApi.post("/api/job/stop", JSONObject())
          }
        }
      }
    }
    val h2 = "[02 // CHAT-CODE] · ЧАТ, КОД И TTS"
    DeckSection(h2, bg("02"), "02" in folded, { tog("02") }) {
      var vOp by remember { mutableStateOf(false) }
      Row(
        Modifier.fillMaxWidth(),
        Arrangement.spacedBy(6.dp),
        Alignment.CenterVertically
      ) {
        Box(Modifier.weight(1f)) {
          DeckKey("$vWho  ⌄", Modifier.fillMaxWidth(), DkBrd) {
            vOp = true
          }
          DropdownMenu(vOp, { vOp = false }) {
            listOf("Ирина (ж)", "Руслан (м)").forEach { v ->
              DropdownMenuItem(
                text = { Text(v, fontSize = 11.sp) },
                onClick = { vWho = v; vOp = false }
              )
            }
          }
        }
        val tb = if (ttsOn) DkAmb else DkAmbDim
        DeckKey(
          if (ttsOn) "✓ ОЗВУЧИВАТЬ" else "ОЗВУЧИВАТЬ",
          border = tb,
          textCol = if (ttsOn) DkAmb else DkMut
        ) { ttsOn = !ttsOn }
      }
      var pOp by remember { mutableStateOf(false) }
      Box(Modifier.fillMaxWidth()) {
        DeckKey("$prof  ⌄", Modifier.fillMaxWidth(), DkBrd) {
          pOp = true
        }
        DropdownMenu(pOp, { pOp = false }) {
          listOf("Чат", "Код", "3D .pipe", "SD промпт")
            .forEach { pr ->
              DropdownMenuItem(
                text = { Text(pr, fontSize = 11.sp) },
                onClick = { prof = pr; pOp = false }
              )
            }
        }
      }
      OutlinedTextField(
        prompt, { prompt = it },
        Modifier.fillMaxWidth().height(84.dp)
      )
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DeckKey("+ ФОТО", border = DkCyn, textCol = DkCyn) {
          st = "ФОТО В ЧАТЕ"
        }
        DeckKey("В РЕФ-ПРОМПТ", border = DkAmbDim, textCol = DkAmb) {
          drawP = prompt
          folded = folded - "04"
        }
      }
      Row(
        Modifier.fillMaxWidth(),
        Arrangement.spacedBy(6.dp)
      ) {
        DeckKey("ОТПРАВИТЬ", Modifier.weight(1f), DkAmbDim, DkAmb) {
          sendChat(prompt)
        }
        DeckKey("ОЧИСТИТЬ", Modifier.weight(1f), DkAmbDim, DkAmb) {
          prompt = ""; reply = ""
          sc.launch(Dispatchers.IO) {
            NativeApi.post("/api/chat/clear", JSONObject(), 3000)
          }
        }
      }
      Box(
        Modifier.fillMaxWidth().heightIn(min = 34.dp)
          .background(DkWell).border(1.dp, DkBrd)
          .drawBehind {
            drawRect(
              DkCyn,
              size = androidx.compose.ui.geometry.Size(
                4f, size.height
              )
            )
          }.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
      ) {
        Text(
          reply, color = DkTxt,
          fontFamily = Mono, fontSize = 10.sp
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DeckKey("КОПИРОВАТЬ", border = DkCyn, textCol = DkCyn) {
          val cm = ctx.getSystemService(
            android.content.ClipboardManager::class.java
          )
          val cd = android.content.ClipData.newPlainText(
            "reply", reply
          )
          cm?.setPrimaryClip(cd)
        }
        DeckKey("ОЗВУЧИТЬ", border = DkAmbDim, textCol = DkAmb) {
          speak(reply)
        }
      }
      DeckKey(
        "В 3D-BOB И СОБРАТЬ",
        Modifier.fillMaxWidth(), DkAmbDim, DkAmb
      ) {
        if (reply.isNotEmpty()) bobCode = reply
        folded = folded - "03"
      }
    }
    val h3 = "[03 // 3D-BOB] · 3D МОДЕЛИ .PIPE -> STL"
    DeckSection(h3, bg("03"), "03" in folded, { tog("03") }) {
      OutlinedTextField(
        bobCode, { bobCode = it }, Modifier.fillMaxWidth()
      )
      Spacer(Modifier.height(4.dp))
      DeckKey("СОБРАТЬ STL", Modifier.fillMaxWidth(), DkAmb) {
        sc.launch(Dispatchers.IO) {
          val b = JSONObject().put("name", "part")
            .put("fmt", "stl").put("code", bobCode)
            .put("render", true).put("fix", false)
          val r = NativeApi.post("/api/bob", b)
          val o = r?.optString("out").orEmpty()
          withContext(Dispatchers.Main) { bobOut = o }
        }
      }
      if (bobOut.isNotEmpty()) {
        Text(bobOut, color = DkCyn, fontSize = 9.sp)
      }
    }
    val h4 = "[04 // IMG-SD] · ГЕНЕРАЦИЯ КАРТИНОК"
    DeckSection(h4, bg("04"), "04" in folded, { tog("04") }) {
      val ps = listOf(
        "TURBO" to "turbo", "EPIC" to "epic",
        "DREAM" to "dream", "ANIME" to "meina",
        "BOOK" to "counterfeit", "GHOST" to "ghost",
        "ONLINE" to "online"
      )
      ps.chunked(4).forEach { row ->
        Row(
          Modifier.fillMaxWidth(),
          Arrangement.spacedBy(4.dp)
        ) {
          row.forEach { (lbl, key) ->
            DeckKey(lbl, Modifier.weight(1f)) {
              val m = if (key == "online") "online"
              else sds.firstOrNull {
                it.contains(key, true)
              } ?: key
              selSd = m
              sp.edit().putString("sdm", m).apply()
              sc.launch(Dispatchers.IO) {
                val b = JSONObject().put("sd_model", m)
                NativeApi.post("/api/sd/model", b, 3000)
              }
            }
          }
        }
        Spacer(Modifier.height(4.dp))
      }
      var op by remember { mutableStateOf(false) }
      Box {
        DeckKey(selSd.ifEmpty { "SD ПО УМОЛЧАНИЮ" }) {
          op = true
        }
        DropdownMenu(op, { op = false }) {
          (listOf("") + sds).forEach { m ->
            val lbl = m.ifEmpty { "SD по умолчанию" }
            DropdownMenuItem(
              text = { Text(lbl, fontSize = 11.sp) },
              onClick = {
                selSd = m; op = false
                sp.edit().putString("sdm", m).apply()
                sc.launch(Dispatchers.IO) {
                  val b = JSONObject().put("sd_model", m)
                  NativeApi.post("/api/sd/model", b, 3000)
                }
              }
            )
          }
        }
      }
      Spacer(Modifier.height(4.dp))
      OutlinedTextField(
        drawP, { drawP = it }, Modifier.fillMaxWidth()
      )
      Spacer(Modifier.height(4.dp))
      DeckKey("В ОЧЕРЕДЬ SD", Modifier.fillMaxWidth(), DkAmb) {
        sc.launch(Dispatchers.IO) {
          val b = JSONObject().put("prompt", drawP)
            .put("name", "img").put("sd_model", selSd)
            .put("size", "512").put("steps", "4")
            .put("cfg", "1.0")
          NativeApi.post("/api/draw", b, 5000)
        }
      }
    }
    val h5 = "[05 // OUT-FILES] · ФАЙЛЫ AI-OUT"
    DeckSection(h5, bg("05"), "05" in folded, {
      tog("05")
    }) {
      val ld = {
        sc.launch(Dispatchers.IO) {
          val r = NativeApi.get("/api/files", 4000)
          val a = r?.optJSONArray("files")
          val ls = if (a == null) emptyList()
          else (0 until a.length()).map {
            a.getString(it)
          }
          withContext(Dispatchers.Main) { files = ls }
        }
      }
      DeckKey("ОБНОВИТЬ ФАЙЛЫ", Modifier.fillMaxWidth()) {
        ld()
      }
      DeckKey("ЧИСТКА ПРЕВЬЮ", Modifier.fillMaxWidth()) {
        sc.launch(Dispatchers.IO) {
          val j = JSONObject()
          NativeApi.post("/api/files/cleanup", j, 4000)
        }
      }
      Row(
        Modifier.fillMaxWidth(),
        Arrangement.spacedBy(4.dp)
      ) {
        listOf(
          "all" to "ВСЕ", "stl" to "STL",
          "png" to "PNG", "wav" to "WAV"
        ).forEach { (x, lbl) ->
          val bd = if (fExt == x) DkAmb else DkAmbDim
          DeckKey(lbl, Modifier.weight(1f), bd) {
            fExt = x; ld()
          }
        }
      }
      files.filter {
        fExt == "all" || it.endsWith(".$fExt", true)
      }.take(25).forEach { fn ->
        Row(
          Modifier.fillMaxWidth(),
          Arrangement.SpaceBetween,
          Alignment.CenterVertically
        ) {
          Text(
            "• $fn", color = DkCyn,
            fontFamily = Mono, fontSize = 9.sp,
            modifier = Modifier.weight(1f).clickable {
              pvName = fn
              val e = URLEncoder.encode(fn, "UTF-8")
              val u = "${NativeApi.BASE}/files/$e"
              val lo = fn.lowercase()
              runCatching { mp?.release() }; mp = null
              if (lo.endsWith(".png") ||
                lo.endsWith(".jpg") ||
                lo.endsWith(".webp")
              ) {
                sc.launch(Dispatchers.IO) {
                  val bm = runCatching {
                    URL(u).openStream().use {
                      BitmapFactory.decodeStream(it)
                    }
                  }.getOrNull()
                  withContext(Dispatchers.Main) {
                    pvBmp = bm
                  }
                }
              } else if (lo.endsWith(".wav") ||
                lo.endsWith(".mp3") ||
                lo.endsWith(".ogg")
              ) {
                pvBmp = null
                runCatching {
                  val pl = android.media.MediaPlayer()
                  pl.setDataSource(u)
                  pl.prepareAsync()
                  pl.setOnPreparedListener { it.start() }
                  mp = pl
                }
              }
            }
          )
          DeckKey("×", border = DkRed, textCol = DkRed) {
            sc.launch(Dispatchers.IO) {
              val j = JSONObject().put("name", fn)
              NativeApi.post("/api/files/delete", j, 3000)
            }
            files = files - fn
          }
        }
      }
    }
    val h6 = "[06 // SETTINGS] · НАСТРОЙКИ ТЕМ И UI"
    DeckSection(h6, bg("06"), "06" in folded, {
      tog("06")
    }) {
      var uiJ by remember { mutableStateOf("") }
      val sks = listOf(
        "DECK", "SCAN", "CORP", "CRT",
        "MAJOR", "FUI", "PAPER"
      )
      sks.chunked(4).forEach { row ->
        Row(
          Modifier.fillMaxWidth(),
          Arrangement.spacedBy(4.dp)
        ) {
          row.forEach { k ->
            val bd = if (skin == k) DkAmb else DkAmbDim
            DeckKey(k, Modifier.weight(1f), bd) {
              skin = k
              sp.edit().putString("skin", k).apply()
            }
          }
        }
      }
      val ths = listOf(
        "AMBER", "CYAN", "RED",
        "LIME", "VIOLET", "ICE"
      )
      ths.chunked(3).forEach { row ->
        Row(
          Modifier.fillMaxWidth(),
          Arrangement.spacedBy(4.dp)
        ) {
          row.forEach { t ->
            DeckKey(t, Modifier.weight(1f)) {
              sp.edit().putString("theme", t).apply()
            }
          }
        }
      }
      OutlinedTextField(
        uiJ, { uiJ = it }, Modifier.fillMaxWidth()
      )
      Row(
        Modifier.fillMaxWidth(),
        Arrangement.spacedBy(4.dp)
      ) {
        DeckKey("ЭКСПОРТ UI", Modifier.weight(1f)) {
          val th = sp.getString("theme", "AMBER")
          uiJ = JSONObject()
            .put("deckUi", skin)
            .put("deckTheme", th).toString()
        }
        DeckKey("ИМПОРТ UI", Modifier.weight(1f)) {
          runCatching {
            val j = JSONObject(uiJ)
            skin = j.optString("deckUi", skin)
            sp.edit().putString("skin", skin).apply()
          }
        }
      }
      Row(
        Modifier.fillMaxWidth(),
        Arrangement.spacedBy(4.dp)
      ) {
        listOf(
          "IRINA (Ж)" to "irina",
          "RUSLAN (М)" to "ruslan"
        ).forEach { (lbl, who) ->
          DeckKey(lbl, Modifier.weight(1f)) {
            sc.launch(Dispatchers.IO) {
              val j = JSONObject().put("who", who)
              NativeApi.post("/api/avatar/select", j)
              val t = System.currentTimeMillis()
              val u = "${NativeApi.BASE}/files/avatar.png?t=$t"
              val bm = runCatching {
                URL(u).openStream().use {
                  BitmapFactory.decodeStream(it)
                }
              }.getOrNull()
              withContext(Dispatchers.Main) {
                if (bm != null) avBmp = bm
              }
            }
          }
        }
      }
    }
    DeckSection(
      "// 07 // MODEL-HUB", "HF SEARCH",
      "07" in folded, { tog("07") }, DkCyn
    ) {
      val runHf = {
        sc.launch(Dispatchers.IO) {
          val e = URLEncoder.encode(hfQ, "UTF-8")
          val u = "/api/sys/search?cat=$hfCat&q=$e"
          val r = NativeApi.get(u, 10000)
          val a = r?.optJSONArray("items")
            ?: r?.optJSONArray("results")
          val ls = if (a == null) {
            listOf(r?.toString()?.take(120) ?: "Пусто")
          } else {
            (0 until a.length()).map { i ->
              val it = a.opt(i)
              if (it is JSONObject) {
                it.optString("id")
                  .ifEmpty { it.optString("name") }
              } else it.toString()
            }.filter { it.isNotEmpty() }
          }
          withContext(Dispatchers.Main) { hfRes = ls }
        }
      }
      Row(
        Modifier.fillMaxWidth(),
        Arrangement.spacedBy(4.dp),
        Alignment.CenterVertically
      ) {
        DeckKey(hfCat.uppercase(), border = DkBrd) {
          hfCat = when (hfCat) {
            "lora" -> "sd"; "sd" -> "gguf"; else -> "lora"
          }
        }
        OutlinedTextField(
          hfQ, { hfQ = it }, Modifier.weight(1f)
        )
        DeckKey("НАЙТИ") { runHf() }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("DETAIL", "ANIME", "LIGHTING").forEach { tg ->
          DeckKey(tg) {
            hfQ = tg.lowercase(); runHf()
          }
        }
      }
      hfRes.take(12).forEach { id ->
        Text(
          "↓ $id", color = DkTxt, fontFamily = Mono,
          fontSize = 9.sp,
          modifier = Modifier.fillMaxWidth().clickable {
            sc.launch(Dispatchers.IO) {
              val j = JSONObject().put("cat", hfCat)
                .put("repo", id).put("id", id)
              NativeApi.post("/api/sys/dl", j, 8000)
            }
          }
        )
      }
    }
    DeckSection(
      "// 08 // WEB-DECK", "LIVE VIEW",
      "08" in folded, { tog("08") }, DkCyn
    ) {
      val ld = { u0: String ->
        webUrl = u0
        val th = if (styled) "1" else "0"
        val e = URLEncoder.encode(u0, "UTF-8")
        val u = "${NativeApi.BASE}/api/proxy?theme=$th&url=$e"
        wRef?.loadUrl(u)
      }
      Row(
        Modifier.fillMaxWidth(),
        Arrangement.spacedBy(4.dp),
        Alignment.CenterVertically
      ) {
        DeckKey("←") { wRef?.goBack() }
        DeckKey("СТИЛЬ") {
          styled = !styled; ld(webUrl)
        }
        OutlinedTextField(
          webUrl, { webUrl = it }, Modifier.weight(1f)
        )
        DeckKey("ОТКР.") { ld(webUrl) }
        DeckKey("↗") {
          val u = Uri.parse(webUrl)
          ctx.startActivity(Intent(Intent.ACTION_VIEW, u))
        }
      }
      val hf = "https://huggingface.co"
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(
          "GOOGLE" to "https://google.com",
          "HF SD" to "$hf?pipeline_tag=text-to-image",
          "HF LORA" to "$hf?search=lora",
          "HF GGUF" to "$hf?search=gguf"
        ).forEach { (lbl, u) ->
          DeckKey(lbl) { ld(u) }
        }
      }
      AndroidView(
        modifier = Modifier.fillMaxWidth().height(300.dp),
        factory = { c ->
          WebView(c).apply {
            settings.javaScriptEnabled = true
            webViewClient = WebViewClient()
            val e = URLEncoder.encode(webUrl, "UTF-8")
            val u = "${NativeApi.BASE}/api/proxy?theme=1&url=$e"
            loadUrl(u)
            wRef = this
          }
        }
      )
    }
    DeckSection(
      "// 09 // TERMUX-SH", "SHELL",
      "09" in folded, { tog("09") }, DkCyn
    ) {
      val runSh = { cmd: String ->
        shCmd = cmd
        sc.launch(Dispatchers.IO) {
          val j = JSONObject().put("cmd", cmd)
          val r = NativeApi.post("/api/sys/sh", j, 8000)
          val o = r?.toString().orEmpty()
          withContext(Dispatchers.Main) { shOut = o }
        }
      }
      Row(
        Modifier.fillMaxWidth(),
        Arrangement.spacedBy(4.dp),
        Alignment.CenterVertically
      ) {
        OutlinedTextField(
          shCmd, { shCmd = it }, Modifier.weight(1f)
        )
        DeckKey("ПУСК", border = DkCyn) { runSh(shCmd) }
      }
      val chips = listOf(
        "CHECK" to "~/bin/deck-check",
        "ВОССТ." to "nohup bash ~/.shortcuts/ai-hub.sh &",
        "ДИСК" to "df -h ~",
        "МОДЕЛИ" to "ls -lh ~/models",
        "ЛОГИ" to "tail -n 30 ~/.hub.log",
        "ОШИБКИ" to "grep -i error ~/.hub.log | tail -n 15",
        "БЭКАП" to "cp ~/hub.py ~/hub.py.bak",
        "СТОП SD" to "pkill -f sd || true"
      )
      chips.chunked(4).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          row.forEach { (lbl, cmd) ->
            DeckKey(lbl) { runSh(cmd) }
          }
        }
      }
      if (shOut.isNotEmpty()) {
        Text(shOut, color = DkCyn, fontSize = 9.sp)
      }
    }
  }
