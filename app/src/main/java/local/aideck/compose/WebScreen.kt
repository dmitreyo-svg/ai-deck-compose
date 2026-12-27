package local.aideck.compose
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.*
import java.net.URLEncoder
import kotlinx.coroutines.*

object WebNav {
  var open by mutableStateOf(false)
  var url by mutableStateOf("https://huggingface.co")
}

fun openCustomTab(ctx: android.content.Context, rawUrl: String) {
  val u = Uri.parse(rawUrl)
  val i = Intent(Intent.ACTION_VIEW, u).apply {
    putExtras(Bundle().apply { putBinder("android.support.customtabs.extra.SESSION", null) })
    putExtra("android.support.customtabs.extra.TOOLBAR_COLOR", 0xFF0A0C0E.toInt())
    putExtra("android.support.customtabs.extra.EXTRA_ENABLE_INSTANT_APPS", true)
    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT)
    addFlags(Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
    putExtras(Bundle())
  }
  runCatching { ctx.startActivity(i) }
}
@Composable
fun WebWindow(d: DeckState, onClose: () -> Unit) {
  var mode by remember { mutableStateOf("text") }
  val isLand = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
  var title by remember { mutableStateOf("") }
  var body by remember { mutableStateOf("") }
  var links by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
  var st by remember { mutableStateOf("ГОТОВО") }
  var back by remember { mutableStateOf<List<String>>(emptyList()) }
  var drag by remember { mutableFloatStateOf(0f) }

  val loadPage: (String, Boolean) -> Unit = { raw, push ->
    val q = raw.trim()
    if (push && WebNav.url.isNotBlank() && WebNav.url != q) back = (back + WebNav.url).takeLast(12)
    WebNav.url = q
    st = "ЗАГРУЗКА..."
    d.sc.launch(Dispatchers.IO) {
      val enc = URLEncoder.encode(q, "UTF-8")
      val r = NativeApi.get("/api/reader?url=$enc", 15000)
      val arr = r?.optJSONArray("links")
      val ls = if (arr == null) emptyList() else (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val lb = o.optString("text"); val hr = o.optString("href")
        if (lb.isNotEmpty() && hr.isNotEmpty()) lb to hr else null
      }
      withContext(Dispatchers.Main) {
        val er = r?.optString("error").orEmpty()
        if (er.isNotEmpty()) st = "ERR: ${er.take(32)}" else {
          title = r?.optString("title").orEmpty()
          body = r?.optString("text").orEmpty().ifEmpty { "Пусто" }
          links = ls
          st = "ССЫЛОК: ${ls.size}"
        }
      }
    }
  }
  LaunchedEffect(Unit) { if (body.isEmpty()) loadPage(WebNav.url, false) }
  Column(
    Modifier.fillMaxSize().background(Color(0xFF0A0C0E))
      .statusBarsPadding().navigationBarsPadding().padding(horizontal = if (isLand) 12.dp else 8.dp, vertical = if (isLand) 4.dp else 8.dp)
      .pointerInput(mode) {
        detectHorizontalDragGestures(
          onDragStart = { drag = 0f },
          onHorizontalDrag = { _, dx -> drag += dx },
          onDragEnd = {
            if (drag < -110f && mode == "text") mode = "links"
            else if (drag > 110f) { if (mode == "links") mode = "text" else onClose() }
          }
        )
      },
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
      DeckKey("ДЕКА", Modifier.weight(0.75f), DkBrd, DkTxt) { onClose() }
      DeckKey("СЛ.", Modifier.weight(0.55f), DkCyn, DkCyn) { WebNav.open = false; SlicerNav.open = true }
      DeckKey("←") { back.lastOrNull()?.let { back = back.dropLast(1); loadPage(it, false) } }
      DeckKey("↻") { loadPage(WebNav.url, false) }
      val clipCtx = androidx.compose.ui.platform.LocalContext.current
      DeckKey("КОП.") {
        val cm = clipCtx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("url", WebNav.url))
      }
      DeckKey("БРАУЗЕР ↗", Modifier.weight(1f), DkAmb, DkAmb) {
        val u = WebNav.url.trim()
        val full = if (u.startsWith("http")) u else "https://google.com" + "/search?q=" + URLEncoder.encode(u, "UTF-8")
        openCustomTab(d.ctx, full)
      }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
      DeckKey("ТЕКСТ", Modifier.weight(1f), if (mode == "text") DkCyn else DkBrd, if (mode == "text") DkCyn else DkMut) { mode = "text" }
      DeckKey("ССЫЛКИ (${links.size})", Modifier.weight(1f), if (mode == "links") DkCyn else DkBrd, if (mode == "links") DkCyn else DkMut) { mode = "links" }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
      OutlinedTextField(value = WebNav.url, onValueChange = { WebNav.url = it }, modifier = Modifier.weight(1f), singleLine = true, textStyle = deckFieldStyle(), colors = deckFieldColors())
      DeckKey("ОТКР.", border = DkCyn, textCol = DkCyn) { loadPage(WebNav.url, true) }
    }
    Text(if (title.isNotEmpty()) "$title · $st" else st, color = DkAmb, fontFamily = Mono, fontSize = 8.sp, maxLines = 1)
    Column(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF0E1114)).border(1.dp, DkBrd).verticalScroll(rememberScrollState()).padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
      if (mode == "links") links.forEach { (lb, hr) ->
        Text("› $lb", color = DkCyn, fontFamily = Mono, fontSize = 9.sp, maxLines = 2, modifier = Modifier.fillMaxWidth().clickable { loadPage(hr, true) })
      } else Text(body, color = DkTxt, fontFamily = Mono, fontSize = 9.sp)
    }
  }
}
