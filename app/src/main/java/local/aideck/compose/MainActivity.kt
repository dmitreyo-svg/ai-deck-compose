package local.aideck.compose
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val k = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
    window.addFlags(k)
    runCatching {
      val h = "/data/data/com.termux/files/home"
      val i = Intent("com.termux.RUN_COMMAND")
        .setClassName(
          "com.termux",
          "com.termux.app.RunCommandService"
        )
        .putExtra(
          "com.termux.RUN_COMMAND_PATH",
          "$h/.shortcuts/ai-hub.sh"
        )
        .putExtra("com.termux.RUN_COMMAND_WORKDIR", h)
        .putExtra("com.termux.RUN_COMMAND_BACKGROUND", true)
      startService(i)
    }
    window.statusBarColor = 0xFFF5A623.toInt()
    androidx.core.view.WindowCompat
      .getInsetsController(window, window.decorView)
      .isAppearanceLightStatusBars = true
    setContent { NativeDeckScreen() }
  }
  @Deprecated("Deprecated in Java")
  override fun onActivityResult(
    requestCode: Int,
    resultCode: Int,
    data: Intent?
  ) {
    super.onActivityResult(requestCode, resultCode, data)
    if (requestCode == 72 && resultCode == RESULT_OK) {
      val txt = data?.getStringArrayListExtra(
        android.speech.RecognizerIntent.EXTRA_RESULTS
      )?.firstOrNull()?.trim().orEmpty()
      if (txt.isNotEmpty()) VoiceHook.onText?.invoke(txt)
    }
  }
}
object VoiceHook {
  var onText: ((String) -> Unit)? = null
}
