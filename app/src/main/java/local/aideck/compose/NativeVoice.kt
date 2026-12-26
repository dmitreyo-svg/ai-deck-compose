package local.aideck.compose
import android.speech.RecognitionService
import android.content.Context
import android.content.Intent
import android.os.*
import android.speech.*
class NativeVoice(
  private val ctx: Context,
  private val onRms: (Float) -> Unit,
  private val onPart: (String) -> Unit,
  private val onDone: (String) -> Unit
) {
  private val h = Handler(Looper.getMainLooper())
  private var sr: SpeechRecognizer? = null
  private var sid = 0
  private var sent = false
  private var last = ""
  private var rmsAt = 0L
  fun start() = h.post {
    cancel()
    val id = ++sid; sent = false; last = ""
    val pm = android.Manifest.permission.RECORD_AUDIO
    val ok = ctx.checkSelfPermission(pm) ==
      android.content.pm.PackageManager.PERMISSION_GRANTED
    if (!ok) {
      (ctx as? android.app.Activity)
        ?.requestPermissions(arrayOf(pm), 71)
      onPart("НЕТ ДОСТУПА К МИКРОФОНУ")
      onDone(""); return@post
    }
    if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
      onPart("НЕТ STT СЕРВИСА"); onDone(""); return@post
    }
    val q = Intent(RecognitionService.SERVICE_INTERFACE)
    val svcs = ctx.packageManager.queryIntentServices(q, 0)
    val pick = svcs.firstOrNull {
      it.serviceInfo.packageName.contains("google")
    } ?: svcs.firstOrNull()
    val r = if (pick != null) {
      SpeechRecognizer.createSpeechRecognizer(
        ctx,
        android.content.ComponentName(
          pick.serviceInfo.packageName,
          pick.serviceInfo.name
        )
      )
    } else {
      SpeechRecognizer.createSpeechRecognizer(ctx)
    }
    sr = r
    r.setRecognitionListener(object : RecognitionListener {
      override fun onReadyForSpeech(p: Bundle?) { onPart("STT READY") }
      override fun onBeginningOfSpeech() {}
      override fun onBufferReceived(b: ByteArray?) {}
      override fun onEndOfSpeech() {}
      override fun onEvent(t: Int, p: Bundle?) {}
      override fun onRmsChanged(v: Float) {
        if (id != sid || sent) return
        val now = SystemClock.uptimeMillis()
        if (now - rmsAt < 45L) return
        rmsAt = now
        onRms(((v + 1f) / 6.5f).coerceIn(0f, 1f))
      }
      override fun onPartialResults(b: Bundle?) {
        if (id != sid) return
        val t = pick(b)
        if (t.isNotEmpty()) { last = t; onPart(t) }
      }
      override fun onResults(b: Bundle?) {
        if (id != sid || sent) return
        sent = true
        val t = pick(b).ifEmpty { last }
        kill(); onDone(t)
      }
      override fun onError(e: Int) {
        if (id != sid || sent) return
        sent = true; val fb = last; kill()
        if (fb.isEmpty()) onPart("STT ERR $e")
        onDone(fb)
      }
    })
    val k = RecognizerIntent.ACTION_RECOGNIZE_SPEECH
    val i = Intent(k)
      .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE,
        ctx.packageName)
      .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
      .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ru-RU")
      .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
      .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
    r.startListening(i)
  }
  fun stop() = h.post {
    val r = sr ?: return@post
    val id = sid
    runCatching { r.stopListening() }
    h.postDelayed({
      if (id == sid && !sent) {
        sent = true; val fb = last; kill(); onDone(fb)
      }
    }, 3500L)
  }
  fun cancel() = h.post {
    sid++; sent = true; last = ""; onRms(0f); kill()
  }
  private fun kill() {
    sr?.let {
      runCatching { it.cancel() }
      runCatching { it.destroy() }
    }
    sr = null
  }
  private fun pick(b: Bundle?): String {
    val r = b?.getStringArrayList(
      SpeechRecognizer.RESULTS_RECOGNITION
    )?.firstOrNull()?.trim().orEmpty()
    if (r.isNotEmpty()) return r
    return b?.getStringArrayList(
      "android.speech.extra.UNSTABLE_TEXT"
    )?.joinToString(" ")?.trim().orEmpty()
  }
}
