package local.aideck.compose
import android.view.MotionEvent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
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
val DkBg = Color(0xFF0B0D0E)
val DkPan = Color(0xFF131618)
val DkWell = Color(0xFF090B0C)
val DkAmb = Color(0xFFD99A26)
val DkAmbDim = Color(0xFF5C4316)
val DkCyn = Color(0xFF38D9C0)
val DkRed = Color(0xFFFF2E3B)
val DkBrd = Color(0xFF3C4043)
val DkTxt = Color(0xFFE6E2D3)
val DkMut = Color(0xFF8A8576)
val Mono = FontFamily(
  androidx.compose.ui.text.font.Font(
    R.font.chakra_regular, FontWeight.Normal
  ),
  androidx.compose.ui.text.font.Font(
    R.font.chakra_bold, FontWeight.Bold
  )
)
fun cutShape(c: Float = 14f) = GenericShape { s, _ ->
  moveTo(c, 0f)
  lineTo(s.width - c, 0f)
  lineTo(s.width, c)
  lineTo(s.width, s.height - c)
  lineTo(s.width - c, s.height)
  lineTo(c, s.height)
  lineTo(0f, s.height - c)
  lineTo(0f, c)
  close()
}
fun tagShape(c: Float = 12f) = GenericShape { s, _ ->
  moveTo(0f, 0f)
  lineTo(s.width - c, 0f)
  lineTo(s.width, c)
  lineTo(s.width, s.height)
  lineTo(0f, s.height)
  close()
}
@Composable
fun DeckKey(
  label: String,
  modifier: Modifier = Modifier,
  border: Color = DkAmbDim,
  textCol: Color = DkTxt,
  bg: Color = DkWell,
  onClick: () -> Unit
) {
  val sh = remember { tagShape(10f) }
  Box(
    modifier.height(32.dp)
      .background(bg, sh)
      .border(1.dp, border, sh)
      .clickable { onClick() }
      .padding(horizontal = 10.dp),
    Alignment.Center
  ) {
    Text(
      label, color = textCol,
      fontFamily = Mono, fontSize = 10.sp,
      fontWeight = FontWeight.Bold,
      letterSpacing = 1.sp, maxLines = 1
    )
  }
}
@Composable
fun DeckSection(
  num: String,
  title: String,
  folded: Boolean,
  onToggle: () -> Unit,
  body: @Composable ColumnScope.() -> Unit
) {
  val sh = remember { cutShape(12f) }
  Column(
    Modifier.fillMaxWidth()
      .background(DkPan, sh)
      .border(1.dp, DkBrd, sh)
      .padding(8.dp)
  ) {
    Row(
      Modifier.fillMaxWidth().clickable { onToggle() },
      Arrangement.SpaceBetween,
      Alignment.CenterVertically
    ) {
      Text(
        "$num // $title", color = DkAmb,
        fontFamily = Mono, fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp
      )
      Text(
        if (folded) "[ + ]" else "[ - ]",
        color = DkCyn, fontFamily = Mono, fontSize = 10.sp
      )
    }
    if (!folded) {
      Spacer(Modifier.height(6.dp))
      Box(Modifier.fillMaxWidth().height(1.dp).background(DkAmbDim))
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
  val sc = if (down) 0.95f + rms * 0.1f else 1f
  val dy = if (down) 4.dp else 0.dp
  Box(
    Modifier.size(102.dp, 90.dp)
      .graphicsLayer(scaleX = sc, scaleY = sc)
      .pointerInteropFilter { e ->
        when (e.actionMasked) {
          MotionEvent.ACTION_DOWN -> {
            t0 = System.currentTimeMillis()
            hp.performHapticFeedback(HapticFeedbackType.LongPress)
            onDown(); true
          }
          MotionEvent.ACTION_UP -> {
            onUp(System.currentTimeMillis() - t0 < 150L); true
          }
          MotionEvent.ACTION_CANCEL -> { onUp(true); true }
          else -> false
        }
      },
    Alignment.Center
  ) {
    Canvas(Modifier.fillMaxSize()) {
      val sx = size.width / 120f
      val sy = size.height / 106f
      val tri = Path().apply {
        moveTo(54f * sx, 15f * sy)
        quadraticTo(60f * sx, 6f * sy, 66f * sx, 15f * sy)
        lineTo(105f * sx, 83f * sy)
        quadraticTo(110f * sx, 92f * sy, 99f * sx, 92f * sy)
        lineTo(21f * sx, 92f * sy)
        quadraticTo(10f * sx, 92f * sy, 15f * sx, 83f * sy)
        close()
      }
      val ambArc = Path().apply {
        moveTo(58f * sx, 6f * sy)
        quadraticTo(65f * sx, 6f * sy, 70f * sx, 14f * sy)
        lineTo(112f * sx, 86f * sy)
      }
      val gryArc = Path().apply {
        moveTo(35f * sx, 42f * sy)
        lineTo(10f * sx, 86f * sy)
        quadraticTo(4f * sx, 97f * sy, 17f * sx, 97f * sy)
        lineTo(72f * sx, 97f * sy)
      }
      drawPath(
        ambArc, DkAmb,
        style = Stroke(5.5f * sx, cap = StrokeCap.Round)
      )
      drawPath(
        gryArc, DkBrd,
        style = Stroke(5.5f * sx, cap = StrokeCap.Round)
      )
      drawPath(tri, if (down) Color(0xFF3B2606) else Color(0xFF1B1F21))
      drawPath(
        tri, if (down) DkAmb else DkTxt,
        style = Stroke(if (down) 2.5f + rms * 3f else 1.8f)
      )
      if (down) {
        val bw = size.width * 0.72f * (0.1f + rms * 0.9f)
        drawLine(
          DkCyn, Offset((size.width - bw) / 2f, size.height - 2f),
          Offset((size.width + bw) / 2f, size.height - 2f), 4f
        )
      }
    }
    Text(
      if (down) "СЛУШАЮ" else "ГОЛОС",
      color = if (down) Color(0xFFFFD27A) else DkTxt,
      fontFamily = Mono, fontSize = 10.sp,
      fontWeight = FontWeight.Bold,
      letterSpacing = 1.sp,
      modifier = Modifier.offset(y = 14.dp + dy)
    )
  }
}
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun OffRocker(onTap: () -> Unit, onHold: () -> Unit) {
  var t0 by remember { mutableLongStateOf(0L) }
  Row(
    Modifier.width(76.dp).height(32.dp)
      .background(
        Brush.horizontalGradient(
          listOf(Color(0xFF5E151C), Color(0xFF24070A), Color(0xFF190507))
        ),
        tagShape(8f)
      )
      .border(1.5.dp, Color(0xFF6E1C24), tagShape(8f))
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
