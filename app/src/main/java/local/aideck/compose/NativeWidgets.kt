package local.aideck.compose
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloat
import android.view.MotionEvent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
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
val DkBrd = Color(0xFF565B5F)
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
fun octShape(c: Float = 8f) =
  androidx.compose.foundation.shape.GenericShape {
    z, _ ->
    val k = c * android.content.res.Resources.getSystem().displayMetrics.density
    moveTo(k, 0f)
    lineTo(z.width - k, 0f)
    lineTo(z.width, k)
    lineTo(z.width, z.height - k)
    lineTo(z.width - k, z.height)
    lineTo(k, z.height)
    lineTo(0f, z.height - k)
    lineTo(0f, k)
    close()
  }

fun boxShape(c: Float = 34f) = GenericShape { s, _ ->
  val k = c * android.content.res.Resources.getSystem().displayMetrics.density
  moveTo(0f, 0f)
  lineTo(s.width, 0f)
  lineTo(s.width, s.height)
  lineTo(k, s.height)
  lineTo(0f, s.height - k)
  close()
}
fun tagShape(c: Float = 10f) = GenericShape { s, _ ->
  val k = c * android.content.res.Resources.getSystem().displayMetrics.density
  moveTo(0f, 0f); lineTo(s.width - k, 0f)
  lineTo(s.width, k); lineTo(s.width, s.height)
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
  val keyInter = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
  val isPr by keyInter.collectIsPressedAsState()
  val prSc by androidx.compose.animation.core.animateFloatAsState(
    targetValue = if (isPr) 0.94f else 1f,
    animationSpec = androidx.compose.animation.core.spring(stiffness = 650f),
    label = "keyPr"
  )
  val sh = remember { tagShape(8f) }
  Box(
    modifier.height(30.dp)
      .background(bg, sh)
      .border(1.dp, if (isPr) DkCyn else border, sh)
      .graphicsLayer { scaleX = prSc; scaleY = prSc }
      .clickable(interactionSource = keyInter, indication = null) { onClick() }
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
  val sh = remember {
    GenericShape { sz, _ ->
      val k = 28f
      moveTo(0f, 0f)
      lineTo(sz.width, 0f)
      lineTo(sz.width, sz.height)
      lineTo(k, sz.height)
      lineTo(0f, sz.height - k)
      close()
    }
  }
  val titleCol = if (head.startsWith("// ")) {
    androidx.compose.ui.text.buildAnnotatedString {
      pushStyle(
        androidx.compose.ui.text.SpanStyle(
          color = DkCyn
        )
      )
      append("//")
      pop()
      append(head.removePrefix("//").replaceFirst(" // ", " · "))
    }
  } else {
    androidx.compose.ui.text.AnnotatedString(head)
  }
  Box(
    Modifier.fillMaxWidth()
      .background(Color(0xFF25292C), sh)
      .padding(1.dp)
      .background(DkPan, sh)
      .drawWithContent {
        drawContent()
        val c = 28f
        val t = 4.dp.toPx()
        val h = size.height
        val tri = Path().apply {
          moveTo(0f, 0f)
          lineTo(t, 0f)
          lineTo(t, h - c)
          lineTo(0f, h - c)
          close()
        }
        drawPath(tri, DkAmb)
      }
  ) {
    Column(
      Modifier.fillMaxWidth()
        .padding(
          start = 12.dp, end = 10.dp,
          top = 9.dp, bottom = 9.dp
        )
    ) {
      Row(
        Modifier.fillMaxWidth().clickable {
          onToggle()
        },
        Arrangement.SpaceBetween,
        Alignment.CenterVertically
      ) {
        val secId = Regex("0[1-9]").find(head)?.value ?: "09"
        DeckTabIcon(secId, if (secId in listOf("03", "04")) DkAmb else DkCyn)
        Spacer(Modifier.width(5.dp))
        Text(
          titleCol,
          modifier = Modifier.weight(1f).padding(end = 6.dp),
          softWrap = false,
          overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
          color = DkAmb,
          fontFamily = Mono,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = 0.9.sp,
          maxLines = 1
        )
        val winId = Regex("(?<!\\d)(0[1-9])(?!\\d)").find(head)?.groupValues?.get(1)
        if (winId != null) {
          DeckKey("ОКНО", border = DkCyn, textCol = DkCyn) {
            DeckHubNav.overview = false
            DeckHubNav.lastSel = winId
            DeckHubNav.slideId = winId
          }
          Spacer(Modifier.width(6.dp))
        }
        Text(
          badge, color = DkCyn,
          fontFamily = Mono, fontSize = 10.sp,
          fontWeight = FontWeight.Bold, maxLines = 1
        )
      }
      if (!folded) {
        Spacer(Modifier.height(7.dp))
        Box(
          Modifier.fillMaxWidth().height(1.dp)
            .background(DkAmbDim)
        )
        Spacer(Modifier.height(7.dp))
        body()
      }
    }
  }
}

@Composable private fun eqPulse(active: Boolean): Int { var t by remember { mutableIntStateOf(0) }; LaunchedEffect(active) { while (active) { t = (t + 1) % 1000; kotlinx.coroutines.delay(95L) } }; return t }
@Composable
fun RetroRadioEq(
  active: Boolean,
  level: Float = 0f,
  tickerText: String = "",
  roleTag: String = "",
  modifier: Modifier = Modifier
) {
  val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "eq")
  val phase by inf.animateFloat(
    initialValue = 0f,
    targetValue = 6.283185f,
    animationSpec = androidx.compose.animation.core.infiniteRepeatable(
      animation = androidx.compose.animation.core.tween(
        durationMillis = if (active) 900 else 3200,
        easing = androidx.compose.animation.core.LinearEasing
      )
    ),
    label = "eqPhase"
  )
  val peaks = remember { FloatArray(12) { 0.22f } }
  val bands = listOf("60HZ", "250", "1KHZ", "4KHZ", "16K")
  val frameSh = remember { cutShape(10f) }
  Column(
    modifier
      .background(Color(0xFF04090D), frameSh)
      .border(1.5.dp, Color(0xFF8FFBFF), frameSh)
      .padding(horizontal = 6.dp, vertical = 3.dp),
    verticalArrangement = Arrangement.spacedBy(1.dp)
  ) {
    Column(
      Modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.End
    ) {
      if (roleTag.isNotBlank()) {
        Text(
          roleTag,
          color = Color(0xFF7AF6FF).copy(alpha = 0.72f),
          fontFamily = Mono,
          fontSize = 5.5.sp,
          maxLines = 1,
          softWrap = false
        )
      }
      if (tickerText.isNotBlank()) {
        val raw = tickerText.uppercase()
        val shifted = if (raw.length > 14) {
          val loop = "$raw   //   "
          val off = ((phase / 6.283185f) * loop.length).toInt() % loop.length
          (loop + loop).substring(off, off + 14)
        } else {
          raw
        }
        Text(
          shifted,
          color = Color(0xFFE9FFFF),
          fontFamily = Mono,
          fontSize = 8.5.sp,
          letterSpacing = 0.6.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          softWrap = false,
          overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
      }
    }
    Canvas(Modifier.fillMaxWidth().weight(1f)) {
      val dotStep = 4.dp.toPx()
      val dotR = 0.7.dp.toPx()
      var dy = dotStep * 0.5f
      while (dy < size.height) {
        var dx = dotStep * 0.5f
        while (dx < size.width) {
          drawCircle(
            Color(0xFF14313B).copy(alpha = 0.55f),
            radius = dotR,
            center = androidx.compose.ui.geometry.Offset(dx, dy)
          )
          dx += dotStep
        }
        dy += dotStep
      }
      val railPad = 4.dp.toPx()
      for (t in 0 until 8) {
        val ty = (t + 0.5f) * (size.height / 8f)
        drawCircle(
          Color(0xFF6EF6FF).copy(alpha = 0.55f),
          radius = 0.9.dp.toPx(),
          center = androidx.compose.ui.geometry.Offset(1.2.dp.toPx(), ty)
        )
        drawCircle(
          Color(0xFF6EF6FF).copy(alpha = 0.55f),
          radius = 0.9.dp.toPx(),
          center = androidx.compose.ui.geometry.Offset(size.width - 1.2.dp.toPx(), ty)
        )
      }
      val cols = 12
      val rows = 10
      val gapX = 2.4.dp.toPx()
      val gapY = 1.6.dp.toPx()
      val cellW = (size.width - railPad * 2f - gapX * (cols - 1)) / cols
      val cellH = (size.height - gapY * (rows - 1)) / rows
      for (c in 0 until cols) {
        val w1 = kotlin.math.sin(phase * 2.0f + c * 0.62f) * 0.5f + 0.5f
        val w2 = kotlin.math.cos(phase * 2.9f - c * 0.95f) * 0.5f + 0.5f
        val bell = (1f - kotlin.math.abs(c - 4.4f) / 7.8f).coerceIn(0.28f, 1f)
        val lvl = if (active) {
          (0.18f + (w1 * 0.55f + w2 * 0.45f) * 0.80f * bell + level * 0.25f).coerceIn(0.14f, 1f)
        } else {
          (0.14f + w1 * 0.24f * bell).coerceIn(0.10f, 0.44f)
        }
        if (lvl >= peaks[c]) peaks[c] = lvl else peaks[c] = (peaks[c] - 0.016f).coerceAtLeast(lvl)
        val litRows = (lvl * rows).toInt().coerceIn(1, rows)
        val x = railPad + c * (cellW + gapX)
        for (r in 0 until rows) {
          if (r >= litRows) continue
          val y = (rows - 1 - r) * (cellH + gapY)
          val topCap = r >= litRows - 2
          val col = when {
            topCap -> Color(0xFFF2FFFF)
            r >= litRows - 4 -> Color(0xFF66F4FC)
            else -> Color(0xFF157684)
          }
          val skew = cellH * 0.42f
          val seg = androidx.compose.ui.graphics.Path().apply {
            moveTo(x, y + skew)
            lineTo(x + cellW, y)
            lineTo(x + cellW, y + cellH - skew * 0.4f)
            lineTo(x, y + cellH + skew * 0.6f)
            close()
          }
          if (topCap) {
            drawPath(seg, Color(0xFFA8FCFF).copy(alpha = 0.34f))
          }
          drawPath(seg, col)
        }
      }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
      bands.forEach { b ->
        Text(
          b,
          color = Color(0xFF9BF9FF).copy(alpha = 0.78f),
          fontFamily = Mono,
          fontSize = 5.sp,
          maxLines = 1,
          softWrap = false
        )
      }
    }
  }
}

@Composable
fun EqPanel(
  active: Boolean,
  rms: Float,
  modelTag: String,
  onStop: () -> Unit,
  onCycleModel: () -> Unit,
  tickerText: String = "",
  roleTag: String = ""
) {
  Column(
    Modifier.width(126.dp).height(132.dp)
      .background(DkPan, cutShape(10f))
      .border(1.dp, if (active) DkAmb else DkBrd, cutShape(10f))
      .drawBehind {
        val c = DkTxt.copy(0.75f)
        val o = 3.dp.toPx()
        val ln = 8.dp.toPx()
        val th = 1.5.dp.toPx()
        val w = size.width
        val h = size.height
        drawRect(c, Offset(o, o), androidx.compose.ui.geometry.Size(ln, th))
        drawRect(c, Offset(o, o), androidx.compose.ui.geometry.Size(th, ln))
        drawRect(c, Offset(w - o - ln, o), androidx.compose.ui.geometry.Size(ln, th))
        drawRect(c, Offset(w - o - th, o), androidx.compose.ui.geometry.Size(th, ln))
        drawRect(c, Offset(o, h - o - th), androidx.compose.ui.geometry.Size(ln, th))
        drawRect(c, Offset(o, h - o - ln), androidx.compose.ui.geometry.Size(th, ln))
        drawRect(c, Offset(w - o - ln, h - o - th), androidx.compose.ui.geometry.Size(ln, th))
        drawRect(c, Offset(w - o - th, h - o - ln), androidx.compose.ui.geometry.Size(th, ln))
      }
      .padding(horizontal = 6.dp, vertical = 7.dp),
    Arrangement.SpaceBetween,
    Alignment.CenterHorizontally
  ) {
    val autoRole = roleTag.ifBlank {
      when {
        active && rms > 0.14f -> "NOW PLAYING // AGENT"
        active -> "LIVE INPUT // USER"
        else -> "STANDBY // RADIO"
      }
    }
    RetroRadioEq(
      active = active,
      level = rms,
      tickerText = tickerText.ifBlank { modelTag },
      roleTag = autoRole,
      modifier = Modifier.fillMaxWidth().height(76.dp)
    )
    DeckKey(
      "СТОП", Modifier.fillMaxWidth().height(23.dp),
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
        fontSize = 8.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(start = 10.dp)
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
    Modifier.size(108.dp, 96.dp)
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
        lineTo(76f * sx, 97f * sy)
      }
      drawPath(
        ambArc, DkAmb,
        style = androidx.compose.ui.graphics.drawscope.Stroke(5.5f * sx, cap = StrokeCap.Round)
      )
      drawPath(
        gryArc, DkBrd,
        style = androidx.compose.ui.graphics.drawscope.Stroke(5.5f * sx, cap = StrokeCap.Round)
      )
      drawPath(tri, if (down) DkCyn.copy(alpha = 0.25f) else Color(0xFF1B1F21))
      drawPath(tri, (if (down) DkCyn else DkAmb).copy(alpha = if (down) 0.2f + rms * 0.45f else 0.28f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 8.dp.toPx()))
      drawPath(tri, DkAmb, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.6.dp.toPx()))
      val cx = size.width / 2f
      val cy = size.height * 0.56f
      val inn = androidx.compose.ui.graphics.Path().apply {
        moveTo(cx, cy - size.height * 0.25f)
        lineTo(cx + size.width * 0.27f, cy + size.height * 0.22f)
        lineTo(cx - size.width * 0.27f, cy + size.height * 0.22f)
        close()
      }
      drawPath(
        inn,
        (if (down) DkCyn else DkTxt).copy(alpha = 0.55f),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
      )
      drawPath(
        tri, if (down) DkAmb else DkTxt,
        style = androidx.compose.ui.graphics.drawscope.Stroke(if (down) 2.5f + rms * 3f else 1.8.dp.toPx())
      )
    }
    if (down) {
      Box(
        Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth(0.72f)
          .height(3.dp)
          .background(DkCyn)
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
  var dn by remember { mutableStateOf(false) }
  val well = tagShape(9f)
  val cap = tagShape(6f)
  Box(
    Modifier.width(80.dp).height(36.dp)
      .background(Color(0xFF0E0405), well)
      .border(1.5.dp, Color(0xFF2B090D), well)
      .padding(3.dp)
      .pointerInteropFilter { e ->
        when (e.actionMasked) {
          MotionEvent.ACTION_DOWN -> {
            dn = true
            t0 = System.currentTimeMillis(); true
          }
          MotionEvent.ACTION_UP -> {
            dn = false
            val dt = System.currentTimeMillis() - t0
            if (dt >= 700L) onHold() else onTap()
            true
          }
          MotionEvent.ACTION_CANCEL -> {
            dn = false; true
          }
          else -> false
        }
      }
  ) {
    Row(
      Modifier.fillMaxSize()
        .background(
          Brush.horizontalGradient(
            0.0f to Color(0xFF4A1117),
            0.40f to Color(0xFF3A0C11),
            0.46f to Color(0xFF1A0406),
            0.54f to Color(0xFF2E090D),
            1.0f to Color(0xFF451016)
          ),
          cap
        )
        .border(
          1.dp,
          Brush.verticalGradient(
            listOf(
              Color(if (dn) 0xFF3E0E13 else 0xFF8A2832),
              Color(0xFF26070A),
              Color(0xFF5A161D)
            )
          ),
          cap
        )
        .padding(horizontal = 10.dp),
      Arrangement.SpaceBetween,
      Alignment.CenterVertically
    ) {
      Text(
        "OFF",
        color = Color(0xFFC96A73),
        fontFamily = Mono, fontSize = 11.sp,
        fontWeight = FontWeight.ExtraBold
      )
      Box(
        Modifier.size(16.dp),
        Alignment.Center
      ) {
        Box(
          Modifier.size(16.dp).background(
            Brush.radialGradient(
              listOf(
                Color(0x99FF2E3B),
                Color(0x00FF2E3B)
              )
            ),
            CircleShape
          )
        )
        Box(
          Modifier.size(8.dp)
            .background(Color(0xFFFF2E3B), CircleShape)
            .border(1.dp, Color(0xFF3A060A), CircleShape),
          Alignment.Center
        ) {
          Box(
            Modifier.size(3.5.dp)
              .background(Color(0xFFFFC2C6), CircleShape)
          )
        }
      }
    }
  }
}
