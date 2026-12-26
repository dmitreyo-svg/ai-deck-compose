package local.aideck.compose
import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.webkit.WebView
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.URL

class DeckState(
  val ctx: Context,
  val sc: CoroutineScope
) {
  val sp = ctx.getSharedPreferences("aideck_v3", 0)
  val ids = listOf(
    "01", "02", "03", "04", "05",
    "06", "07", "08", "09"
  )
  var st by mutableStateOf("ГОТОВ")
  var badge by mutableStateOf("--G · --°C")
  var llms by mutableStateOf(listOf<String>())
  var selLlm by mutableStateOf("")
  var sds by mutableStateOf(listOf<String>())
  var selSd by mutableStateOf(
    sp.getString("sdm", "") ?: ""
  )
  var skin by mutableStateOf(
    sp.getString("skin", "DECK") ?: "DECK"
  )
  var ttsOn by mutableStateOf(true)
  var vWho by mutableStateOf("Ирина (ж)")
  var prof by mutableStateOf("Чат")
  var prompt by mutableStateOf("")
  var reply by mutableStateOf("")
  var bobCode by mutableStateOf("")
  var bobOut by mutableStateOf("")
  var drawP by mutableStateOf("")
  var files by mutableStateOf(listOf<String>())
  var fExt by mutableStateOf("all")
  var pvName by mutableStateOf("")
  var pvBmp by mutableStateOf<Bitmap?>(null)
  var mp by mutableStateOf<MediaPlayer?>(null)
  var hfQ by mutableStateOf("")
  var hfCat by mutableStateOf("lora")
  var hfRes by mutableStateOf(listOf<String>())
  var webUrl by mutableStateOf("https://google.com")
  var styled by mutableStateOf(true)
  var wRef by mutableStateOf<WebView?>(null)
  var shCmd by mutableStateOf("")
  var shOut by mutableStateOf("")
  var vDown by mutableStateOf(false)
  var rms by mutableFloatStateOf(0f)
  var crtOff by mutableStateOf(false)
  var avBmp by mutableStateOf<Bitmap?>(null)
  var folded by mutableStateOf(
    ids.filter {
      sp.getBoolean("f_$it", it != "04")
    }.toSet()
  )
  lateinit var voice: NativeVoice

  fun tog(k: String) {
    folded = if (k in folded) folded - k else folded + k
    sp.edit().putBoolean("f_$k", k in folded).apply()
  }

  fun bg(k: String) =
    if (k in folded) "[ + ]" else "[ - ]"

  fun shortM(v: String): String {
    val n = v.substringAfterLast('/')
      .substringBeforeLast('.')
    if (n.isEmpty()) return "--"
    if (n.startsWith("online", true)) return "ONLINE"
    return n.take(9).uppercase()
  }

  fun cleanTts(raw: String): String {
    val dot = RegexOption.DOT_MATCHES_ALL
    val ciDot = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    var t = raw
      .replace(Regex("<think>.*?</think>", ciDot), " ")
      .replace(Regex("<think>[^\\n]*", RegexOption.IGNORE_CASE), " ")
      .replace(Regex("```.*?```", dot), " ")
      .replace(Regex("`([^`\\n]+)`"), "$1")
      .replace(Regex("\\[([^\\]]+)]\\([^\\x29]+\\)"), "$1")
      .replace(Regex("\\[?DRAW:[^\\]\\n]*\\]?"), " ")
      .replace(Regex("https?://\\S+"), " ")
      .replace(Regex("[*_#>|~]+"), " ")
      .replace(Regex("^\\s*[-–—•]+\\s*"), "")
      .replace(Regex("\\s+"), " ").trim()
    val lead = Regex(
      "^(конечно|хорошо|да|привет|вот|итак)[!,.\\s—-]+",
      RegexOption.IGNORE_CASE
    )
    while (lead.containsMatchIn(t)) {
      t = lead.replace(t, "").trim()
    }
    val out = t.split(Regex("(?<=[.!?])\\s+"))
      .take(2).joinToString(" ").take(220).trim()
    return out.ifEmpty { "Ответ готов." }
  }

  fun speak(raw: String) {
    if (!ttsOn) { st = "TTS OFF"; return }
    val q = cleanTts(raw)
    st = "TTS..."
    val onnx = if ("Руслан" in vWho)
      "ru_RU-ruslan-medium.onnx"
    else "ru_RU-irina-medium.onnx"
    sc.launch(Dispatchers.IO) {
      val b = JSONObject().put("text", q)
        .put("voice", onnx)
      val r = NativeApi.post("/api/tts", b, 60000)
      if (r == null || r.has("error")) {
        withContext(Dispatchers.Main) {
          st = "TTS ERR: ${r?.optString("error")?.take(16) ?: "NO RESP"}"
        }
        return@launch
      }
      val fn = r.optString("file").ifEmpty { "tts.wav" }
      val t = System.currentTimeMillis()
      val u = "${NativeApi.BASE}/files/$fn?t=$t"
      val f = java.io.File(ctx.cacheDir, "tts.wav")
      var ttsErr = ""
      val dl = runCatching {
        URL(u).openStream().use { inp ->
          f.outputStream().use { inp.copyTo(it) }
        }
        f.length() > 44L
      }.onFailure {
        ttsErr = it.javaClass.simpleName
      }.getOrDefault(false)
      if (!dl) {
        withContext(Dispatchers.Main) {
          st = if (ttsErr.isNotEmpty()) "TTS ERR: $ttsErr" else "TTS ПУСТОЙ WAV"
        }
        return@launch
      }
      withContext(Dispatchers.Main) {
        runCatching { mp?.release() }
        runCatching {
          val pl = MediaPlayer()
          pl.setAudioAttributes(
            android.media.AudioAttributes.Builder()
              .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
              .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
              .build()
          )
          pl.setOnErrorListener { _, what, extra ->
            st = "MP ERR: $what/$extra"
            true
          }
          pl.setOnCompletionListener {
            it.release()
            if (mp === it) {
              mp = null
              if (st == "ГОВОРИТ...") st = "ГОТОВ"
            }
          }
          java.io.FileInputStream(f).use { fis ->
            pl.setDataSource(fis.fd)
          }
          pl.prepare()
          pl.start()
          st = "ГОВОРИТ..."
          mp = pl
        }.onFailure {
          st = "AUDIO: ${it.message?.take(18)}"
        }
      }
    }
  }

  fun sendChat(txt: String) {
    val q = txt.trim()
    if (q.isEmpty()) return
    st = "ДУМАЕТ..."
    reply = "ИИ думает..."
    sc.launch(Dispatchers.IO) {
      val b = JSONObject()
        .put("prompt", q)
        .put("profile", "general")
        .put("image", "")
      val r = NativeApi.post(
        "/api/chat", b, trackChat = true
      )
      val o = r?.optString("reply")
        ?.ifEmpty { r.optString("error") }
        ?: "Остановлено."
      withContext(Dispatchers.Main) {
        reply = o
        st = "ГОТОВ"
        speak(o)
      }
    }
  }

  fun loadAvatar() {
    sc.launch(Dispatchers.IO) {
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

  fun closeApp() {
    (ctx as? Activity)?.finishAndRemoveTask()
  }
}
