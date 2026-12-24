package local.aideck.compose
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.*
import android.net.Uri
import android.os.*
import android.webkit.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.*
private val Bg = Color(0xFF0B0E11)
private val Panel = Color(0xFF14181B)
private val Well = Color(0xFF0E1216)
private val Amber = Color(0xFFD99A26)
private val AmberDim = Color(0xFF5C4316)
private val Cyan = Color(0xFF38D9C0)
private val Mono = FontFamily.Monospace

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    setContent { HybridDeck() }
  }
}
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun HybridDeck() {
  val ctx = LocalContext.current
  var badge by remember { mutableStateOf("--G · --°C · --%") }
  var warn by remember { mutableStateOf(false) }
  var ready by remember { mutableStateOf(false) }
  var allOpen by remember { mutableStateOf(false) }
  var webRef by remember { mutableStateOf<WebView?>(null) }
  var fileCb by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
  val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
    fileCb?.onReceiveValue(uris.toTypedArray()); fileCb = null
  }
  androidx.activity.compose.BackHandler(enabled = webRef?.canGoBack() == true) { webRef?.goBack() }
  LaunchedEffect(Unit) {
    var trig = false
    while (true) {
      val st = withContext(Dispatchers.IO) { DeckApi.getJson("/api/status", 1500) }
      if (st != null) {
        ready = true
        val m = st.optJSONObject("mem")
        val rf = if (st.has("rf")) st.optDouble("rf", -1.0) else (m?.optDouble("avail", -1.0) ?: -1.0)
        val bt = if (st.has("bt")) st.optDouble("bt", -1.0) else st.optDouble("temp", -1.0)
        val bp = st.optInt("bp", -1)
        if (rf >= 0) { warn = rf < 2.6 || bt >= 40.0; badge = "%.1fG · %.0f°C · %s".format(rf, bt, if (bp >= 0) "$bp%" else "--%") }
      } else if (!trig) {
        trig = true; warn = true; badge = "TERMUX..."
        runCatching { ctx.startService(Intent("com.termux.RUN_COMMAND").setClassName("com.termux", "com.termux.app.RunCommandService").putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/home/.shortcuts/ai-hub.sh").putExtra("com.termux.RUN_COMMAND_WORKDIR", "/data/data/com.termux/files/home").putExtra("com.termux.RUN_COMMAND_BACKGROUND", true)) }
      }
      delay(3000)
    }
  }
  Column(Modifier.fillMaxSize().background(Bg).windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
    if (ready) {
      AndroidView(modifier = Modifier.weight(1f).fillMaxWidth(), factory = { c ->
        WebView(c).apply {
          setBackgroundColor(0xFF0B0E11.toInt())
          settings.javaScriptEnabled = true; settings.domStorageEnabled = true
          settings.allowFileAccess = true; settings.allowContentAccess = true
          settings.cacheMode = WebSettings.LOAD_NO_CACHE
          settings.mediaPlaybackRequiresUserGesture = false
          webViewClient = WebViewClient()
          webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(v: WebView?, cb: ValueCallback<Array<Uri>>?, p: FileChooserParams?): Boolean {
              fileCb?.onReceiveValue(null); fileCb = cb; picker.launch("*/*"); return true
            }
          }
          setDownloadListener { u, _, cd, m, _ ->
            runCatching {
              val req = DownloadManager.Request(Uri.parse(u)).setMimeType(m).setNotificationVisibility(1)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, URLUtil.guessFileName(u, cd, m))
              (c.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
              android.widget.Toast.makeText(c, "Сохранение: " + URLUtil.guessFileName(u, cd, m), android.widget.Toast.LENGTH_SHORT).show()
            }
          }
          addJavascriptInterface(VoiceBridge(this), "AndroidVoice")
          loadUrl(DeckApi.BASE); webRef = this
        }
      })
    } else {
      Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { Text("ПОДКЛЮЧЕНИЕ К :8090...", color = Cyan, fontFamily = Mono, fontSize = 12.sp) }
    }
  }
}
