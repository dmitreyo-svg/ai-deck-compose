package local.aideck.compose
import android.content.Intent
import android.media.MediaPlayer
import android.os.Bundle
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.Alignment
import android.graphics.BitmapFactory
import java.net.URL
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import org.json.JSONObject
import kotlin.math.PI

private val Bg = Color(0xFF0B0E11)
private val Panel = Color(0xFF15191D)
private val Well = Color(0xFF0E1216)
private val Amber = Color(0xFFD99A26)
private val AmberDim = Color(0xFF5C4316)
private val Cyan = Color(0xFF7CE8FF)
private val Lime = Color(0xFFC4E86B)
private val Danger = Color(0xFFE05A47)
private val Ink = Color(0xFFE6E2D3)
private val Mono = FontFamily.Monospace

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    setContent {
      MaterialTheme(colorScheme = darkColorScheme(background = Bg, surface = Panel, primary = Amber, secondary = Cyan, onBackground = Ink, onSurface = Ink)) { DeckRoot() }
    }
  }
}

private fun playHub(file: String) = runCatching {
  MediaPlayer().apply {
    setDataSource(DeckApi.BASE + "/files/" + DeckApi.enc(file) + "?t=" + System.currentTimeMillis())
    setOnPreparedListener { it.start() }
    setOnCompletionListener { it.release() }
    prepareAsync()
  }
}

@Composable
private fun Btn(text: String, bc: Color = AmberDim, tc: Color = Ink, mod: Modifier = Modifier, onClick: () -> Unit) {
  Surface(modifier = mod.clickable(onClick = onClick), color = Well, border = BorderStroke(1.dp, bc)) {
    Text(text, color = tc, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp))
  }
}

@Composable
private fun DeckRoot() {
  val ctx = LocalContext.current
  val scope = rememberCoroutineScope()
  var active by remember { mutableIntStateOf(2) }
  var badge by remember { mutableStateOf("--G · --°C · --%") }
  var warn by remember { mutableStateOf(false) }
  var dlg by remember { mutableStateOf("КАНАЛ ГОТОВ...") }
  LaunchedEffect(Unit) {
    var trig = false
    while (true) {
      val st = withContext(Dispatchers.IO) { DeckApi.getJson("/api/status", 1500) }
      if (st != null) {
        val rf = st.optDouble("rf", -1.0); val bt = st.optDouble("bt", -1.0); val bp = st.optInt("bp", -1)
        if (rf >= 0) { warn = rf < 2.6 || bt >= 40.0; badge = "%.1fG · %.0f°C · %d%%".format(rf, bt, bp) } else badge = "ONLINE :8090"
      } else {
        warn = true; badge = "TERMUX..."
        if (!trig) {
          trig = true; dlg = "ЗАПУСК ai-hub.sh..."
          runCatching {
            ctx.startService(Intent("com.termux.RUN_COMMAND").apply {
              setClassName("com.termux", "com.termux.app.RunCommandService")
              putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/home/.shortcuts/ai-hub.sh")
              putExtra("com.termux.RUN_COMMAND_WORKDIR", "/data/data/com.termux/files/home")
              putExtra("com.termux.RUN_COMMAND_BACKGROUND", true)
            })
          }
        }
      }
      delay(3000)
    }
  }
  Column(Modifier.fillMaxSize().background(Bg).windowInsetsPadding(WindowInsets.safeDrawing).imePadding().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(Modifier.fillMaxWidth().background(Panel).border(1.dp, Amber).padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
      Text("[ AI-DECK // 8090 ] TERMUX-NODE", color = Amber, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 10.sp)
      Text(badge, color = if (warn) Amber else Cyan, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 10.sp)
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      itemsIndexed(listOf("01","02","03","04","05","06","07","08","09")) { i, c ->
        Btn(c, if (active == i + 1) Cyan else AmberDim, if (active == i + 1) Cyan else Amber) { active = i + 1 }
      }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      Btn("ПОВТОР TTS", AmberDim, Amber, Modifier.weight(1f)) { playHub("tts.wav") }
      Btn("СТОП ВСЁ", Danger, Danger) { scope.launch(Dispatchers.IO) { DeckApi.postJson("/api/panic"); withContext(Dispatchers.Main) { dlg = "PANIC SENT" } } }
    }
    Box(Modifier.fillMaxWidth().background(Well).border(1.dp, Ink).padding(8.dp, 6.dp)) { Text(dlg, color = Ink, fontFamily = Mono, fontSize = 11.sp, maxLines = 2) }
    Box(Modifier.weight(1f).fillMaxWidth()) {
      when (active) {
        1 -> M01 { dlg = it }; 2 -> M02 { dlg = it }; 3 -> M03 { dlg = it }
        4 -> M04 { dlg = it }; 5 -> M05 { dlg = it }; 6 -> M06 { dlg = it }
        7 -> M07 { dlg = it }; 8 -> M08 { dlg = it }; else -> M09 { dlg = it }
      }
    }
  }
}

