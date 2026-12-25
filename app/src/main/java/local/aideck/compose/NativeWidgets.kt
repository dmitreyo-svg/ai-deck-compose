package local.aideck.compose
import android.view.MotionEvent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.drawBehind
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
val DkRed = Color(0xFFE05A47)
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
fun cutShape(c: Float = 12f) = GenericShape { s, _ ->
  moveTo(c, 0f); lineTo(s.width - c, 0f)
  lineTo(s.width, c); lineTo(s.width, s.height - c)
  lineTo(s.width - c, s.height); lineTo(c, s.height)
  lineTo(0f, s.height - c); lineTo(0f, c); close()
}
fun tagShape(c: Float = 10f) = GenericShape { s, _ ->
  moveTo(0f, 0f); lineTo(s.width - c, 0f)
  lineTo(s.width, c); lineTo(s.width, s.height)
  lineTo(0f, s.height); close()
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
  val sh = remember { tagShape(8f) }
  Box(
    modifier.height(30.dp)
      .background(bg, sh)
      .border(1.dp, border, sh)
      .clickable { onClick() }
      .padding(horizontal = 8.dp),
    Alignment.Center
  ) {
    Text(
      label, color = textCol,
      fontFamily = Mono, fontSize = 10.sp,
      fontWeight = FontWeight.Bold,
      letterSpacing = 0.8.sp, maxLines = 1
    )
  }
}
@Composable
fun DeckSection(
  head: String,
  badge: String,
  folded: Boolean,
  onToggle: () -> Unit,
  stripe: Color = DkAmb,
  body: @Composable ColumnScope.() -> Unit
) {
  val sh = remember { tagShape(12f) }
  Column(
    Modifier.fillMaxWidth()
      .background(DkPan, sh)
      .border(1.dp, Color(0xFF25292C), sh)
      .drawBehind {
        drawRect(stripe, size = androidx.compose.ui.geometry.Size(5f, size.height))
      }
      .padding(start = 12.dp, end = 10.dp, top = 9.dp, bottom = 9.dp)
  ) {
    Row(
      Modifier.fillMaxWidth().clickable { onToggle() },
      Arrangement.SpaceBetween,
      Alignment.CenterVertically
    ) {
      Text(
        head, color = DkAmb,
        fontFamily = Mono, fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.9.sp, maxLines = 1
      )
      Text(
        badge, color = DkCyn,
        fontFamily = Mono, fontSize = 10.sp,
        fontWeight = FontWeight.Bold, maxLines = 1
      )
    }
    if (!folded) {
      Spacer(Modifier.height(7.dp))
      Box(Modifier.fillMaxWidth().height(1.dp).background(DkAmbDim))
      Spacer(Modifier.height(7.dp))
      body()
    }
  }
}
@Composable
fun EqPanel(
  active: Boolean,
  rms: Float,
  modelTag: String,
  onStop: () -> Unit,
  onCycleModel: () -> Unit
) {
  Column(
    Modifier.width(88.dp).height(132.dp)
      .background(DkPan, cutShape(10f))
      .border(1.dp, if (active) DkAmb else DkBrd, cutShape(10f))
      .drawBehind {
        val c = DkTxt.copy(0.65f)
        val w = size.width; val h = size.height
        drawRect(c, Offset(4f, 4f), androidx.compose.ui.geometry.Size(12f, 2f))
        drawRect(c, Offset(4f, 4f), androidx.compose.ui.geometry.Size(2f, 12f))
        drawRect(c, Offset(w - 16f, 4f), androidx.compose.ui.geometry.Size(12f, 2f))
        drawRect(c, Offset(w - 6f, 4f), androidx.compose.ui.geometry.Size(2f, 12f))
        drawRect(c, Offset(4f, h - 6f), androidx.compose.ui.geometry.Size(12f, 2f))
        drawRect(c, Offset(4f, h - 16f), androidx.compose.ui.geometry.Size(2f, 12f))
        drawRect(c, Offset(w - 16f, h - 6f), androidx.compose.ui.geometry.Size(12f, 2f))
        drawRect(c, Offset(w - 6f, h - 16f), androidx.compose.ui.geometry.Size(2f, 12f))
      }
      .padding(6.dp),
    Arrangement.SpaceBetween,
    Alignment.CenterHorizontally
  ) {
    Canvas(Modifier.fillMaxWidth().height(34.dp)) {
      val cw = size.width / 4f
      val cy = size.height / 2f
      for (i in 0 until 4) {
        val x0 = i * cw + 2f
        val x1 = (i + 1) * cw - 2f
        val onTop = active && (rms * 4f > i * 0.7f)
        val top = Path().apply {
          moveTo(x0, cy - 12f); lineTo(x1, cy - 12f)
          lineTo(x1 - 3f, cy - 2f); lineTo(x0 + 3f, cy - 2f)
          close()
        }
        val bot = Path().apply {
          moveTo(x0 + 3f, cy + 2f); lineTo(x1 - 3f, cy + 2f)
          lineTo(x1, cy + 12f); lineTo(x0, cy + 12f)
          close()
        }
        drawPath(top, if (onTop) DkAmb else DkTxt.copy(0.28f))
        drawPath(
          bot, if (active) DkCyn else DkTxt.copy(0.28f),
          style = Stroke(1.8f)
        )
      }
    }
    DeckKey(
      "СТОП", Modifier.fillMaxWidth().height(22.dp),
      border = DkRed, textCol = Color(0xFFF87171),
      onClick = onStop
    )
    Box(
      Modifier.fillMaxWidth()
        .background(DkWell)
        .border(1.dp, DkBrd)
        .clickable { onCycleModel() }
        .padding(vertical = 2.dp, horizontal = 3.dp),
      Alignment.Center
    ) {
      Text(
        modelTag, color = DkCyn,
        fontFamily = Mono, fontSize = 8.sp,
        fontWeight = FontWeight.Bold, maxLines = 1
      )
    }
    Box(Modifier.fillMaxWidth()) {
      Text(
        "8", color = DkMut, fontFamily = Mono,
        fontSize = 8.sp, modifier = Modifier.padding(start = 8.dp)
      )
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
  val sc = if (down) 0.95f + rms * 0.08f else 1f
  val dy = if (down) 4.dp else 0.dp
  Box(
    Modifier.size(102.dp, 92.dp)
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
      val cynLine = Path().apply {
        moveTo(14f * sx, 96f * sy)
        lineTo(106f * sx, 96f * sy)
      }
      drawPath(
        ambArc, DkAmb,
        style = Stroke(5f * sx, cap = StrokeCap.Round)
      )
      drawPath(
        cynLine, if (down) DkAmb else DkCyn,
        style = Stroke(3.5f * sy, cap = StrokeCap.Round)
      )
      drawPath(tri, if (down) Color(0xFF3B2606) else Color(0xFF1B1F21))
      drawPath(
        tri, if (down) DkAmb else DkTxt,
        style = Stroke(if (down) 2.5f + rms * 3f else 1.8f)
      )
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
            if (System.currentTimeMillis() - t0 >= 700L) onHold()
            else onTap()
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
    Box(Modifier.size(8.dp).background(Color(0xFFFF2E3B), CircleShape))
  }
}
