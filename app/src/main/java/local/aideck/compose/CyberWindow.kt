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
  var offX by remember { mutableFloatStateOf(0f) }
  var offY by remember { mutableFloatStateOf(0f) }
  val isLand = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
  LaunchedEffect(Unit) { appeared = true }
  val openAnim by animateFloatAsState(
    targetValue = if (appeared && !minimized) 1f else 0f,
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
          .background(Color(0xE60D1116)).border(1.dp, accent)
          .clickable { minimized = false }.padding(horizontal = 10.dp, vertical = 6.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically
      ) {
        Text("▣ $title", color = accent, fontFamily = Mono, fontSize = 9.sp)
        Text("[+]", color = DkCyn, fontFamily = Mono, fontSize = 9.sp)
      }
      return@Box
    }
    Box(
      Modifier.fillMaxSize()
        .offset { IntOffset(offX.roundToInt(), offY.roundToInt()) }
        .graphicsLayer {
          val s = 0.90f + 0.10f * openAnim
          scaleX = s; scaleY = s; alpha = openAnim.coerceIn(0f, 1f)
        }
    ) {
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
          DeckKey("C  ЗАКР.", border = accent, textCol = accent) { onClose() }
        }
      }
    }
  }
}