private fun cutBr(c: Float = 14f) = GenericShape { sz, _ ->
  moveTo(0f, 0f); lineTo(sz.width, 0f); lineTo(sz.width, sz.height - c)
  lineTo(sz.width - c, sz.height); lineTo(0f, sz.height); close()
}

@Composable
private fun DeckField(v: String, onV: (String) -> Unit, hint: String, mod: Modifier = Modifier) {
  Box(mod.background(Color(0xFF090C0E)).border(1.dp, AmberDim).padding(horizontal = 9.dp, vertical = 9.dp)) {
    if (v.isEmpty()) Text(hint, color = Muted, fontFamily = Mono, fontSize = 11.sp, maxLines = 1)
    BasicTextField(v, onV, textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontFamily = Mono, fontSize = 11.sp), cursorBrush = SolidColor(Amber), modifier = Modifier.fillMaxWidth())
  }
}

@Composable
private fun CutBtn(t: String, bc: Color = AmberDim, tc: Color = Amber, mod: Modifier = Modifier, onClick: () -> Unit) {
  val sh = remember { cutBr(12f) }
  Box(mod.clip(sh).background(Color(0xFF15191C)).border(1.dp, bc, sh).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 7.dp), contentAlignment = Alignment.Center) {
    Text(t, color = tc, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
  }
}

@Composable
private fun FolderCard(title: String, code: String, cnt: Int, act: Boolean, mod: Modifier = Modifier, onClick: () -> Unit) {
  val sh = remember { cutBr(14f) }
  Box(mod.background(Color(0xFF17191A)).border(1.dp, if (act) Amber else Color(0xFF3C4043)).clickable(onClick = onClick).padding(7.dp)) {
    Canvas(Modifier.matchParentSize()) {
      val l = 10f
      drawLine(Ink, Offset(0f, 0f), Offset(l, 0f), 2f); drawLine(Ink, Offset(0f, 0f), Offset(0f, l), 2f)
      drawLine(Ink, Offset(size.width, 0f), Offset(size.width - l, 0f), 2f); drawLine(Ink, Offset(size.width, 0f), Offset(size.width, l), 2f)
      drawLine(Ink, Offset(0f, size.height), Offset(l, size.height), 2f); drawLine(Ink, Offset(0f, size.height), Offset(0f, size.height - l), 2f)
      drawLine(Ink, Offset(size.width, size.height), Offset(size.width - l, size.height), 2f); drawLine(Ink, Offset(size.width, size.height), Offset(size.width, size.height - l), 2f)
    }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Box(Modifier.fillMaxWidth().height(36.dp).clip(sh).background(Ink), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(32.dp, 20.dp)) {
          val d = Color(0xFF141618)
          drawLine(d, Offset(2f, 4f), Offset(26f, 4f), 2.5f)
          drawLine(d, Offset(2f, 10f), Offset(18f, 10f), 2.5f)
          drawLine(d, Offset(2f, 16f), Offset(24f, 16f), 2.5f)
        }
      }
      Text(title, color = if (act) Amber else Ink, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 9.sp, maxLines = 1)
      Text("$code · $cnt", color = Muted, fontFamily = Mono, fontSize = 8.sp, maxLines = 1)
    }
  }
}

