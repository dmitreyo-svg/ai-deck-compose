package local.aideck.compose
import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.net.URL
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.URLEncoder
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NativeDeckScreen() {
  val ctx = LocalContext.current
  val sp = remember {
    ctx.getSharedPreferences("aideck_v3", 0)
  }
  val sc = rememberCoroutineScope()
  var st by remember { mutableStateOf("ГОТОВ") }
  var ram by remember { mutableStateOf("RAM --") }
  var llms by remember { mutableStateOf(listOf<String>()) }
  var selLlm by remember { mutableStateOf("") }
  var sds by remember { mutableStateOf(listOf<String>()) }
  var selSd by remember {
    mutableStateOf(sp.getString("sdm", "") ?: "")
  }
  var prompt by remember { mutableStateOf("") }
  var reply by remember { mutableStateOf("") }
  var drawP by remember { mutableStateOf("") }
  var bobCode by remember { mutableStateOf("") }
  var bobOut by remember { mutableStateOf("") }
  var files by remember { mutableStateOf(listOf<String>()) }
  var fExt by remember { mutableStateOf("all") }
  var webUrl by remember {
    mutableStateOf("https://google.com")
  }
  var styled by remember { mutableStateOf(true) }
  var wRef by remember { mutableStateOf<WebView?>(null) }
  var vDown by remember { mutableStateOf(false) }
  var avBmp by remember {
    mutableStateOf<Bitmap?>(null)
  }
  LaunchedEffect(Unit) {
    val b = withContext(Dispatchers.IO) {
      listOf(
        "/files/avatar.png",
        "/api/sys/file?name=avatar.png"
      ).firstNotNullOfOrNull { u ->
        runCatching {
          URL(NativeApi.BASE + u).openStream().use {
            BitmapFactory.decodeStream(it)
          }
        }.getOrNull()
      }
    }
    avBmp = b
  }

  var rms by remember { mutableFloatStateOf(0f) }
  var crtOff by remember { mutableStateOf(false) }
  var folded by remember {
    mutableStateOf(
      listOf("07", "08", "09").filter {
        sp.getBoolean("f_$it", true)
      }.toSet()
    )
  }
  fun tog(k: String) {
    folded = if (k in folded) folded - k else folded + k
    sp.edit().putBoolean("f_$k", k in folded).apply()
  }
  fun shortM(v: String): String {
    val n = v.substringAfterLast('/')
      .substringBeforeLast('.')
    if (n.isEmpty()) return "--"
    if (n.startsWith("online", true)) return "ONLINE"
    return n.take(9).uppercase()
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
        reply = o; st = "ГОТОВ"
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
    onDispose { voice.cancel(); NativeApi.cancelChat() }
  }
  LaunchedEffect(Unit) {
    while (true) {
      val d = withContext(Dispatchers.IO) {
        NativeApi.get("/api/status", 1800)
      }
      if (d != null) {
        d.optJSONObject("mem")?.let { m ->
          val a = m.optDouble("avail")
          val t = m.optDouble("total")
          ram = "RAM $a/${t}G"
        }
        d.optJSONArray("llms")?.let { la ->
          llms = (0 until la.length()).map {
            la.getString(it)
          }
        }
        if (selLlm.isEmpty()) selLlm = d.optString("sel")
        d.optJSONArray("sds")?.let { sa ->
          sds = (0 until sa.length()).map {
            sa.getString(it)
          }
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
    Text(
      "[ AI-DECK // V3 ] $ram", color = DkAmb,
      fontFamily = Mono, fontSize = 11.sp,
      fontWeight = FontWeight.Bold
    )
    Row(
      Modifier.fillMaxWidth()
        .background(DkPan, cutShape(12f))
        .border(1.dp, DkBrd, cutShape(12f))
        .padding(8.dp),
      Arrangement.SpaceBetween,
      Alignment.CenterVertically
    ) {
      Box(
        Modifier.size(116.dp, 132.dp)
          .background(DkWell, cutShape(10f))
          .border(1.dp, DkAmbDim, cutShape(10f))
          .drawBehind {
            drawLine(
              DkCyn, Offset(0f, size.height - 3f),
              Offset(size.width, size.height - 3f), 6f
            )
          },
        Alignment.Center
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          val bm = avBmp
          if (bm != null) {
            Image(
              bm.asImageBitmap(), null,
              Modifier.fillMaxSize(),
              contentScale = ContentScale.Crop
            )
          } else {
            Text("AI", color = DkAmb,
              fontFamily = Mono, fontSize = 18.sp,
              fontWeight = FontWeight.Bold)
          }
          Text(st, color = DkCyn, fontFamily = Mono, fontSize = 8.sp, maxLines = 1)
        }
      }
      Box(
        Modifier.width(92.dp).height(110.dp)
          .background(DkPan, cutShape(10f))
          .border(1.dp, DkBrd, cutShape(10f))
          .padding(6.dp)
      ) {
        Column(
          Modifier.fillMaxSize(),
          Arrangement.SpaceBetween,
          Alignment.CenterHorizontally
        ) {
          Row(
            Modifier.fillMaxWidth().height(16.dp),
            Arrangement.SpaceEvenly,
            Alignment.Bottom
          ) {
            listOf(0.4f, 0.9f, 0.6f, 1f, 0.5f, 0.8f).forEach { k ->
              val h = if (vDown) (4f + 12f * (k * 0.4f + rms * 0.6f)) else 4f
              Box(
                Modifier.width(5.dp).height(h.dp)
                  .background(if (vDown) DkAmb else DkBrd)
              )
            }
          }
          DeckKey(
            "СТОП",
            Modifier.fillMaxWidth().height(24.dp),
            border = Color(0xFFE05A47),
            textCol = Color(0xFFF87171)
          ) {
            NativeApi.cancelChat(); voice.cancel(); st = "ГОТОВ"
          }
          Text(
            shortM(selLlm), color = DkCyn,
            fontFamily = Mono, fontSize = 8.sp, maxLines = 1,
            modifier = Modifier.fillMaxWidth()
              .background(DkWell)
              .border(1.dp, DkBrd)
              .clickable {
                if (llms.isNotEmpty()) {
                  val i = (llms.indexOf(selLlm) + 1) % llms.size
                  val nx = llms[i]; selLlm = nx
                  sc.launch(Dispatchers.IO) {
                    val b = JSONObject()
                      .put("model", nx).put("llm", nx)
                    NativeApi.post("/api/llm/switch", b)
                  }
                }
              }.padding(vertical = 2.dp, horizontal = 4.dp)
          )
          Box(Modifier.fillMaxWidth()) {
            Text(
              "8", color = DkMut,
              fontFamily = Mono, fontSize = 8.sp,
              modifier = Modifier.padding(start = 6.dp)
            )
          }
        }
      }
      TriVoiceKey(
        down = vDown, rms = rms,
        onDown = {
          val p = Manifest.permission.RECORD_AUDIO
          val ok = ContextCompat.checkSelfPermission(ctx, p) ==
            PackageManager.PERMISSION_GRANTED
          if (!ok) { micAsk.launch(p); return@TriVoiceKey }
          vDown = true; st = "СЛУШАЮ..."; voice.start()
        },
        onUp = { c ->
          vDown = false
          if (c) { voice.cancel(); st = "ГОТОВ" }
          else { st = "РАСПОЗНАЮ..."; voice.stop() }
        }
      )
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
        "ПОВТОР TTS", Modifier.weight(1f),
        border = DkAmbDim, textCol = DkAmb
      ) {
        if (reply.isNotEmpty()) {
          sc.launch(Dispatchers.IO) {
            val b = JSONObject().put("text", reply.take(220))
            NativeApi.post("/api/tts", b, 15000)
          }
        }
      }
    }
    val allIds = listOf("01","02","03","04","05","08")
    DeckSection("01", "SYS-CTRL", "01" in folded, { tog("01") }) {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DeckKey("СВЕРНУТЬ ВСЕ", Modifier.weight(1f)) {
          folded = allIds.toSet()
          allIds.forEach { sp.edit().putBoolean("f_$it", true).apply() }
        }
        DeckKey("РАЗВЕРНУТЬ", Modifier.weight(1f)) {
          folded = emptySet()
          allIds.forEach { sp.edit().putBoolean("f_$it", false).apply() }
        }
      }
      Spacer(Modifier.height(4.dp))
      DeckKey(
        "СТОП ВСЁ", Modifier.fillMaxWidth(),
        border = Color(0xFFE05A47), textCol = Color(0xFFF87171)
      ) {
        NativeApi.cancelChat(); voice.cancel(); st = "ГОТОВ"
        sc.launch(Dispatchers.IO) {
          NativeApi.post("/api/panic", JSONObject(), 2000)
        }
      }
    }
    DeckSection("02", "CHAT", "02" in folded, { tog("02") }) {
      OutlinedTextField(
        prompt, { prompt = it },
        label = { Text("Запрос", fontFamily = Mono) },
        modifier = Modifier.fillMaxWidth()
      )
      OutlinedButton(shape = tagShape(10f), onClick = { sendChat(prompt) }) {
        Text("ОТПРАВИТЬ", fontFamily = Mono, fontSize = 11.sp)
      }
      if (reply.isNotEmpty()) {
        Text(reply, color = DkTxt, fontFamily = Mono, fontSize = 12.sp)
      }
    }
    DeckSection("03", "IMG-SD", "03" in folded, { tog("03") }) {
      var op by remember { mutableStateOf(false) }
      Box {
        OutlinedButton(shape = tagShape(10f), onClick = { op = true }) {
          Text(
            selSd.ifEmpty { "SD по умолчанию" },
            fontFamily = Mono, fontSize = 10.sp
          )
        }
        DropdownMenu(op, { op = false }) {
          (listOf("") + sds).forEach { m ->
            DropdownMenuItem(
              text = {
                Text(
                  m.ifEmpty { "SD по умолчанию" },
                  fontSize = 11.sp
                )
              },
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
      OutlinedTextField(
        drawP, { drawP = it },
        label = { Text("EN prompt", fontFamily = Mono) },
        modifier = Modifier.fillMaxWidth()
      )
      OutlinedButton(shape = tagShape(10f), onClick = {
        sc.launch(Dispatchers.IO) {
          val b = JSONObject().put("prompt", drawP)
            .put("name", "img").put("sd_model", selSd)
            .put("size", "512").put("steps", "4")
            .put("cfg", "1.0")
          NativeApi.post("/api/draw", b, 5000)
        }
      }) {
        Text("В ОЧЕРЕДЬ SD", fontFamily = Mono, fontSize = 11.sp)
      }
    }
    DeckSection("04", "3D-BOB", "04" in folded, { tog("04") }) {
      OutlinedTextField(
        bobCode, { bobCode = it },
        label = { Text("Код .pipe", fontFamily = Mono) },
        modifier = Modifier.fillMaxWidth()
      )
      OutlinedButton(shape = tagShape(10f), onClick = {
        sc.launch(Dispatchers.IO) {
          val b = JSONObject().put("name", "part")
            .put("fmt", "stl").put("code", bobCode)
            .put("render", true).put("fix", false)
          val r = NativeApi.post("/api/bob", b)
          withContext(Dispatchers.Main) {
            bobOut = r?.optString("out").orEmpty()
          }
        }
      }) {
        Text("СОБРАТЬ STL", fontFamily = Mono, fontSize = 11.sp)
      }
      if (bobOut.isNotEmpty()) {
        Text(bobOut, color = DkCyn, fontSize = 10.sp)
      }
    }
    DeckSection("05", "FILES", "05" in folded, { tog("05") }) {
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("all", "stl", "png", "wav").forEach { x ->
          OutlinedButton(shape = tagShape(10f), 
            onClick = {
              fExt = x
              sc.launch(Dispatchers.IO) {
                val r = NativeApi.get("/api/files", 4000)
                val a = r?.optJSONArray("files")
                val ls = if (a == null) emptyList()
                else (0 until a.length()).map {
                  a.getString(it)
                }
                withContext(Dispatchers.Main) { files = ls }
              }
            },
            contentPadding = PaddingValues(6.dp, 2.dp)
          ) { Text(x.uppercase(), fontSize = 10.sp) }
        }
      }
      files.filter {
        fExt == "all" || it.endsWith(".$fExt", true)
      }.take(20).forEach {
        Text(it, color = DkTxt, fontFamily = Mono, fontSize = 10.sp)
      }
    }
    DeckSection("08", "WEB", "08" in folded, { tog("08") }) {
      OutlinedTextField(
        webUrl, { webUrl = it },
        modifier = Modifier.fillMaxWidth()
      )
      val load = {
        val th = if (styled) "1" else "0"
        val enc = URLEncoder.encode(webUrl, "UTF-8")
        val u = "${NativeApi.BASE}/api/proxy?theme=$th&url=$enc"
        wRef?.loadUrl(u)
      }
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedButton(shape = tagShape(10f), onClick = { load() }) {
          Text("ОТКРЫТЬ", fontSize = 10.sp)
        }
        OutlinedButton(shape = tagShape(10f), onClick = { styled = !styled; load() }) {
          Text("СТИЛЬ", fontSize = 10.sp)
        }
        OutlinedButton(shape = tagShape(10f), onClick = {
          val u = Uri.parse(webUrl)
          ctx.startActivity(Intent(Intent.ACTION_VIEW, u))
        }) { Text("↗", fontSize = 10.sp) }
      }
      AndroidView(
        modifier = Modifier.fillMaxWidth().height(340.dp),
        factory = { c ->
          WebView(c).apply {
            settings.javaScriptEnabled = true
            webViewClient = WebViewClient()
            val enc = URLEncoder.encode(webUrl, "UTF-8")
            loadUrl("${NativeApi.BASE}/api/proxy?theme=1&url=$enc")
            wRef = this
          }
        }
      )
    }
  }
}
