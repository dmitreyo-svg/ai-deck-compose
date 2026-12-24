package local.aideck.compose
import android.Manifest
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.*
import android.net.Uri
import android.os.*
import android.util.Base64
import android.view.WindowManager
import android.webkit.*
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.*
import org.json.JSONObject
private fun startTermuxHub(ctx: Context) {
  runCatching {
    val i = Intent("com.termux.RUN_COMMAND")
      .setClassName("com.termux", "com.termux.app.RunCommandService")
      .putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/home/.shortcuts/ai-hub.sh")
      .putExtra("com.termux.RUN_COMMAND_WORKDIR", "/data/data/com.termux/files/home")
      .putExtra("com.termux.RUN_COMMAND_BACKGROUND", true)
    ctx.startService(i)
  }
}

private fun extractShare(ctx: Context, intent: Intent?): Pair<String, String>? {
  if (intent?.action != Intent.ACTION_SEND) return null
  val txt = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
  @Suppress("DEPRECATION")
  val uri = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
  val dataUrl = uri?.let { u ->
    runCatching {
      val bytes = ctx.contentResolver.openInputStream(u)?.use { it.readBytes() } ?: return@runCatching ""
      val mime = ctx.contentResolver.getType(u) ?: "image/jpeg"
      "data:$mime;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
    }.getOrDefault("")
  }.orEmpty()
  return if (txt.isNotEmpty() || dataUrl.isNotEmpty()) txt to dataUrl else null
}
class MainActivity : ComponentActivity() {
  private val pendingShare = mutableStateOf<Pair<String, String>?>(null)
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    pendingShare.value = extractShare(this, intent)
    setContent { HybridDeck(pendingShare) }
  }
  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    extractShare(this, intent)?.let { pendingShare.value = it }
  }
}
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun HybridDeck(shared: MutableState<Pair<String, String>?>) {
  val ctx = LocalContext.current
  val owner = LocalLifecycleOwner.current
  val scope = rememberCoroutineScope()
  var ready by remember { mutableStateOf(false) }
  var pageDone by remember { mutableStateOf(false) }
  var webRef by remember { mutableStateOf<WebView?>(null) }
  var fileCb by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
  val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
    fileCb?.onReceiveValue(uris.toTypedArray()); fileCb = null
  }
  val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
    val msg = if (ok) "Микрофон разрешён — удерживайте ГОЛОС" else "Нужен доступ к микрофону"
    Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
  }
  BackHandler(enabled = webRef?.canGoBack() == true) { webRef?.goBack() }
  LaunchedEffect(Unit) {
    var trig = false
    while (true) {
      val st = withContext(Dispatchers.IO) { DeckApi.getJson("/api/status", 1500) }
      if (st != null) { ready = true }
      else if (!trig) { trig = true; startTermuxHub(ctx) }
      delay(3000)
    }
  }
  DisposableEffect(owner) {
    val obs = LifecycleEventObserver { _, ev ->
      if (ev == Lifecycle.Event.ON_PAUSE) {
        webRef?.evaluateJavascript(
          "window.AndroidVoice?.cancel?.()", null)
      }
      if (ev == Lifecycle.Event.ON_RESUME) scope.launch {
        val st = withContext(Dispatchers.IO) { DeckApi.getJson("/api/status", 1200) }
        if (st == null) { startTermuxHub(ctx); ready = false; pageDone = false }
        else if (ready && webRef?.url.isNullOrEmpty()) webRef?.loadUrl(DeckApi.BASE)
      }
    }
    owner.lifecycle.addObserver(obs)
    onDispose { owner.lifecycle.removeObserver(obs) }
  }
  LaunchedEffect(pageDone, shared.value) {
    val item = shared.value ?: return@LaunchedEffect
    if (!pageDone) return@LaunchedEffect
    val js = "window.__shareIn&&window.__shareIn(${JSONObject.quote(item.first)},${JSONObject.quote(item.second)})"
    webRef?.evaluateJavascript(js, null)
    shared.value = null
  }
  Column(Modifier.fillMaxSize().background(Color(0xFF0B0E11)).windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
    if (ready) {
      AndroidView(modifier = Modifier.weight(1f).fillMaxWidth(), factory = { c ->
        WebView(c).apply {
          setBackgroundColor(0xFF0B0E11.toInt())
          settings.javaScriptEnabled = true; settings.domStorageEnabled = true
          settings.allowFileAccess = true; settings.allowContentAccess = true
          settings.cacheMode = WebSettings.LOAD_NO_CACHE
          settings.mediaPlaybackRequiresUserGesture = false
          webViewClient = object : WebViewClient() {
            override fun onPageFinished(v: WebView?, url: String?) { pageDone = true }
          }
          webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(v: WebView?, cb: ValueCallback<Array<Uri>>?, p: FileChooserParams?): Boolean {
              fileCb?.onReceiveValue(null); fileCb = cb; picker.launch("*/*"); return true
            }
          }
          setDownloadListener { u, _, cd, m, _ ->
            runCatching {
              val fn = URLUtil.guessFileName(u, cd, m)
              val req = DownloadManager.Request(Uri.parse(u)).setMimeType(m).setNotificationVisibility(1)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fn)
              (c.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
              Toast.makeText(c, "Сохранение: $fn", Toast.LENGTH_SHORT).show()
            }
          }
          addJavascriptInterface(VoiceBridge(this) { micPerm.launch(Manifest.permission.RECORD_AUDIO) }, "AndroidVoice")
          loadUrl(DeckApi.BASE); webRef = this
        }
      })
    } else {
      Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
        Text("ПОДКЛЮЧЕНИЕ К :8090...", color = Color(0xFF38D9C0), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
      }
    }
  }
}