@Composable
private fun GalleryExactBlock(fold: String, onFold: (String) -> Unit, log: (String) -> Unit) {
  val sc = rememberCoroutineScope()
  var files by remember { mutableStateOf<List<String>>(emptyList()) }
  val bmps = remember { mutableStateMapOf<String, ImageBitmap>() }
  LaunchedEffect(Unit) {
    val arr = withContext(Dispatchers.IO) { DeckApi.getJson("/api/sys/storage", 3500)?.optJSONObject("cats")?.optJSONArray("ai-out") }
    if (arr != null) {
      files = (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("name") }
        .filter { it.endsWith(".png", true) || it.endsWith(".jpg", true) || it.endsWith(".webp", true) }.reversed()
    }
  }
  val flt = remember(files, fold) {
    when (fold) {
      "АВАТАРЫ" -> files.filter { it.contains("avatar", true) || it.contains("_av_", true) }
      "ИЗ ЧАТА" -> files.filter { it.startsWith("chat_", true) }
      "РЕФЫ" -> files.filter { it.contains("ref", true) }
      else -> files
    }
  }
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      FolderCard("ВСЕ", "180", files.size, fold == "ВСЕ", Modifier.weight(1f)) { onFold("ВСЕ") }
      FolderCard("АВАТАРЫ", "181", files.count { it.contains("avatar", true) || it.contains("_av_", true) }, fold == "АВАТАРЫ", Modifier.weight(1f)) { onFold("АВАТАРЫ") }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      FolderCard("ИЗ ЧАТА", "182", files.count { it.startsWith("chat_", true) }, fold == "ИЗ ЧАТА", Modifier.weight(1f)) { onFold("ИЗ ЧАТА") }
      FolderCard("РЕФЫ", "183", files.count { it.contains("ref", true) }, fold == "РЕФЫ", Modifier.weight(1f)) { onFold("РЕФЫ") }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      Box(Modifier.weight(1f).height(74.dp).background(Color(0xFF17191A)).border(1.dp, AmberDim).clickable { log("НОВАЯ ПАПКА") }, contentAlignment = Alignment.Center) {
        Text("+ ПАПКА\nNEW", color = Amber, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 9.sp)
      }
      Spacer(Modifier.weight(1f))
    }
    flt.take(12).chunked(2).forEach { pair ->
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        pair.forEach { fn ->
          LaunchedEffect(fn) {
            if (!bmps.containsKey(fn)) {
              withContext(Dispatchers.IO) {
                runCatching { URL(DeckApi.BASE + "/files/" + DeckApi.enc(fn)).openStream().use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull()
              }?.let { bmps[fn] = it }
            }
          }
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(fn, color = Muted, fontFamily = Mono, fontSize = 9.sp, maxLines = 1)
            Box(Modifier.fillMaxWidth().aspectRatio(1f).background(Color(0xFF090C0E)).border(1.dp, AmberDim)) {
              bmps[fn]?.let { Image(it, fn, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              CutBtn("В АВАТАР", AmberDim, Amber, Modifier.weight(1f)) { sc.launch(Dispatchers.IO) { DeckApi.postJson("/api/avatar/set", JSONObject().put("name", fn)) }; log("AVATAR: $fn") }
              CutBtn("Скачать", Color(0xFF2B3540), Ink, Modifier.weight(1f)) { log("ФАЙЛ: $fn") }
            }
            Box(Modifier.fillMaxWidth().background(Color(0xFF090C0E)).border(1.dp, AmberDim).padding(6.dp, 4.dp)) {
              Text("БЕЗ ПАПКИ ⌄", color = Ink, fontFamily = Mono, fontSize = 8.sp, maxLines = 1)
            }
          }
        }
        if (pair.size == 1) Spacer(Modifier.weight(1f))
      }
    }
  }
}
    CutBtn("СОХРАНИТЬ .PIPE", AmberDim, Amber, Modifier.fillMaxWidth()) {
      sc.launch(Dispatchers.IO) { DeckApi.postJson("/api/pipe/save", JSONObject().put("name", nm).put("code", code.ifBlank { "pipe($ro, $ri, $h)" })) }
      log("СОХРАНЕНО")
    }
    DeckField(code, { code = it }, "Код .pipe", Modifier.fillMaxWidth().heightIn(min = 64.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      CutBtn("СОБРАТЬ", AmberDim, Amber, Modifier.weight(1f)) {
        sc.launch { out = withContext(Dispatchers.IO) { DeckApi.postJson("/api/bob", JSONObject().put("name", nm).put("fmt", fmts[fi]).put("code", code.ifBlank { "pipe($ro, $ri, $h)" }).put("render", prev).put("fix", false), 90000).optString("out") }; log("BOB OK") }
      }
      CutBtn("СОБРАТЬ И ПОЧИНИТЬ", AmberDim, Amber, Modifier.weight(1f)) {
        sc.launch { out = withContext(Dispatchers.IO) { DeckApi.postJson("/api/bob", JSONObject().put("name", nm).put("fmt", fmts[fi]).put("code", code.ifBlank { "pipe($ro, $ri, $h)" }).put("render", prev).put("fix", true), 90000).optString("out") }; log("BOB FIX OK") }
      }
    }
    if (out.isNotBlank()) Text(out, color = Lime, fontFamily = Mono, fontSize = 10.sp)
  }
}

