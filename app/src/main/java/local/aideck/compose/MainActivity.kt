package local.aideck.compose
import android.content.Intent
import android.media.MediaPlayer
import android.os.Bundle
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

@Composable private fun M08(log: (String) -> Unit) {
 val sc = rememberCoroutineScope(); var u by remember { mutableStateOf("") }; var r by remember { mutableStateOf("") }
 Column(Modifier.fillMaxSize().background(Panel).border(1.dp, AmberDim).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) { OutlinedTextField(u, { u = it }, Modifier.weight(1f), placeholder = { Text("Target") }); Btn("ОТКРЫТЬ", Cyan, Cyan) { sc.launch { r = withContext(Dispatchers.IO) { DeckApi.getRaw("/api/web/view?url=" + DeckApi.enc(u)).orEmpty() }; log("WEB OK") } } }
  LazyColumn(Modifier.weight(1f).fillMaxWidth().background(Well).padding(6.dp)) { item { Text(r.take(4000), color = Ink, fontFamily = Mono, fontSize = 10.sp) } }
 }
}
@Composable private fun M09(log: (String) -> Unit) {
 val sc = rememberCoroutineScope(); var cmd by remember { mutableStateOf("~/bin/deck-check") }; var out by remember { mutableStateOf("") }
 val run: (String) -> Unit = { c -> sc.launch { val r = withContext(Dispatchers.IO) { DeckApi.postJson("/api/sys/sh", JSONObject().put("cmd", c), 26000) }; out = r.optString("out").ifBlank { r.optString("output") }.ifBlank { r.toString(2) }; log("SH OK") } }
 Column(Modifier.fillMaxSize().background(Panel).border(1.dp, AmberDim).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) { OutlinedTextField(cmd, { cmd = it }, Modifier.weight(1f)); Btn("ПУСК", Cyan, Cyan) { run(cmd) } }
  Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { Btn("CHECK", AmberDim, Amber) { run("~/bin/deck-check") }; Btn("ВОССТ.", AmberDim, Amber) { run("~/bin/deck-check --fix") }; Btn("ДИСК", AmberDim, Amber) { run("df -h ~ && free -h") } }
  LazyColumn(Modifier.weight(1f).fillMaxWidth().background(Well).padding(6.dp)) { item { Text(out, color = Lime, fontFamily = Mono, fontSize = 10.sp) } }
 }
}
