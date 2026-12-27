package local.aideck.compose
import android.os.Build
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt

fun Modifier.cyberBackdropBlur(active: Boolean): Modifier =
  if (active && Build.VERSION.SDK_INT >= 31) this.blur(12.dp) else this

@Composable
fun CyberOverlayWindow(
  title: String,
  accent: Color = DkAmb,
  onClose: () -> Unit,
  content: @Composable ColumnScope.() -> Unit
) {
  var minimized by remember { mutableStateOf(false) }
  var appeared by remember { mutableStateOf(false) }
  var closing by remember { mutableStateOf(false) }
  LaunchedEffect(closing) {
    if (closing) {
      kotlinx.coroutines.delay(210L)
      onClose()
    }
  }
  var offX by remember { mutableFloatStateOf(0f) }
  var offY by remember { mutableFloatStateOf(0f) }
  val isLand = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
  LaunchedEffect(Unit) { closing = false; appeared = true }
  LaunchedEffect(isLand) { offX = 0f; offY = 0f }
  val openAnim by animateFloatAsState(
    targetValue = if (appeared && !minimized && !closing) 1f else 0f,
    animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
    label = "cyberWin"
  )
  Box(
    Modifier.fillMaxSize()
      .background(if (minimized) Color.Transparent else Color(0x9E06090D))
      .statusBarsPadding().navigationBarsPadding().padding(8.dp)
  ) {
    if (minimized) {
      Row(
        Modifier.align(Alignment.BottomStart)
          .background(Color(0xEE0B1016)).border(1.3.dp, DkCyn)
          .clickable { offX = 0f; offY = 0f; minimized = false }.padding(horizontal = 10.dp, vertical = 6.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically
      ) {
        Text("▣ MIN // $title", color = accent, fontFamily = Mono, fontSize = 9.sp)
        Text("[+]", color = DkCyn, fontFamily = Mono, fontSize = 9.sp)
      }
      return@Box
    }
    Box(
      Modifier.fillMaxSize()
        .offset { IntOffset(offX.roundToInt(), offY.roundToInt()) }
        .graphicsLayer {
          val tr = (1f - openAnim).coerceIn(0f, 1f)
          scaleX = 0.92f + 0.08f * openAnim
          scaleY = 0.14f + 0.86f * openAnim
          translationX = kotlin.math.sin(tr * 26f) * tr * 22f
          alpha = openAnim.coerceIn(0f, 1f)
          cameraDistance = 16f * density
        }
    ) {
      val gTr = (1f - openAnim).coerceIn(0f, 1f)
      if (gTr > 0.06f && gTr < 0.92f) {
        Canvas(Modifier.matchParentSize()) {
          val st = Stroke(2.dp.toPx())
          val dx = gTr * 14.dp.toPx()
          drawRect(Color(0x66FF2A54),
            androidx.compose.ui.geometry.Offset(-dx, 0f), size, style = st)
          drawRect(Color(0x6646F2FF),
            androidx.compose.ui.geometry.Offset(dx, 0f), size, style = st)
          val sy = size.height * openAnim.coerceIn(0f, 1f)
          drawLine(DkCyn.copy(0.75f),
            androidx.compose.ui.geometry.Offset(0f, sy),
            androidx.compose.ui.geometry.Offset(size.width, sy),
            2.2.dp.toPx())
          drawLine(Color.White.copy(0.8f),
            androidx.compose.ui.geometry.Offset(0f, sy),
            androidx.compose.ui.geometry.Offset(size.width, sy),
            0.8.dp.toPx())
        }
      }
      Canvas(Modifier.matchParentSize()) {
        val cut = 14.dp.toPx()
        val p = Path().apply {
          moveTo(0f, 0f); lineTo(size.width, 0f)
          lineTo(size.width, size.height - cut)
          lineTo(size.width - cut, size.height)
          lineTo(0f, size.height); close()
        }
        drawPath(p, Color(0xDF0B0F14))
        drawPath(p, accent, style = Stroke(1.3.dp.toPx()))
      }
      Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          Modifier.fillMaxWidth()
            .background(accent.copy(alpha = 0.16f)).border(1.dp, accent.copy(alpha = 0.65f))
            .pointerInput(Unit) {
              detectDragGestures { change, drag ->
                change.consume()
                val limX = if (isLand) 360f else 180f
                val limY = if (isLand) 140f else 220f
                offX = (offX + drag.x).coerceIn(-limX, limX)
                offY = (offY + drag.y).coerceIn(-limY, limY)
              }
            }
            .padding(horizontal = 8.dp, vertical = 5.dp),
          Arrangement.SpaceBetween, Alignment.CenterVertically
        ) {
          Text(
            "▮▮ $title", color = accent, fontFamily = Mono, fontSize = 9.sp, maxLines = 1,
            modifier = Modifier.clickable { offX = 0f; offY = 0f }
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DeckKey("_", border = DkCyn, textCol = DkCyn) { minimized = true }
            DeckKey("0,0", border = DkBrd, textCol = DkMut) { offX = 0f; offY = 0f }
          }
        }
        Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          content()
        }
        Row(Modifier.fillMaxWidth(), Arrangement.End) {
          DeckKey("C  ЗАКР.", border = accent, textCol = accent) { if (!closing) { minimized = false; offX = 0f; offY = 0f; closing = true } }
        }
      }
    }
  }
}
