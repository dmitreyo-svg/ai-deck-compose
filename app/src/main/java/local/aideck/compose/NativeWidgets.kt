package local.aideck.compose
import android.view.MotionEvent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
val DkBg = Color(0xFF0E1013)
val DkPan = Color(0xFF15181D)
val DkAmb = Color(0xFFD99A26)
val DkCyn = Color(0xFF38D9C0)
val DkRed = Color(0xFFFF2E3B)
val DkBrd = Color(0xFF3C4043)
val DkTxt = Color(0xFFE0E4EC)
val Mono = FontFamily.Monospace
@Composable
fun DeckSection(
  num: String,
  title: String,
  folded: Boolean,
  onToggle: () -> Unit,
  body: @Composable ColumnScope.() -> Unit
) {
  Column(
    Modifier.fillMaxWidth()
      .background(DkPan, RoundedCornerShape(4.dp))
      .border(1.dp, DkBrd, RoundedCornerShape(4.dp))
      .padding(8.dp)
  ) {
    Row(
      Modifier.fillMaxWidth().clickable { onToggle() },
      Arrangement.SpaceBetween,
      Alignment.CenterVertically
    ) {
      Text(
        "$num // $title", color = DkAmb,
        fontFamily = Mono, fontSize = 11.sp,
        fontWeight = FontWeight.Bold
      )
      Text(
        if (folded) "[ + ]" else "[ - ]",
        color = DkCyn, fontFamily = Mono, fontSize = 10.sp
      )
    }
    if (!folded) {
      Spacer(Modifier.height(6.dp))
      body()
    }
  }
}
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TriVoiceKey(
  down: Boolean,
  rms: Float,
  onDown: () -> Unit,
  onUp: (Boolean) -> Unit
) {
  val hp = LocalHapticFeedback.current
  var t0 by remember { mutableLongStateOf(0L) }
  val sc = if (down) 0.94f + rms * 0.12f else 1f
  val dy = if (down) 4.dp else 0.dp
  Box(
    Modifier.size(96.dp, 86.dp)
      .graphicsLayer(scaleX = sc, scaleY = sc)
      .pointerInteropFilter { e ->
        when (e.actionMasked) {
          MotionEvent.ACTION_DOWN -> {
            t0 = System.currentTimeMillis()
            hp.performHapticFeedback(
              HapticFeedbackType.LongPress
            )
            onDown(); true
          }
          MotionEvent.ACTION_UP -> {
            val dt = System.currentTimeMillis() - t0
            onUp(dt < 150L); true
          }
          MotionEvent.ACTION_CANCEL -> {
            onUp(true); true
          }
          else -> false
        }
      },
    Alignment.Center
  ) {
    Canvas(Modifier.fillMaxSize()) {
      val w = size.width; val h = size.height
      val p = Path().apply {
        moveTo(w / 2f, 6f)
        lineTo(w - 6f, h - 6f)
        lineTo(6f, h - 6f)
        close()
      }
      val col = if (down) DkAmb else DkTxt
      val sw = if (down) 3f + rms * 5f else 2f
      drawPath(p, Color(0xFF1B1F21))
      drawPath(p, col, style = Stroke(sw))
      if (down) {
        val bw = (w - 20f) * (0.1f + rms * 0.9f)
        drawLine(
          DkCyn, Offset((w - bw) / 2f, h - 2f),
          Offset((w + bw) / 2f, h - 2f), 5f
        )
      }
    }
    Text(
      if (down) "СЛУШАЮ" else "ГОЛОС",
      color = if (down) Color(0xFFFFD27A) else DkTxt,
      fontFamily = Mono, fontSize = 10.sp,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.offset(y = 14.dp + dy)
    )
  }
}
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun OffRocker(
  onTap: () -> Unit,
  onHold: () -> Unit
) {
  var t0 by remember { mutableLongStateOf(0L) }
  Row(
    Modifier.width(76.dp).height(32.dp)
      .background(
        Color(0xFF471016), RoundedCornerShape(7.dp)
      )
      .border(2.dp, Color(0xFF2B090D), RoundedCornerShape(7.dp))
      .pointerInteropFilter { e ->
        when (e.actionMasked) {
          MotionEvent.ACTION_DOWN -> {
            t0 = System.currentTimeMillis(); true
          }
          MotionEvent.ACTION_UP -> {
            val dt = System.currentTimeMillis() - t0
            if (dt >= 700L) onHold() else onTap()
            true
          }
          else -> false
        }
      }
      .padding(horizontal = 10.dp),
    Arrangement.SpaceBetween,
    Alignment.CenterVertically
  ) {
    Text(
      "OFF", color = Color(0xFFFF9AA2),
      fontFamily = Mono, fontSize = 11.sp,
      fontWeight = FontWeight.ExtraBold
    )
    Box(Modifier.size(8.dp).background(DkRed, CircleShape))
  }
}
