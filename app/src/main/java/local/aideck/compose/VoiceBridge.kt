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
class VoiceBridge(
  private val web: WebView,
  private val askMic: () -> Unit
) {
  private val h = Handler(Looper.getMainLooper())
  private var sr: SpeechRecognizer? = null
  @JavascriptInterface fun start() = h.post {
    if (ContextCompat.checkSelfPermission(web.context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
      emit("__voiceDeny", "")
      askMic()
      return@post
    }
    web.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    stopNow()
    val r = SpeechRecognizer.createSpeechRecognizer(web.context).also { sr = it }
    r.setRecognitionListener(object : RecognitionListener {
      override fun onReadyForSpeech(p: Bundle?) {}
      override fun onBeginningOfSpeech() {}
      override fun onRmsChanged(v: Float) { if (sid != sessionId || delivered) return; val now = SystemClock.uptimeMillis(); if (now - lastRmsAt < 45L) return; lastRmsAt = now; val n = ((v + 2f) / 12f).coerceIn(0f, 1f); web.evaluateJavascript("window.__voiceRms&&window.__voiceRms($n)", null) }
      override fun onBufferReceived(b: ByteArray?) {}
      override fun onEndOfSpeech() {}
      override fun onEvent(t: Int, p: Bundle?) {}
      override fun onError(e: Int) { emit("__voiceText", "") }
      override fun onPartialResults(b: Bundle?) { pick(b, "__voicePartial") }
      override fun onResults(b: Bundle?) { pick(b, "__voiceText") }
    })
    val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
      .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
      .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
    r.startListening(i)
  }
  @JavascriptInterface fun stop() = h.post {
    web.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    sr?.stopListening()
  }
  private fun stopNow() { sr?.destroy(); sr = null }
  private fun pick(b: Bundle?, fn: String) {
    val t = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
    emit(fn, t)
  }
  private fun emit(fn: String, t: String) {
    web.evaluateJavascript("window.$fn&&window.$fn(${JSONObject.quote(t)})", null)
  }
}
