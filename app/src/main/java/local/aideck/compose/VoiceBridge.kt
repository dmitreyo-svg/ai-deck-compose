package local.aideck.compose
import android.content.Intent
import android.os.*
import android.speech.*
import android.webkit.*
class VoiceBridge(private val web: WebView) {
  private val h = Handler(Looper.getMainLooper())
  private var sr: SpeechRecognizer? = null
  @JavascriptInterface fun start() = h.post {
    stopNow()
    val r = SpeechRecognizer.createSpeechRecognizer(web.context).also { sr = it }
    r.setRecognitionListener(object : RecognitionListener {
      override fun onReadyForSpeech(p: Bundle?) {}
      override fun onBeginningOfSpeech() {}
      override fun onRmsChanged(v: Float) {}
      override fun onBufferReceived(b: ByteArray?) {}
      override fun onEndOfSpeech() {}
      override fun onEvent(t: Int, p: Bundle?) {}
      override fun onError(e: Int) { send("") }
      override fun onPartialResults(b: Bundle?) { pick(b) }
      override fun onResults(b: Bundle?) { pick(b) }
    })
    r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true))
  }
  @JavascriptInterface fun stop() = h.post { sr?.stopListening() }
  private fun stopNow() { sr?.destroy(); sr = null }
  private fun pick(b: Bundle?) { b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let(::send) }
  private fun send(t: String) {
    val q = org.json.JSONObject.quote(t)
    web.evaluateJavascript("window.__voiceText&&window.__voiceText($q)", null)
  }
}
