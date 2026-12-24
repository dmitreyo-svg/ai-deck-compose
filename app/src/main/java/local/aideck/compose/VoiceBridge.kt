package local.aideck.compose
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.*
import android.speech.*
import android.view.HapticFeedbackConstants
import android.webkit.*
import androidx.core.content.ContextCompat
import org.json.JSONObject
class VoiceBridge(private val web: WebView, private val askMic: () -> Unit) {
  private val h = Handler(Looper.getMainLooper())
  private var sr: SpeechRecognizer? = null
  private var sessionId = 0
  private var delivered = false
  private var lastPartial = ""
  private var lastRmsAt = 0L
  @JavascriptInterface fun start() = h.post {
    if (ContextCompat.checkSelfPermission(web.context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
      emit("__voiceDeny", ""); askMic(); return@post
    }
    web.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    destroyNow()
    val sid = ++sessionId; delivered = false; lastPartial = ""
    if (!SpeechRecognizer.isRecognitionAvailable(web.context)) { emit("__voiceText", ""); return@post }
    val r = SpeechRecognizer.createSpeechRecognizer(web.context).also { sr = it }
    r.setRecognitionListener(object : RecognitionListener {
      override fun onReadyForSpeech(p: Bundle?) {}
      override fun onBeginningOfSpeech() {}
      override fun onRmsChanged(v: Float) {
        if (sid != sessionId || delivered) return
        val now = SystemClock.uptimeMillis()
        if (now - lastRmsAt < 45L) return
        lastRmsAt = now
        val n = ((v + 2f) / 12f).coerceIn(0f, 1f)
        web.evaluateJavascript("window.__voiceRms&&window.__voiceRms($n)", null)
      }
      override fun onBufferReceived(b: ByteArray?) {}
      override fun onEndOfSpeech() {}
      override fun onEvent(t: Int, p: Bundle?) {}
      override fun onError(e: Int) {
        if (sid != sessionId || delivered) return
        delivered = true; val fb = lastPartial; destroyNow(); emit("__voiceText", fb)
      }
      override fun onPartialResults(b: Bundle?) {
        if (sid != sessionId) return
        val t = best(b); if (t.isNotEmpty()) { lastPartial = t; emit("__voicePartial", t) }
      }
      override fun onResults(b: Bundle?) {
        if (sid != sessionId || delivered) return
        delivered = true; val t = best(b).ifEmpty { lastPartial }; destroyNow(); emit("__voiceText", t)
      }
    })
    val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
      .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
      .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
      .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
      .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
    r.startListening(i)
  }
  @JavascriptInterface fun stop() = h.post {
    web.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    val r = sr ?: return@post; val sid = sessionId
    runCatching { r.stopListening() }
    h.postDelayed({ if (sid == sessionId && !delivered) { delivered = true; val fb = lastPartial; destroyNow(); emit("__voiceText", fb) } }, 1100L)
  }
  @JavascriptInterface fun cancel() = h.post { sessionId++; delivered = true; lastPartial = ""; destroyNow() }
  private fun destroyNow() { sr?.let { runCatching { it.cancel() }; runCatching { it.destroy() } }; sr = null }
  private fun best(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
  private fun emit(fn: String, t: String) { web.evaluateJavascript("window.$fn&&window.$fn(${JSONObject.quote(t)})", null) }
  @JavascriptInterface fun exit() = h.post {
    sessionId++; delivered = true; lastPartial = ""; destroyNow()
    val act = (web.context as? android.content.ContextWrapper)?.let {
      var c: android.content.Context? = it
      while (c is android.content.ContextWrapper && c !is android.app.Activity) c = c.baseContext
      c as? android.app.Activity
    }
    act?.finishAndRemoveTask()
  }
}
