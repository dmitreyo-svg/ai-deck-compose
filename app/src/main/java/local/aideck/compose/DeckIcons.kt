package local.aideck.compose
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun DeckTabIcon(id: String, accent: Color = DkCyn) {
  Canvas(Modifier.size(22.dp)) {
    val w = size.width; val h = size.height
    val st = Stroke(width = 1.25.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val glow = accent.copy(alpha = 0.20f)
    val dim = DkAmb.copy(alpha = 0.72f)
    fun node(x: Float, y: Float, c: Color = accent) = drawCircle(c, 1.4.dp.toPx(), Offset(w * x, h * y))
    when (id) {
      "01" -> {
        drawRoundRect(glow, Offset(w * 0.26f, h * 0.26f), Size(w * 0.48f, h * 0.48f), CornerRadius(3f, 3f))
        drawRoundRect(accent, Offset(w * 0.30f, h * 0.30f), Size(w * 0.40f, h * 0.40f), CornerRadius(2f, 2f), style = st)
        drawRect(accent, Offset(w * 0.42f, h * 0.42f), Size(w * 0.16f, h * 0.16f))
        listOf(0.36f, 0.64f).forEach { t ->
          drawLine(accent, Offset(w * t, h * 0.30f), Offset(w * t, h * 0.10f), 1.1.dp.toPx()); node(t, 0.10f, dim)
          drawLine(accent, Offset(w * t, h * 0.70f), Offset(w * t, h * 0.90f), 1.1.dp.toPx()); node(t, 0.90f)
          drawLine(accent, Offset(w * 0.30f, h * t), Offset(w * 0.10f, h * t), 1.1.dp.toPx()); node(0.10f, t)
          drawLine(accent, Offset(w * 0.70f, h * t), Offset(w * 0.90f, h * t), 1.1.dp.toPx()); node(0.90f, t, dim)
        }
      }
      "02" -> {
        drawRoundRect(glow, Offset(w * 0.12f, h * 0.18f), Size(w * 0.76f, h * 0.54f), CornerRadius(6f, 6f))
        drawRoundRect(accent, Offset(w * 0.12f, h * 0.18f), Size(w * 0.76f, h * 0.54f), CornerRadius(6f, 6f), style = st)
        val p = Path().apply {
          moveTo(w * 0.38f, h * 0.34f); lineTo(w * 0.25f, h * 0.45f); lineTo(w * 0.38f, h * 0.56f)
          moveTo(w * 0.62f, h * 0.34f); lineTo(w * 0.75f, h * 0.45f); lineTo(w * 0.62f, h * 0.56f)
        }
        drawPath(p, dim, style = st)
        drawLine(accent, Offset(w * 0.30f, h * 0.72f), Offset(w * 0.20f, h * 0.88f), 1.2.dp.toPx()); node(0.20f, 0.88f, dim)
      }
      "03" -> {
        val top = Path().apply {
          moveTo(w * 0.50f, h * 0.12f); lineTo(w * 0.84f, h * 0.31f)
          lineTo(w * 0.50f, h * 0.50f); lineTo(w * 0.16f, h * 0.31f); close()
        }
        val hex = Path().apply {
          moveTo(w * 0.50f, h * 0.12f); lineTo(w * 0.84f, h * 0.31f); lineTo(w * 0.84f, h * 0.69f)
          lineTo(w * 0.50f, h * 0.88f); lineTo(w * 0.16f, h * 0.69f); lineTo(w * 0.16f, h * 0.31f); close()
        }
        drawPath(top, accent.copy(0.45f)); drawPath(hex, glow)
        drawPath(hex, accent, style = st); drawPath(top, accent, style = st)
        drawLine(accent, Offset(w * 0.50f, h * 0.50f), Offset(w * 0.50f, h * 0.88f), 1.2.dp.toPx())
        node(0.50f, 0.12f, dim); node(0.50f, 0.50f)
      }
      "04" -> {
        for (r in 0..2) for (c in 0..1) {
          drawRect(DkMut.copy(0.42f), Offset(w * (0.08f + c * 0.13f), h * (0.26f + r * 0.18f)), Size(w * 0.09f, h * 0.12f))
          drawRect(accent.copy(0.85f), Offset(w * (0.68f + c * 0.13f), h * (0.26f + r * 0.18f)), Size(w * 0.09f, h * 0.12f))
        }
        drawOval(glow, Offset(w * 0.40f, h * 0.12f), Size(w * 0.20f, h * 0.76f))
        drawOval(accent, Offset(w * 0.40f, h * 0.12f), Size(w * 0.20f, h * 0.76f), style = st)
      }
      "05" -> {
        val f = Path().apply {
          moveTo(w * 0.12f, h * 0.24f); lineTo(w * 0.40f, h * 0.24f); lineTo(w * 0.48f, h * 0.35f)
          lineTo(w * 0.88f, h * 0.35f); lineTo(w * 0.88f, h * 0.80f); lineTo(w * 0.12f, h * 0.80f); close()
        }
        drawPath(f, glow); drawPath(f, accent, style = st)
        drawLine(dim, Offset(w * 0.28f, h * 0.58f), Offset(w * 0.72f, h * 0.58f), 1.2.dp.toPx()); node(0.72f, 0.58f, dim)
      }
      "06" -> {
        listOf(0.16f to 0.24f, 0.33f to 0.56f, 0.50f to 0.74f, 0.67f to 0.48f, 0.84f to 0.28f).forEachIndexed { idx, (x, bh) ->
          val col = if (idx == 2) dim else accent
          drawLine(col, Offset(w * x, h * (0.5f - bh * 0.5f)), Offset(w * x, h * (0.5f + bh * 0.5f)), 2.dp.toPx(), StrokeCap.Round)
        }
      }
      "07" -> {
        drawCircle(glow, w * 0.30f, Offset(w * 0.50f, h * 0.50f))
        drawCircle(accent, w * 0.30f, Offset(w * 0.50f, h * 0.50f), style = st)
        drawCircle(accent, w * 0.10f, Offset(w * 0.50f, h * 0.50f))
        node(0.50f, 0.14f, dim); node(0.18f, 0.72f); node(0.82f, 0.72f, dim)
      }
      "08" -> {
        drawCircle(glow, w * 0.32f, Offset(w * 0.50f, h * 0.50f))
        drawCircle(accent, w * 0.32f, Offset(w * 0.50f, h * 0.50f), style = st)
        drawOval(accent, Offset(w * 0.35f, h * 0.18f), Size(w * 0.30f, h * 0.64f), style = st)
        drawLine(accent, Offset(w * 0.18f, h * 0.50f), Offset(w * 0.82f, h * 0.50f), 1.1.dp.toPx())
        node(0.88f, 0.24f, dim); drawLine(dim, Offset(w * 0.74f, h * 0.28f), Offset(w * 0.88f, h * 0.24f), 1.dp.toPx())
      }
      else -> {
        drawRoundRect(glow, Offset(w * 0.10f, h * 0.18f), Size(w * 0.80f, h * 0.64f), CornerRadius(4f, 4f))
        drawRoundRect(accent, Offset(w * 0.10f, h * 0.18f), Size(w * 0.80f, h * 0.64f), CornerRadius(4f, 4f), style = st)
        val pr = Path().apply { moveTo(w * 0.24f, h * 0.36f); lineTo(w * 0.42f, h * 0.50f); lineTo(w * 0.24f, h * 0.64f) }
        drawPath(pr, dim, style = st)
        drawLine(accent, Offset(w * 0.50f, h * 0.64f), Offset(w * 0.74f, h * 0.64f), 1.6.dp.toPx(), StrokeCap.Round)
      }
    }
  }
}
