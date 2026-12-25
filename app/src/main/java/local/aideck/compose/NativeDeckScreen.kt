package local.aideck.compose
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

@Composable
fun NativeDeckScreen() {
  val ctx = LocalContext.current
  val sc = rememberCoroutineScope()
  val d = remember { DeckState(ctx, sc) }
  d.voice = remember {
    NativeVoice(
      ctx = ctx,
      onRms = { d.rms = it },
      onPart = {
        if (it.startsWith("STT ") || it.startsWith("НЕТ ")) {
          d.st = it
          if (it.startsWith("STT ERR") || it.startsWith("НЕТ STT")) {
            runCatching {
              val ri = android.content.Intent(
                android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH
              ).putExtra(
                android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
              ).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
              (ctx as? android.app.Activity)?.startActivityForResult(ri, 72)
            }
          }
        } else if (it.isNotEmpty()) {
          d.prompt = it
        }
      },
      onDone = {
        d.vDown = false
        d.rms = 0f
        if (it.isNotEmpty()) {
          d.prompt = it
          d.sendChat(it)
        } else if (!d.st.startsWith("STT ") && !d.st.startsWith("НЕТ ")) {
          d.st = "ГОТОВ"
        }
      }
    )
  }
  DisposableEffect(Unit) {
    VoiceHook.onText = { txt ->
      d.vDown = false
      d.rms = 0f
      d.prompt = txt
      d.sendChat(txt)
    }
    onDispose {
      VoiceHook.onText = null
      d.voice.cancel()
      NativeApi.cancelChat()
      runCatching { d.mp?.release() }
    }
  }
  LaunchedEffect(Unit) {
    d.loadAvatar()
    while (true) {
      val j = withContext(Dispatchers.IO) {
        NativeApi.get("/api/status", 1800)
      }
      if (j != null) {
        val m = j.optJSONObject("mem")
        val av = m?.optDouble("avail") ?: 0.0
        val tp = j.optString("temp", "--")
        val dk = j.optString("disk", "--")
        d.badge = "${av}G · ${tp}°C · ${dk}%"
        j.optJSONArray("llms")?.let { la ->
          d.llms = (0 until la.length()).map {
            la.getString(it)
          }
        }
        if (d.selLlm.isEmpty()) {
          d.selLlm = j.optString("sel")
        }
        j.optJSONArray("sds")?.let { sa ->
          d.sds = (0 until sa.length()).map {
            sa.getString(it)
          }
        }
      }

        val sg = NativeApi.get("/api/sys/storage", 1800)
        if (sg != null && sg.has("rf")) {
          val rf = sg.optDouble("rf", 0.0)
          val ps = mutableListOf(
            "%.1fG".format(java.util.Locale.US, rf)
          )
          if (sg.has("bt") && !sg.isNull("bt")) {
            ps.add("${kotlin.math.round(sg.optDouble("bt")).toInt()}°C")
          }
          if (sg.has("bp") && !sg.isNull("bp")) {
            ps.add("${sg.optInt("bp")}%")
          }
          withContext(Dispatchers.Main) {
            d.badge = ps.joinToString(" · ")
          }
        }
      delay(3000)
    }
  }
  val crtAnim = remember { Animatable(0f) }
  val crt = crtAnim.value
  LaunchedEffect(d.crtOff) {
    if (d.crtOff) {
      crtAnim.snapTo(0f)
      crtAnim.animateTo(
        1f,
        tween(
          560,
          easing = CubicBezierEasing(0.2f, 0.85f, 0.32f, 1f)
        )
      )
      delay(20)
      d.closeApp()
    }
  }
  val sx = when {
    crt < 0.45f -> 1f + 0.02f * (crt / 0.45f)
    crt < 0.78f -> 1.02f -
      1.004f * ((crt - 0.45f) / 0.33f)
    else -> 0.016f * (1f - (crt - 0.78f) / 0.22f)
  }.coerceAtLeast(0f)
  val sy = when {
    crt < 0.45f -> 1f - 0.991f * (crt / 0.45f)
    crt < 0.78f -> 0.009f
    else -> 0.009f * (1f - (crt - 0.78f) / 0.22f)
  }.coerceAtLeast(0f)
  val beam = (crt / 0.45f).coerceIn(0f, 1f)
  Column(
    Modifier.fillMaxSize().background(Color.Black)
      .graphicsLayer(
        scaleX = sx,
        scaleY = sy,
        alpha = if (crt < 0.78f) 1f
        else (1f - (crt - 0.78f) / 0.22f).coerceIn(0f, 1f)
      )
      .drawWithContent {
        drawContent()
        if (crt > 0.01f) {
          drawRect(Color.White.copy(alpha = beam * 0.92f))
        }
      }
      .background(DkBg)
      .background(androidx.compose.ui.graphics.Color(0xFFF5A623))
      .statusBarsPadding()
      .background(DkBg)
      .navigationBarsPadding()
      .imePadding()
      .verticalScroll(rememberScrollState())
      .padding(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    SecTop(d)
    Section01(d)
    Section02(d)
    Section03(d)
    Section04(d)
    Section05(d)
    Section06(d)
    Section07(d)
    Section08(d)
    Section09(d)
  }
}