@Composable private fun M04(log: (String) -> Unit) {
  val sc = rememberCoroutineScope()
  var str by remember { mutableFloatStateOf(0.65f) }
  var sdSt by remember { mutableStateOf("SD [DONE]\nEPIC · 0/4") }
  var dOn by remember { mutableStateOf(false) }; var dW by remember { mutableFloatStateOf(0.7f) }
  var lOn by remember { mutableStateOf(true) }; var lW by remember { mutableFloatStateOf(1.0f) }
  val sds = remember { mutableStateListOf("epiCRealism-naturalSinVAE.safetensors") }; var si by remember { mutableIntStateOf(0) }
  var sz by remember { mutableStateOf("512") }; var stp by remember { mutableStateOf("6") }; var cfg by remember { mutableStateOf("1.5") }
  var pr by remember { mutableStateOf("") }; var nm by remember { mutableStateOf("img") }
  var qJson by remember { mutableStateOf("{\n  \"pending\": [],\n  \"done\": [],\n  \"cur\": null\n}") }
  var galOpen by remember { mutableStateOf(false) }; var fold by remember { mutableStateOf("ВСЕ") }
  LaunchedEffect(Unit) {
    withContext(Dispatchers.IO) { DeckApi.getJson("/api/sd/status", 2500) }?.let {
      sdSt = "SD [${it.optString("stage", "IDLE")}]\n${it.optInt("cur")}/${it.optInt("total", 4)} · ${it.optDouble("elapsed").toInt()}с"
    }
    val arr = withContext(Dispatchers.IO) { DeckApi.getJson("/api/sys/storage", 3000)?.optJSONObject("cats")?.optJSONArray("sd") }
    if (arr != null) {
      val l = (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("name") }.filter { it.isNotEmpty() }
      if (l.isNotEmpty()) { sds.clear(); sds.addAll(l) }
    }
  }
  Column(Modifier.fillMaxWidth().background(Panel).padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      CutBtn("ФОТО С ТЕЛЕФОНА", Amber, Amber, Modifier.weight(1f)) { log("РЕФ В WEB-РЕЖИМЕ") }
      CutBtn("СБРОС ФОТО", AmberDim, Amber) { str = 0.65f; log("СБРОС") }
    }
    Text("Режим: с нуля (txt2img) · STRENGTH %.2f".format(str), color = Cyan, fontFamily = Mono, fontSize = 10.sp)
    Slider(str, { str = it }, valueRange = 0.2f..0.95f)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      CutBtn("ЭСКИЗ 384×1", AmberDim, Amber, Modifier.weight(1f)) { sz = "384"; stp = "1"; cfg = "1.0" }
      CutBtn("АВАТАР 512×2", AmberDim, Amber, Modifier.weight(1f)) { sz = "512"; stp = "2"; cfg = "1.0" }
      CutBtn("ДЕТАЛЬ 512×3", AmberDim, Amber, Modifier.weight(1f)) { sz = "512"; stp = "3"; cfg = "1.0" }
    }
    CutBtn("ПРОМПТ ИЗ ЧАТА", AmberDim, Amber, Modifier.fillMaxWidth()) { log("ВСТАВЬТЕ ИЗ 02") }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      listOf("TURBO", "EPIC", "DREAM", "ANIME").forEach { b -> CutBtn(b, AmberDim, Amber, Modifier.weight(1f)) { sc.launch(Dispatchers.IO) { DeckApi.postJson("/api/sd/switch", JSONObject().put("base", b.lowercase())) }; log("BASE $b") } }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
      listOf("BOOK", "GHOST", "ONLINE").forEach { b -> CutBtn(b, AmberDim, Amber, Modifier.weight(1f)) { sc.launch(Dispatchers.IO) { DeckApi.postJson("/api/sd/switch", JSONObject().put("base", b.lowercase())) }; log("BASE $b") } }
      Box(Modifier.weight(1.2f).background(Color(0xFF090C0E)).border(1.dp, Cyan).padding(4.dp)) { Text(sdSt, color = Cyan, fontFamily = Mono, fontSize = 8.sp, lineHeight = 10.sp) }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      CutBtn(if (dOn) "✓" else " ", AmberDim, Ink) { dOn = !dOn }; Text("add_detail", color = Ink, fontFamily = Mono, fontSize = 9.sp)
      Slider(dW, { dW = it }, valueRange = 0f..1.2f, modifier = Modifier.weight(1f)); Text("%.1f".format(dW), color = Lime, fontFamily = Mono, fontSize = 9.sp)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      CutBtn(if (lOn) "✓" else " ", AmberDim, Ink) { lOn = !lOn }; Text("lcm-sdv1-5", color = Ink, fontFamily = Mono, fontSize = 9.sp)
      Slider(lW, { lW = it }, valueRange = 0f..1.2f, modifier = Modifier.weight(1f)); Text("%.1f".format(lW), color = Lime, fontFamily = Mono, fontSize = 9.sp)
    }
    CutBtn("${sds.getOrElse(si) { "" }} ⌄", AmberDim, Ink, Modifier.fillMaxWidth()) { si = (si + 1) % sds.size }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      DeckField(sz, { sz = it }, "512", Modifier.weight(1f)); DeckField(stp, { stp = it }, "6", Modifier.weight(1f)); DeckField(cfg, { cfg = it }, "1.5", Modifier.weight(1f))
    }
    DeckField(pr, { pr = it }, "Промпт на английском", Modifier.fillMaxWidth())
    CutBtn("БАТЧ ПО СТРОКАМ", Amber, Amber) {
      val ls = pr.lines().map { it.trim() }.filter { it.isNotEmpty() }
      sc.launch(Dispatchers.IO) { ls.forEach { DeckApi.postJson("/api/chat", JSONObject().put("prompt", "/draw $it").put("profile", "general")) }; withContext(Dispatchers.Main) { log("БАТЧ: ${ls.size}") } }
    }
    DeckField(nm, { nm = it }, "img", Modifier.fillMaxWidth())
    CutBtn("В ОЧЕРЕДЬ DRAW.SH", Amber, Amber, Modifier.fillMaxWidth()) {
      sc.launch { qJson = withContext(Dispatchers.IO) { DeckApi.postJson("/api/draw", JSONObject().put("prompt", pr).put("name", nm).put("sd_model", "").put("size", sz).put("steps", stp).put("cfg", cfg)).toString(2) }; log("QUEUED") }
    }
    Box(Modifier.fillMaxWidth().background(Color(0xFF090C0E)).border(1.dp, AmberDim).padding(8.dp)) { Text(qJson, color = Ink, fontFamily = Mono, fontSize = 10.sp) }
    CutBtn(if (galOpen) "СКРЫТЬ КАРТИНКИ [ - ]" else "ПОКАЗАТЬ КАРТИНКИ [ + ]", AmberDim, Amber, Modifier.fillMaxWidth()) { galOpen = !galOpen }
    if (galOpen) GalleryExactBlock(fold, { fold = it; log("ПАПКА: $it") }, log)
    CutBtn("GIF ИЗ КАДРА", Cyan, Cyan) { sc.launch { qJson = withContext(Dispatchers.IO) { DeckApi.postJson("/api/sd/gif").toString(2) }; log("GIF ЗАПУЩЕН") } }
  }
}
@Composable private fun M05(log: (String) -> Unit) {
  val sc = rememberCoroutineScope()
  var flt by remember { mutableStateOf("ALL") }
  var sum by remember { mutableStateOf("ДИСК --/-- ГБ") }
  var grps by remember { mutableStateOf<Map<String, List<Pair<String, Double>>>>(emptyMap()) }
  fun reload() = sc.launch {
    val j = withContext(Dispatchers.IO) { DeckApi.getJson("/api/sys/storage", 4000) } ?: return@launch
    sum = "ДИСК %.1f/%.1f ГБ · ОЗУ %.1f ГБ".format(j.optDouble("df"), j.optDouble("dt"), j.optDouble("rf"))
    val c = j.optJSONObject("cats")
    grps = listOf("llm", "sd", "lora", "tts", "ai-out").associateWith { k ->
      val a = c?.optJSONArray(k) ?: org.json.JSONArray()
      (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let { o -> o.optString("name") to o.optDouble("mb") } }
    }
    log("ФАЙЛЫ OK")
  }
  LaunchedEffect(Unit) { reload() }
  Column(Modifier.fillMaxWidth().background(Panel).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    CutBtn("ОБНОВИТЬ ФАЙЛЫ", AmberDim, Amber, Modifier.fillMaxWidth()) { reload() }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      listOf("ALL" to "ВСЕ", "stl" to "STL", "png" to "PNG", "wav" to "WAV").forEach { (k, lb) ->
        CutBtn(lb, if (flt == k) Cyan else AmberDim, Amber, Modifier.weight(1f)) { flt = k }
      }
    }
    Text(sum, color = Cyan, fontFamily = Mono, fontSize = 9.sp)
    grps.forEach { (k, raw) ->
      val ls = raw.filter { flt == "ALL" || it.first.endsWith(".$flt", true) }
      Text("[${k.uppercase()}] (%.1f МБ)".format(ls.sumOf { it.second }), color = Amber, fontFamily = Mono, fontSize = 10.sp)
      ls.forEach { (nm, mb) ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          Text("• $nm — $mb МБ", color = Ink, fontFamily = Mono, fontSize = 9.sp, modifier = Modifier.weight(1f))
          if (k == "lora" || k == "ai-out") CutBtn("×", Danger, Danger) {
            sc.launch(Dispatchers.IO) { DeckApi.postJson("/api/sys/rm?cat=$k&name=" + DeckApi.enc(nm)); reload() }
          }
        }
      }
    }
  }
}
@Composable private fun M06(log: (String) -> Unit) {
  val sc = rememberCoroutineScope()
  Column(Modifier.fillMaxWidth().background(Panel).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      listOf("DECK", "SCAN", "CORP", "CRT").forEach { s -> CutBtn(s, AmberDim, Amber, Modifier.weight(1f)) { log(s) } }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      listOf("MAJOR", "FUI", "PAPER").forEach { s -> CutBtn(s, AmberDim, Amber, Modifier.weight(1f)) { log(s) } }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      CutBtn("IRINA (Ж)", AmberDim, Amber, Modifier.weight(1f)) {
        sc.launch(Dispatchers.IO) { DeckApi.postJson("/api/avatar/select", JSONObject().put("who", "irina")) }; log("IRINA")
      }
      CutBtn("RUSLAN (М)", AmberDim, Amber, Modifier.weight(1f)) {
        sc.launch(Dispatchers.IO) { DeckApi.postJson("/api/avatar/select", JSONObject().put("who", "ruslan")) }; log("RUSLAN")
      }
    }
  }
}
@Composable private fun M07(log: (String) -> Unit) {
  val sc = rememberCoroutineScope()
  var q by remember { mutableStateOf("") }; var r by remember { mutableStateOf("") }
  val go: (String) -> Unit = { t -> q = t; sc.launch { r = withContext(Dispatchers.IO) { DeckApi.getRaw("/api/sys/search?cat=lora&q=" + DeckApi.enc(t)).orEmpty() }; log("HF OK") } }
  Column(Modifier.fillMaxWidth().background(Panel).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      DeckField(q, { q = it }, "LoRA, SD, GGUF...", Modifier.weight(1f))
      CutBtn("НАЙТИ", Amber, Amber) { go(q) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      listOf("DETAIL", "ANIME", "LIGHTING").forEach { CutBtn(it, AmberDim, Amber) { go(it.lowercase()) } }
    }
    if (r.isNotBlank()) Text(r.take(2500), color = Cyan, fontFamily = Mono, fontSize = 10.sp)
  }
}
@Composable private fun M08(log: (String) -> Unit) {
  val sc = rememberCoroutineScope()
  var st by remember { mutableStateOf(true) }; var u by remember { mutableStateOf("") }; var p by remember { mutableStateOf("") }
  val go: (String) -> Unit = { t -> if (t.isNotBlank()) { u = t; sc.launch { p = withContext(Dispatchers.IO) { DeckApi.getRaw("/api/web/view?mode=${if (st) "deck" else "orig"}&url=" + DeckApi.enc(t)).orEmpty() }; log("WEB OK") } } }
  Column(Modifier.fillMaxWidth().background(Panel).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      CutBtn(if (st) "СТИЛЬ" else "ОРИГ.", Cyan, Cyan) { st = !st; go(u) }
      DeckField(u, { u = it }, "сайт или файл", Modifier.weight(1f))
      CutBtn("ОТКРЫТЬ", Amber, Amber) { go(u) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      listOf("HF SD" to "sd", "HF LORA" to "lora", "HF GGUF" to "gguf").forEach { (lb, k) -> CutBtn(lb, AmberDim, Amber) { go(k) } }
    }
    if (p.isNotBlank()) Text(p.take(2500), color = Ink, fontFamily = Mono, fontSize = 10.sp)
  }
}
@Composable private fun M09(log: (String) -> Unit) {
  val sc = rememberCoroutineScope()
  var cmd by remember { mutableStateOf("") }; var out by remember { mutableStateOf("") }
  val run: (String) -> Unit = { c -> if (c.isNotBlank()) { cmd = c; sc.launch { val r = withContext(Dispatchers.IO) { DeckApi.postJson("/api/sys/sh", JSONObject().put("cmd", c), 26000) }; out = r.optString("out").ifBlank { r.optString("output") }.ifBlank { r.toString(2) }; log("SH OK") } } }
  Column(Modifier.fillMaxWidth().background(Panel).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      DeckField(cmd, { cmd = it }, "Команда bash", Modifier.weight(1f))
      CutBtn("ПУСК", Cyan, Cyan) { run(cmd) }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      CutBtn("CHECK", AmberDim, Amber, Modifier.weight(1f)) { run("~/bin/deck-check") }
      CutBtn("ВОССТ.", AmberDim, Amber, Modifier.weight(1f)) { run("~/bin/deck-check --fix") }
      CutBtn("ДИСК", AmberDim, Amber, Modifier.weight(1f)) { run("df -h ~ && free -h") }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      CutBtn("ЛОГИ", AmberDim, Amber, Modifier.weight(1f)) { run("tail -n 20 ~/hub.log") }
      CutBtn("СТОП SD", AmberDim, Amber, Modifier.weight(1f)) { run("pkill -f sd-cli || echo IDLE") }
      CutBtn("БЭКАП", AmberDim, Amber, Modifier.weight(1f)) { run("ls -lh ~/storage/downloads/ai-deck-backup.tar.gz") }
    }
    if (out.isNotBlank()) Text(out, color = Lime, fontFamily = Mono, fontSize = 10.sp)
