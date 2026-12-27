package local.aideck.compose
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.*

object DeckHubNav {
  var overview by mutableStateOf(false)
  var slideId by mutableStateOf("")
  val openTabs = androidx.compose.runtime.mutableStateListOf<String>()
  val minTabs = androidx.compose.runtime.mutableStateListOf<String>()
  var lastSel by mutableStateOf("02")
}

val deckSlideOrder = listOf("01", "02", "03", "04", "05", "06", "07", "08", "09")

private val deckSlideTitles = mapOf(
  "01" to "SYS-CTRL // МОДЕЛЬ И ОЗУ",
  "02" to "CHAT-CODE // ЧАТ И TTS",
  "03" to "3D-BOB // STL И СЛАЙСЕР",
  "04" to "IMG-SD // ГЕНЕРАЦИЯ",
  "05" to "OUT-FILES // АРХИВ",
  "06" to "SETTINGS // ТЕМЫ И UI",
  "07" to "MODEL-HUB // HF ПОИСК",
  "08" to "WEB-DECK // РИДЕР",
  "09" to "TERMUX-SH // КОНСОЛЬ"
)

@Composable
private fun CutFrame(
  accent: Color,
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit
) {
  Box(modifier) {
    Canvas(Modifier.matchParentSize()) {
      val cut = 11.dp.toPx()
      val p = Path().apply {
        moveTo(0f, 0f); lineTo(size.width, 0f)
        lineTo(size.width, size.height - cut)
        lineTo(size.width - cut, size.height)
        lineTo(0f, size.height); close()
      }
      drawPath(p, Color(0xDC0B0F14))
      drawPath(p, accent, style = Stroke(1.2.dp.toPx()))
    }
    Column(Modifier.fillMaxSize().padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
  }
}

@Composable
private fun DeckBarStrip(tint: Color, mod: Modifier = Modifier) {
  Canvas(mod.fillMaxWidth().height(11.dp)) {
    val pat = intArrayOf(3, 1, 2, 1, 4, 2, 1, 3, 1, 2, 1, 3, 2, 1, 4)
    val step = size.width / (pat.sum() + pat.size).toFloat()
    var x = 0f
    pat.forEachIndexed { i, w ->
      val bw = w * step
      val a = if (i % 3 == 0) 0.9f else 0.4f
      drawRect(tint.copy(a), androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Size(bw, size.height))
      x += bw + step
    }
  }
}

@Composable
private fun DeckStatusBanner(sel: String, st: String, text: String, progress: Float) {
  Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(Color(0xFF0B1014)).border(1.dp, DkBrd)) {
    Box(Modifier.width(18.dp).fillMaxHeight().background(Color(0xFFD5DCE2)), Alignment.Center) {
      Text("AT // $sel", color = Color(0xFF0B1014), fontFamily = Mono, fontSize = 5.5.sp,
        fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
        modifier = Modifier.requiredWidth(56.dp).graphicsLayer { rotationZ = -90f })
    }
    Box(Modifier.weight(1f).padding(8.dp, 6.dp)) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
          Text("$sel · ${st.take(10)}", color = DkAmb, fontFamily = Mono, fontSize = 6.sp, maxLines = 1)
          Text("${(progress * 100).toInt().toString().padStart(2, '0')}%", color = DkMut, fontFamily = Mono, fontSize = 6.sp)
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(Color(0xFF28323A))) {
          Box(Modifier.fillMaxWidth(progress.coerceIn(0.05f, 1f)).fillMaxHeight().background(DkAmb))
        }
        Text(text.ifBlank { "КАНАЛ ГОТОВ..." }, color = DkTxt, fontFamily = Mono, fontSize = 8.sp,
          modifier = Modifier.padding(top = 2.dp, end = 14.dp, bottom = 2.dp))
      }
      Canvas(Modifier.align(Alignment.BottomEnd).size(12.dp)) {
        val stp = 4.dp.toPx(); val r = 1.dp.toPx()
        for (rw in 0..2) for (cl in 0..2) if (rw + cl >= 2) {
          drawCircle(Color(0xFFD5DCE2), r, androidx.compose.ui.geometry.Offset(cl * stp + r, rw * stp + r))
        }
      }
    }
  }
}
@Composable
private fun DeckFreeWindow(
  id: String,
  sp: android.content.SharedPreferences,
  isLand: Boolean,
  locked: Boolean,
  tileMode: Boolean,
  isFocused: Boolean,
  onFocus: () -> Unit,
  resetTick: Int,
  defX: Float,
  defY: Float,
  defW: Float,
  defH: Float,
  areaW: androidx.compose.ui.unit.Dp,
  areaH: androidx.compose.ui.unit.Dp,
  accent: Color,
  rotY: Float = 0f,
  content: @Composable ColumnScope.() -> Unit
) {
  val pfx = "fw_${if (isLand) "L" else "P"}_${id}_"
  var fx by remember(pfx, resetTick, tileMode) { mutableFloatStateOf(if (tileMode) defX else sp.getFloat("${pfx}x", defX).coerceIn(0f, 0.88f)) }
  var fy by remember(pfx, resetTick, tileMode) { mutableFloatStateOf(if (tileMode) defY else sp.getFloat("${pfx}y", defY).coerceIn(0f, 0.94f)) }
  var fw by remember(pfx, resetTick, tileMode) { mutableFloatStateOf(if (tileMode) defW else sp.getFloat("${pfx}w", defW).coerceIn(0.12f, 1f)) }
  var fh by remember(pfx, resetTick, tileMode) { mutableFloatStateOf(if (tileMode) defH else sp.getFloat("${pfx}h", defH).coerceIn(0.05f, 1f)) }
  fun save() {
    val sx = (kotlin.math.round(fx * 50f) / 50f).coerceIn(0f, (1f - fw).coerceAtLeast(0f))
    val sy = (kotlin.math.round(fy * 50f) / 50f).coerceIn(0f, (1f - fh).coerceAtLeast(0f))
    val sw = (kotlin.math.round(fw * 50f) / 50f).coerceIn(0.12f, 1f)
    val sh = (kotlin.math.round(fh * 50f) / 50f).coerceIn(0.05f, 1f)
    fx = sx; fy = sy; fw = sw; fh = sh
    sp.edit().putFloat("${pfx}x", sx).putFloat("${pfx}y", sy)
      .putFloat("${pfx}w", sw).putFloat("${pfx}h", sh).apply()
  }
  val wPx = with(androidx.compose.ui.platform.LocalDensity.current) { areaW.toPx().coerceAtLeast(1f) }
  val hPx = with(androidx.compose.ui.platform.LocalDensity.current) { areaH.toPx().coerceAtLeast(1f) }
  Box(
    Modifier
      .offset(x = areaW * fx, y = areaH * fy)
      .size(width = areaW * fw, height = areaH * fh)
      .then(Modifier.graphicsLayer { shadowElevation = if (isFocused) 8f else 0f })
      .clickable(enabled = locked) { onFocus() }
      .graphicsLayer {
        rotationY = rotY
        cameraDistance = 12f * density
      }
      .then(
        if (locked || tileMode) Modifier else Modifier.pointerInput(pfx, locked) {
          detectDragGestures(
            onDragEnd = { save() },
            onDrag = { ch, drag ->
              ch.consume()
              fx = (fx + drag.x / wPx).coerceIn(0f, (1f - fw).coerceAtLeast(0f))
              fy = (fy + drag.y / hPx).coerceIn(0f, (1f - fh).coerceAtLeast(0f))
            }
          )
        }
      )
  ) {
    CutFrame(if (!locked) DkCyn else if (isFocused) DkAmb else accent, Modifier.fillMaxSize(), content)
    if (!locked && !tileMode) {
      Text(
        "${(fx * 100).toInt()},${(fy * 100).toInt()} ${(fw * 100).toInt()}x${(fh * 100).toInt()}",
        color = DkAmb,
        fontFamily = Mono,
        fontSize = 5.5.sp,
        modifier = Modifier
          .align(Alignment.BottomStart)
          .background(Color(0xCC070A0E))
          .padding(horizontal = 3.dp, vertical = 1.dp)
      )
            Text(
        id.uppercase(),
        color = Color(0xFF0A0E12),
        fontFamily = Mono,
        fontSize = 6.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
          .align(Alignment.TopEnd)
          .background(DkCyn.copy(0.9f))
          .padding(horizontal = 4.dp, vertical = 1.dp)
      )
      Box(
        Modifier.align(Alignment.BottomEnd).size(20.dp)
          .background(DkAmb.copy(0.85f))
          .clickable {
            fx = defX; fy = defY; fw = defW; fh = defH
            sp.edit().remove("${pfx}x").remove("${pfx}y")
              .remove("${pfx}w").remove("${pfx}h").apply()
          }
          .pointerInput(pfx, locked) {
            detectDragGestures(
              onDragEnd = { save() },
              onDrag = { ch, drag ->
                ch.consume()
                fw = (fw + drag.x / wPx).coerceIn(0.12f, (1f - fx).coerceAtLeast(0.12f))
                fh = (fh + drag.y / hPx).coerceIn(0.05f, (1f - fy).coerceAtLeast(0.05f))
              }
            )
          },
        Alignment.Center
      ) {
        Text("◢", color = Color(0xFF0A0E12), fontFamily = Mono, fontSize = 8.sp)
      }
    }
  }
}

@Composable
fun DeckWindowDockOverlay(
  activeId: String,
  onSelect: (String) -> Unit,
  onCloseTab: (String) -> Unit,
  onMinimize: (String) -> Unit,
  onAddNext: () -> Unit,
  modifier: Modifier = Modifier
) {
  LaunchedEffect(activeId) {
    if (activeId.isNotEmpty() && activeId !in DeckHubNav.openTabs) {
      DeckHubNav.openTabs.add(activeId)
    }
    DeckHubNav.minTabs.remove(activeId)
  }
  Column(
    modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    Row(
      Modifier.fillMaxWidth()
        .background(Color(0x99070A0E))
        .border(1.dp, DkBrd)
        .padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(
        Modifier.weight(1f).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
      DeckHubNav.openTabs.toList().forEach { tid ->
        val act = tid == activeId
        Row(
          Modifier.background(if (act) DkAmb.copy(0.22f) else Color(0xFF0E141A))
            .border(1.dp, if (act) DkAmb else DkBrd)
            .clickable { onSelect(tid) }
            .padding(horizontal = 5.dp, vertical = 2.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(tid, color = if (act) DkAmb else DkCyn, fontFamily = Mono,
            fontSize = 6.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
          Text("×", color = DkMut, fontFamily = Mono, fontSize = 7.sp,
            modifier = Modifier.clickable { onCloseTab(tid) })
        }
      }
      }
      DeckKey("+", border = DkCyn, textCol = DkCyn) { onAddNext() }
      DeckKey("_", border = DkAmb, textCol = DkAmb) { onMinimize(activeId) }
    }
    if (DeckHubNav.minTabs.isNotEmpty()) {
      Row(
        Modifier.fillMaxWidth()
          .background(Color(0xAA05090E))
          .border(1.dp, DkCyn.copy(0.6f))
          .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("MIN", color = DkCyn, fontFamily = Mono, fontSize = 6.sp, fontWeight = FontWeight.Bold)
        val dockView = androidx.compose.ui.platform.LocalView.current
        Row(
          Modifier.weight(1f).horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
        DeckHubNav.minTabs.toList().forEach { mid ->
          Row(
            Modifier.background(Color(0xFF0C141C))
              .border(1.dp, DkCyn.copy(0.75f))
              .clickable {
                dockView.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                DeckHubNav.minTabs.remove(mid)
                if (mid !in DeckHubNav.openTabs) DeckHubNav.openTabs.add(mid)
                onSelect(mid)
              }
              .padding(horizontal = 5.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(mid, color = DkTxt, fontFamily = Mono, fontSize = 6.5.sp, maxLines = 1)
            Text("×", color = DkMut, fontFamily = Mono, fontSize = 7.sp,
              modifier = Modifier.clickable {
                dockView.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                DeckHubNav.minTabs.remove(mid)
              })
          }
        }
        }
        if (DeckHubNav.minTabs.size >= 2) {
          DeckKey("×ВСЕ", border = DkMut, textCol = DkMut) {
            dockView.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
            DeckHubNav.minTabs.clear()
          }
        }
      }
    }
  }
}

@Composable
fun CyberOverviewPane(d: DeckState, onClassic: () -> Unit) {
  var sel by remember { mutableStateOf(DeckHubNav.lastSel) }
  var entered by remember { mutableStateOf(false) }
  var exiting by remember { mutableStateOf(false) }
  var demoPreview by remember { mutableStateOf(false) }
  var lastSelAt by remember { mutableLongStateOf(0L) }
  var focusedWin by remember { mutableStateOf("dir") }
  var prevSel by remember { mutableStateOf("02") }
  var trackedSel by remember { mutableStateOf(sel) }
  LaunchedEffect(sel) {
    if (sel != trackedSel) {
      prevSel = trackedSel
      trackedSel = sel
    }
  }
  var cmdOpen by remember { mutableStateOf(false) }
  var jobsOpen by remember { mutableStateOf(false) }
  var cmdQuery by remember { mutableStateOf("") }
  var tileMode by remember { mutableStateOf(d.sp.getBoolean("fw_tile", true)) }
  var cursorOn by remember { mutableStateOf(false) }
  var curX by remember { mutableFloatStateOf(0.5f) }
  var curY by remember { mutableFloatStateOf(0.5f) }
  var winLocked by remember { mutableStateOf(d.sp.getBoolean("fw_locked", true)) }
  var resetTick by remember { mutableIntStateOf(0) }
  var fromScroll by remember { mutableStateOf(false) }
  LaunchedEffect(exiting) {
    if (exiting) {
      kotlinx.coroutines.delay(190L)
      onClassic()
    }
  }
  LaunchedEffect(Unit) { exiting = false; demoPreview = false; entered = true }
  val openP by androidx.compose.animation.core
    .animateFloatAsState(
      targetValue = if (entered) 1f else 0f,
      animationSpec = androidx.compose.animation.core
        .spring(dampingRatio = 0.80f, stiffness = 300f),
      label = "hub3dOpen"
    )
  val dirInf = androidx.compose.animation.core.rememberInfiniteTransition(label = "dirP")
  val dirPulse by dirInf.animateFloat(
    initialValue = 0.50f,
    targetValue = 1.0f,
    animationSpec = androidx.compose.animation.core.infiniteRepeatable(
      animation = androidx.compose.animation.core.tween(950),
      repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
    ),
    label = "dirPulse"
  )
  val isLand = androidx.compose.ui.platform
    .LocalConfiguration.current.orientation ==
    android.content.res.Configuration.ORIENTATION_LANDSCAPE
  val shortNames = mapOf(
    "01" to "SYS", "02" to "CHAT", "03" to "3D",
    "04" to "IMG", "05" to "FILE", "06" to "CONF",
    "07" to "HUB", "08" to "WEB", "09" to "SH"
  )
  Box(Modifier.fillMaxSize()) {
    Box(
      Modifier.fillMaxSize()
        .background(Color(0x2804080E))
        .dotGrid()
        .graphicsLayer { alpha = 0.88f }
    )
    Box(Modifier.fillMaxSize().background(Color(0x4404070B)))
    Column(
      Modifier.fillMaxSize()
        .statusBarsPadding().navigationBarsPadding()
        .padding(6.dp)
        .graphicsLayer {
          val sc = 1.12f - 0.12f * openP
          scaleX = sc; scaleY = sc
          alpha = openP.coerceIn(0f, 1f)
          cameraDistance = 18f * density
        },
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          if (demoPreview) "▮▮ COMLINK // $sel [DEMO]" else "▮▮ COMLINK // $sel",
          color = if (demoPreview) DkCyn else DkAmb,
          fontFamily = Mono,
          fontSize = 9.sp,
          modifier = Modifier.clickable { demoPreview = !demoPreview }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
          DeckKey("TAB ▸", border = DkBrd, textCol = DkCyn) {
            val order = listOf("dir", "av", "eq", "vol", "st", "pv")
            val i = order.indexOf(focusedWin)
            focusedWin = order[(i + 1) % order.size]
          }
          DeckKey(if (winLocked) "ПРАВКА ОКОН" else "ЗАКРЕПИТЬ", border = if (winLocked) DkBrd else DkAmb, textCol = if (winLocked) DkTxt else DkAmb) {
            winLocked = !winLocked
            d.sp.edit().putBoolean("fw_locked", winLocked).apply()
          }
          if (!winLocked) {
            DeckKey("СБРОС", border = DkCyn, textCol = DkCyn) {
              d.sp.edit().apply { d.sp.all.keys.filter { it.startsWith("fw_") && it != "fw_locked" }.forEach { remove(it) } }.apply()
              resetTick += 1
            }
          }
          DeckKey("СЛАЙД $sel", border = DkCyn, textCol = DkCyn) {
            if (!exiting) {
              DeckHubNav.lastSel = sel
              DeckHubNav.slideId = sel
            }
          }
          DeckKey("КЛАССИКА", border = DkAmb, textCol = DkAmb) {
            exiting = true
          }
        }
      }
      val dirList: @Composable ColumnScope.() -> Unit = {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
          Text("КАНАЛЫ", color = DkMut, fontFamily = Mono, fontSize = 6.sp,
            modifier = Modifier.border(1.dp, DkBrd).padding(5.dp, 2.dp))
          Text("DIRECTORY // 01–09", color = Color(0xFF0A0E12), fontFamily = Mono, fontSize = 6.sp,
            fontWeight = FontWeight.Bold, maxLines = 1,
            modifier = Modifier.weight(1f).background(DkAmb).padding(5.dp, 2.dp))
        }
        val selIdx = deckSlideOrder.indexOf(sel).coerceAtLeast(0)
        val dirScroll = rememberScrollState()
        val dens = androidx.compose.ui.platform.LocalDensity.current
        val rowStepPx = with(dens) { 33.dp.toPx() }
        val detView = androidx.compose.ui.platform.LocalView.current
        androidx.compose.runtime.SideEffect { detView.isHapticFeedbackEnabled = true }

        LaunchedEffect(selIdx, rowStepPx) {
          if (!dirScroll.isScrollInProgress && !fromScroll) {
            dirScroll.animateScrollTo((selIdx * rowStepPx).toInt())
          }
          fromScroll = false
        }

        LaunchedEffect(dirScroll, rowStepPx) {
          var prevDet = -1
          val vib = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            (detView.context.getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE)
              as? android.os.VibratorManager)?.defaultVibrator
          } else {
            @Suppress("DEPRECATION")
            detView.context.getSystemService(android.content.Context.VIBRATOR_SERVICE)
              as? android.os.Vibrator
          }
          androidx.compose.runtime.snapshotFlow {
            kotlin.math.round(dirScroll.value / rowStepPx.coerceAtLeast(1f)).toInt()
              .coerceIn(0, deckSlideOrder.lastIndex)
          }.collect { det ->
            if (prevDet != -1 && det != prevDet) {
              val atEdge = det == 0 || det == deckSlideOrder.lastIndex
              val ms = if (atEdge) 46L else 32L
              val amp = 255
              if (vib != null && vib.hasVibrator()) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                  val va = android.os.VibrationAttributes.Builder()
                    .setUsage(android.os.VibrationAttributes.USAGE_TOUCH)
                    .build()
                  vib.vibrate(android.os.VibrationEffect.createOneShot(ms, amp), va)
                } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                  vib.vibrate(android.os.VibrationEffect.createOneShot(ms, amp))
                } else {
                  @Suppress("DEPRECATION")
                  vib.vibrate(ms)
                }
              }
              @Suppress("DEPRECATION")
              detView.performHapticFeedback(
                android.view.HapticFeedbackConstants.VIRTUAL_KEY,
                android.view.HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
              )
              val nextId = deckSlideOrder[det]
              if (dirScroll.isScrollInProgress && nextId != sel) {
                fromScroll = true
                sel = nextId
                DeckHubNav.lastSel = nextId
                lastSelAt = android.os.SystemClock.uptimeMillis()
              }
            }
            prevDet = det
          }
        }

        var hadDrag by remember { mutableStateOf(false) }
        LaunchedEffect(dirScroll.isScrollInProgress, rowStepPx) {
          if (dirScroll.isScrollInProgress) {
            hadDrag = true
          } else if (hadDrag) {
            hadDrag = false
            val snap = kotlin.math.round(dirScroll.value / rowStepPx.coerceAtLeast(1f)).toInt()
              .coerceIn(0, deckSlideOrder.lastIndex)
            dirScroll.animateScrollTo((snap * rowStepPx).toInt())
          }
        }

        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).then(
        if (!cursorOn) Modifier else Modifier.pointerInput(Unit) {
          detectTapGestures {
            val hit = when {
              isLand && curX < 0.38f -> "dir"
              isLand && curX < 0.56f && curY < 0.33f -> "av"
              isLand && curX < 0.56f && curY < 0.48f -> "eq"
              isLand && curX < 0.56f -> "vol"
              isLand && curY < 0.42f -> "st"
              isLand -> "pv"
              curY < 0.33f && curX < 0.34f -> "av"
              curY < 0.33f -> "st"
              curY < 0.69f -> "dir"
              else -> "pv"
            }
            if (hit == "vol") d.vDown = !d.vDown
            else if (hit == "dir") {
              val curI = deckSlideOrder.indexOf(sel).coerceAtLeast(0)
              val step = if (curY < 0.45f) -1 else 1
              val nxt = deckSlideOrder[(curI + step + deckSlideOrder.size) % deckSlideOrder.size]
              sel = nxt
              DeckHubNav.lastSel = nxt
            }
            else if (hit == "pv" && focusedWin == "pv") DeckHubNav.slideId = sel
            focusedWin = hit
          }
        }.pointerInput("cursorDrag") {
          detectDragGestures { ch, drag ->
            ch.consume()
            curX = (curX + drag.x / size.width.coerceAtLeast(1)).coerceIn(0.02f, 0.98f)
            curY = (curY + drag.y / size.height.coerceAtLeast(1)).coerceIn(0.02f, 0.98f)
          }
        }
      )) {
          val edgePad = ((maxHeight - 30.dp) * 0.5f).coerceAtLeast(12.dp)
          Column(
            Modifier.fillMaxSize().verticalScroll(dirScroll).padding(vertical = edgePad),
            verticalArrangement = Arrangement.spacedBy(3.dp)
          ) {
            deckSlideOrder.forEachIndexed { idx, id ->
              val act = sel == id
              val fg = if (act) Color(0xFF0A0E12) else DkTxt
              val lbl = if (isLand) (deckSlideTitles[id] ?: id) else "$id ${shortNames[id] ?: ""}"
              Row(
                Modifier.fillMaxWidth().height(30.dp).graphicsLayer {
                  val centerIdx = dirScroll.value / rowStepPx.coerceAtLeast(1f)
                  val delta = idx - centerIdx
                  val dAbs = kotlin.math.abs(delta).coerceAtMost(4f)
                  val sc = (1f - dAbs * 0.055f).coerceIn(0.78f, 1f)
                  scaleX = sc
                  scaleY = sc
                  alpha = (1f - dAbs * 0.17f).coerceIn(0.32f, 1f)
                  rotationX = (delta * -16f).coerceIn(-48f, 48f)
                  cameraDistance = 9f * density
                }.background(if (act) DkAmb else Color(0xFF10151B))
                  .border(1.dp, if (act) DkAmb.copy(dirPulse) else DkBrd)
                  .clickable {
                    val now = android.os.SystemClock.uptimeMillis()
                    if (sel == id && now - lastSelAt > 180L) DeckHubNav.slideId = id
                    else if (sel != id) { fromScroll = false; sel = id; DeckHubNav.lastSel = id; lastSelAt = now }
                  }
                  .padding(horizontal = 5.dp),
                Arrangement.spacedBy(4.dp), Alignment.CenterVertically
              ) {
                DeckTabIcon(id, if (act) Color(0xFF0A0E12) else DkCyn)
                Text(lbl, color = fg, fontWeight = if (act) FontWeight.Bold else FontWeight.Normal,
                  fontFamily = Mono, fontSize = 6.5.sp, maxLines = 1, modifier = Modifier.weight(1f))
                if (act) Text("»", color = Color(0xFF0A0E12), fontFamily = Mono, fontSize = 7.sp)
              }
            }
          }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.End) {
          Text("ЗАКРЫТЬ", color = DkAmb, fontFamily = Mono, fontSize = 6.sp,
            modifier = Modifier.border(1.dp, DkAmb.copy(0.75f)).clickable { exiting = true }.padding(5.dp, 1.5.dp))
        }
      }
      val avOnlyCard: @Composable ColumnScope.() -> Unit = {
        val av = d.avBmp
        val avMod = Modifier.fillMaxSize().border(1.dp, DkCyn)
        if (av != null) {
          Image(av.asImageBitmap(), null, avMod, contentScale = ContentScale.Crop)
        } else {
          Box(avMod.background(DkWell), Alignment.Center) {
            Text("HOLO", color = DkCyn, fontFamily = Mono, fontSize = 7.sp)
          }
        }
      }
      val eqOnlyCard: @Composable ColumnScope.() -> Unit = {
        RetroRadioEq(
          active = demoPreview || d.vDown || d.st.contains("ГОВОРИТ"),
          level = d.rms,
          tickerText = if (demoPreview) "PACIFIC DREAM 108.9" else if (d.vDown) d.prompt else d.reply.ifBlank { d.selLlm },
          roleTag = if (d.vDown) "LIVE // USER" else "LINK // AGENT",
          modifier = Modifier.fillMaxSize()
        )
      }
      val volOnlyCard: @Composable ColumnScope.() -> Unit = {
        val rec = d.vDown
        val ic = if (rec) DkCyn else DkAmb
        Row(
          Modifier.fillMaxSize()
            .background(if (rec) DkCyn.copy(0.14f) else Color(0xFF10151B))
            .border(1.dp, ic)
            .clickable { d.vDown = !d.vDown }
            .padding(horizontal = 8.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Canvas(Modifier.size(12.dp)) {
            val st = androidx.compose.ui.graphics.drawscope.Stroke(1.3.dp.toPx())
            val w = size.width; val h = size.height
            drawRoundRect(
              ic,
              androidx.compose.ui.geometry.Offset(w * 0.30f, h * 0.08f),
              androidx.compose.ui.geometry.Size(w * 0.40f, h * 0.50f),
              androidx.compose.ui.geometry.CornerRadius(w * 0.20f, w * 0.20f),
              style = st
            )
            drawArc(
              ic, 0f, 180f, false,
              androidx.compose.ui.geometry.Offset(w * 0.16f, h * 0.24f),
              androidx.compose.ui.geometry.Size(w * 0.68f, h * 0.48f),
              style = st
            )
            drawLine(ic, androidx.compose.ui.geometry.Offset(w * 0.50f, h * 0.72f),
              androidx.compose.ui.geometry.Offset(w * 0.50f, h * 0.92f), st.width)
            drawLine(ic, androidx.compose.ui.geometry.Offset(w * 0.28f, h * 0.92f),
              androidx.compose.ui.geometry.Offset(w * 0.72f, h * 0.92f), st.width)
          }
          Spacer(Modifier.width(6.dp))
          Text(
            if (rec) "MIC · ON" else "MIC",
            color = ic,
            fontFamily = Mono,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
          )
        }
      }
      val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
      LaunchedEffect(sel) {
        if (!fromScroll) haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
      }
      val pGlitch = remember { androidx.compose.animation.core.Animatable(0f) }
      LaunchedEffect(sel) {
        pGlitch.snapTo(1f)
        pGlitch.animateTo(0f, androidx.compose.animation.core.tween(210))
      }
      val previewPane: @Composable ColumnScope.() -> Unit = {
        val pg = pGlitch.value
        val nTitle = deckSlideTitles[sel] ?: "NODE $sel"
        val hint = when (sel) {
          "01" -> "LLM: ${d.selLlm.ifBlank { "AUTO" }} · ${d.badge}"
          "02" -> "CHAT/TTS: ${d.reply.ifBlank { "ОЖИДАНИЕ" }.take(32)}"
          "03" -> "3D-BOB: .PIPE -> STL · ${d.st}"
          "04" -> "IMG-SD: ГАЛЕРЕЯ И ГЕНЕРАЦИЯ"
          "05" -> "AI-OUT: ЛОКАЛЬНЫЕ ФАЙЛЫ"
          "06" -> "SETTINGS: ТЕМА И UI"
          "07" -> "MODEL-HUB: ПОИСК HF"
          "08" -> "WEB-DECK: РИДЕР"
          else -> "TERMUX-SH: КОНСОЛЬ"
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
          Column(
            Modifier.fillMaxSize().graphicsLayer {
              translationX = pg * 10f
              scaleX = 1f - pg * 0.20f
              alpha = 1f - pg * 0.28f
            },
            verticalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
              Text("[$sel] $nTitle", color = DkAmb, fontFamily = Mono,
                fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                softWrap = false,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 6.dp))
              Text("СЛАЙД ↗", color = DkCyn, fontFamily = Mono, fontSize = 6.5.sp,
                modifier = Modifier.border(1.dp, DkCyn.copy(0.8f))
                  .clickable { DeckHubNav.slideId = sel }.padding(4.dp, 1.dp))
            }
            Text(hint, color = DkCyn, fontFamily = Mono, fontSize = 6.5.sp,
              maxLines = 1, softWrap = false,
              overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF0C1217))
              .border(1.dp, DkBrd).padding(6.dp)) {
              Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
              val rows = when (sel) {
                "01" -> listOf("МОДЕЛЬ" to d.selLlm.ifBlank { "AUTO" }, "ПАМЯТЬ" to d.badge, "СТАТУС" to d.st)
                "02" -> listOf(
                  "ЗАПРОС" to (if (demoPreview) "СОБЕРИ КОРПУС ПОД A1 MINI" else d.prompt.ifBlank { "—" }).take(28),
                  "ОТВЕТ" to (if (demoPreview) "МОДЕЛЬ .PIPE ГОТОВА // 42 МИН" else d.reply.ifBlank { "ОЖИДАНИЕ" }).take(28),
                  "ГОЛОС" to if (d.vDown || demoPreview) "АКТИВЕН" else "ГОТОВ"
                )
                "03" -> listOf("КОНВЕЙЕР" to ".PIPE -> STL", "ПРИНТЕР" to "A1 MINI", "СТАТУС" to d.st)
                "04" -> listOf("ГЕНЕРАТОР" to "IMG-SD", "КАТАЛОГ" to "SD GALLERY", "СТАТУС" to d.st)
                "05" -> listOf("РАЗДЕЛ" to "AI-OUT", "РЕЖИМ" to "ЛОКАЛЬНЫЕ ФАЙЛЫ", "СТАТУС" to d.st)
                "06" -> listOf("ТЕМА" to "CYBER AMBER/CYAN", "ШРИФТ" to "CHAKRA MONO", "ЭКРАН" to if (isLand) "LANDSCAPE" else "PORTRAIT")
                "07" -> listOf("ИСТОЧНИК" to "HUGGING FACE", "РЕЖИМ" to "ПОИСК МОДЕЛЕЙ", "СТАТУС" to d.st)
                "08" -> listOf("МОДУЛЬ" to "WEB-DECK", "РЕЖИМ" to "РИДЕР", "СЛОТ" to "08 / 09")
                else -> listOf("ОБОЛОЧКА" to "TERMUX-SH", "РЕЖИМ" to "КОНСОЛЬ", "СЛОТ" to "09 / 09")
              }
              rows.forEach { (k, v) ->
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                  Text(k, color = DkMut, fontFamily = Mono, fontSize = 6.sp, maxLines = 1)
                  Text(v, color = DkTxt, fontFamily = Mono, fontSize = 6.5.sp, maxLines = 1,
                    softWrap = false,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f))
                }
              }
            }
            }
          }
          if (pg > 0.03f) {
            Canvas(Modifier.matchParentSize()) {
              val dx = pg * 11.dp.toPx()
              val stroke = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx())
              drawRect(Color(0xFFFF3B5C).copy(0.55f * pg),
                androidx.compose.ui.geometry.Offset(-dx, 0f), size, style = stroke)
              drawRect(DkCyn.copy(0.55f * pg),
                androidx.compose.ui.geometry.Offset(dx, 0f), size, style = stroke)
              drawRect(DkAmb.copy(0.42f * pg),
                androidx.compose.ui.geometry.Offset(0f, -dx * 0.35f), size, style = stroke)
              drawRect(DkAmb.copy(0.26f * pg),
                androidx.compose.ui.geometry.Offset(dx, size.height * 0.56f),
                androidx.compose.ui.geometry.Size(size.width, size.height * 0.12f))
              drawRect(DkCyn.copy(0.75f * pg),
                androidx.compose.ui.geometry.Offset(0f, size.height * (1f - pg)),
                androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx()))
            }
          }
        }
      }
      BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
        val aw = maxWidth
        val ah = maxHeight
        if (!winLocked) {
          Canvas(Modifier.fillMaxSize()) {
            val step = 10
            for (i in 1 until step) {
              val gx = size.width * (i / step.toFloat())
              val gy = size.height * (i / step.toFloat())
              val major = i == 5
              val col = if (major) DkAmb.copy(0.28f) else DkCyn.copy(0.14f)
              drawLine(col, androidx.compose.ui.geometry.Offset(gx, 0f),
                androidx.compose.ui.geometry.Offset(gx, size.height), 1f)
              drawLine(col, androidx.compose.ui.geometry.Offset(0f, gy),
                androidx.compose.ui.geometry.Offset(size.width, gy), 1f)
            }
          }
        }
        DeckFreeWindow(
          "dir", d.sp, isLand, winLocked, tileMode, focusedWin == "dir", { focusedWin = "dir" }, resetTick,
          defX = 0.01f, defY = if (isLand) 0.04f else 0.34f,
          defW = if (isLand) 0.36f else 0.98f, defH = if (isLand) 0.90f else 0.34f,
          aw, ah, DkAmb, rotY = (if (isLand) 14f else 6f) * openP, content = dirList
        )
        DeckFreeWindow(
          "av", d.sp, isLand, winLocked, tileMode, focusedWin == "av", { focusedWin = "av" }, resetTick,
          defX = if (isLand) 0.39f else 0.01f, defY = if (isLand) 0.04f else 0.01f,
          defW = if (isLand) 0.16f else 0.32f, defH = if (isLand) 0.28f else 0.16f,
          aw, ah, DkCyn, rotY = -7f * openP, content = avOnlyCard
        )
        DeckFreeWindow(
          "eq", d.sp, isLand, winLocked, tileMode, focusedWin == "eq", { focusedWin = "eq" }, resetTick,
          defX = if (isLand) 0.39f else 0.01f, defY = if (isLand) 0.34f else 0.18f,
          defW = if (isLand) 0.16f else 0.32f, defH = if (isLand) 0.13f else 0.09f,
          aw, ah, DkCyn, rotY = -8f * openP, content = eqOnlyCard
        )
        DeckFreeWindow(
          "vol", d.sp, isLand, winLocked, tileMode, focusedWin == "vol", { focusedWin = "vol" }, resetTick,
          defX = if (isLand) 0.39f else 0.01f, defY = if (isLand) 0.48f else 0.28f,
          defW = if (isLand) 0.16f else 0.32f, defH = if (isLand) 0.07f else 0.05f,
          aw, ah, DkAmb, rotY = -6f * openP, content = volOnlyCard
        )
        DeckFreeWindow(
          "st", d.sp, isLand, winLocked, tileMode, focusedWin == "st", { focusedWin = "st" }, resetTick,
          defX = if (isLand) 0.57f else 0.35f, defY = if (isLand) 0.04f else 0.01f,
          defW = if (isLand) 0.42f else 0.64f, defH = if (isLand) 0.28f else 0.24f,
          aw, ah, DkCyn, rotY = -9f * openP
        ) {
          Text("SYS // $sel · ${d.st.take(10)}", color = DkCyn,
            fontFamily = Mono, fontSize = 6.sp, maxLines = 1)
          DeckStatusBanner(sel, if (demoPreview) "DEMO SYNC" else d.st,
            if (demoPreview) "МОДЕЛЬ .PIPE ГОТОВА // 42 МИН" else d.reply.ifBlank { "КАНАЛ ГОТОВ..." },
            if (demoPreview) 0.64f else if (d.vDown) 0.72f else 0.18f)
        }
        DeckFreeWindow(
          "pv", d.sp, isLand, winLocked, tileMode, focusedWin == "pv", { focusedWin = "pv" }, resetTick,
          defX = if (isLand) 0.39f else 0.01f, defY = if (isLand) 0.56f else 0.70f,
          defW = if (isLand) 0.60f else 0.98f, defH = if (isLand) 0.38f else 0.28f,
          aw, ah, DkAmb, rotY = -10f * openP, content = previewPane
        )
      }
    }
  }
      if (cursorOn) {
        Canvas(Modifier.fillMaxSize()) {
          val px = size.width * curX.coerceIn(0.02f, 0.98f)
          val py = size.height * curY.coerceIn(0.02f, 0.98f)
          val tip = androidx.compose.ui.graphics.Path().apply {
            moveTo(px, py)
            lineTo(px + 14.dp.toPx(), py + 9.dp.toPx())
            lineTo(px + 6.dp.toPx(), py + 11.dp.toPx())
            lineTo(px + 4.dp.toPx(), py + 18.dp.toPx())
            close()
          }
          drawPath(tip, DkAmb)
          drawPath(tip, DkCyn, style = androidx.compose.ui.graphics.drawscope.Stroke(1.3.dp.toPx()))
          drawCircle(DkCyn.copy(0.45f), 5.dp.toPx(), androidx.compose.ui.geometry.Offset(px, py),
            style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        }
      }
      if (cmdOpen) {
        val q = cmdQuery.trim().uppercase()
        val actions = buildList<Pair<String, () -> Unit>> {
          add("ALT // $prevSel · ${deckSlideTitles[prevSel] ?: "NODE $prevSel"}" to {
            val target = prevSel
            sel = target
            DeckHubNav.lastSel = target
            cmdOpen = false
          })
          deckSlideOrder.forEach { id ->
            val title = deckSlideTitles[id] ?: "NODE $id"
            add("OPEN $id // $title" to {
              sel = id
              DeckHubNav.lastSel = id
              DeckHubNav.slideId = id
              cmdOpen = false
            })
          }
          add("SYS // РЕЖИМ ${if (tileMode) "СВОБ" else "ТАЙЛ"}" to {
            tileMode = !tileMode
            d.sp.edit().putBoolean("fw_tile", tileMode).apply()
            cmdOpen = false
          })
          add("SYS // КУРСОР ${if (cursorOn) "OFF" else "ON"}" to {
            cursorOn = !cursorOn
            cmdOpen = false
          })
          add("SYS // MIC ${if (d.vDown) "OFF" else "ON"}" to {
            d.vDown = !d.vDown
            cmdOpen = false
          })
          add("SYS // DEMO ${if (demoPreview) "OFF" else "ON"}" to {
            demoPreview = !demoPreview
            cmdOpen = false
          })
          listOf("dir", "av", "eq", "vol", "st", "pv").forEach { wid ->
            add("FOCUS // ${wid.uppercase()}" to {
              focusedWin = wid
              cmdOpen = false
            })
          }
          add("SYS // ЗАДАЧИ И ОЧЕРЕДЬ" to {
            cmdOpen = false
            jobsOpen = true
          })
          add("SYS // КЛАССИКА" to {
            cmdOpen = false
            exiting = true
          })
        }.filter { q.isEmpty() || it.first.uppercase().contains(q) }
        Box(
          Modifier.fillMaxSize()
            .background(Color(0x9904070B))
            .clickable { cmdOpen = false },
          Alignment.TopCenter
        ) {
          Column(
            Modifier.padding(top = 34.dp, start = 16.dp, end = 16.dp)
              .widthIn(max = 460.dp)
              .fillMaxWidth()
              .background(Color(0xF0070C11))
              .border(1.dp, DkCyn)
              .clickable(enabled = false) {}
              .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
              Text("⌘K // COMMAND LAUNCHER", color = DkCyn, fontFamily = Mono,
                fontSize = 8.sp, fontWeight = FontWeight.Bold)
              Text("ESC ×", color = DkMut, fontFamily = Mono, fontSize = 7.sp,
                modifier = Modifier.clickable { cmdOpen = false })
            }
            androidx.compose.foundation.text.BasicTextField(
              value = cmdQuery,
              onValueChange = { cmdQuery = it },
              singleLine = true,
              textStyle = androidx.compose.ui.text.TextStyle(
                color = DkTxt, fontFamily = Mono, fontSize = 8.sp
              ),
              cursorBrush = androidx.compose.ui.graphics.SolidColor(DkAmb),
              modifier = Modifier.fillMaxWidth()
                .background(Color(0xFF0C131A))
                .border(1.dp, DkAmb.copy(0.8f))
                .padding(horizontal = 6.dp, vertical = 5.dp)
            )
            Column(
              Modifier.fillMaxWidth().heightIn(max = 176.dp)
                .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
              actions.forEach { (label, runAct) ->
                Text(
                  label,
                  color = DkTxt,
                  fontFamily = Mono,
                  fontSize = 7.sp,
                  maxLines = 1,
                  softWrap = false,
                  overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                  modifier = Modifier.fillMaxWidth()
                    .background(Color(0xFF0E151D))
                    .border(1.dp, DkBrd)
                    .clickable { runAct() }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                )
              }
            }
          }
        }
      }
      if (jobsOpen) {
        val items = listOf(
          "SYS // СТАТУС" to d.st.ifBlank { "IDLE" },
          "LLM // МОДЕЛЬ" to d.selLlm.ifBlank { "AUTO" },
          "MIC // КАНАЛ" to if (d.vDown) "СЛУШАЮ" else "ГОТОВ",
          "3D-BOB // STL" to if (d.st.contains("3D") || d.st.contains("STL")) d.st else "ОЖИДАНИЕ",
          "IMG-SD // РЕНДЕР" to if (d.st.contains("SD") || d.st.contains("IMG")) d.st else "ОЖИДАНИЕ",
          "ОКНА // OPEN" to DeckHubNav.openTabs.joinToString(" ").ifBlank { "—" },
          "ДОК // MIN" to DeckHubNav.minTabs.joinToString(" ").ifBlank { "—" }
        )
        Box(
          Modifier.fillMaxSize()
            .background(Color(0x6604070B))
            .clickable { jobsOpen = false },
          Alignment.TopEnd
        ) {
          Column(
            Modifier.padding(top = 34.dp, end = 8.dp)
              .width(232.dp)
              .background(Color(0xF0070C11))
              .border(1.dp, DkCyn)
              .clickable(enabled = false) {}
              .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
              Text("ЗАДАЧИ И ОЧЕРЕДЬ", color = DkCyn, fontFamily = Mono,
                fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
              Text("×", color = DkMut, fontFamily = Mono, fontSize = 8.sp,
                modifier = Modifier.clickable { jobsOpen = false })
            }
            items.forEach { (k, v) ->
              Row(
                Modifier.fillMaxWidth()
                  .background(Color(0xFF0C131A))
                  .border(1.dp, DkBrd)
                  .padding(horizontal = 5.dp, vertical = 3.dp),
                Arrangement.spacedBy(6.dp),
                Alignment.CenterVertically
              ) {
                Text(k, color = DkMut, fontFamily = Mono, fontSize = 5.8.sp, maxLines = 1)
                Text(
                  v,
                  color = DkTxt,
                  fontFamily = Mono,
                  fontSize = 6.2.sp,
                  maxLines = 1,
                  softWrap = false,
                  textAlign = androidx.compose.ui.text.style.TextAlign.End,
                  overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f)
                )
              }
            }
            Row(
              Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              Arrangement.spacedBy(4.dp),
              Alignment.CenterVertically
            ) {
              listOf("dir", "av", "eq", "vol", "st", "pv").forEach { wid ->
                val actW = focusedWin == wid
                Text(
                  wid.uppercase(),
                  color = if (actW) Color(0xFF0A0E12) else DkCyn,
                  fontFamily = Mono,
                  fontSize = 5.8.sp,
                  fontWeight = if (actW) FontWeight.Bold else FontWeight.Normal,
                  maxLines = 1,
                  modifier = Modifier
                    .background(if (actW) DkAmb else Color(0xFF0C131A))
                    .border(1.dp, if (actW) DkAmb else DkBrd)
                    .clickable { focusedWin = wid }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                )
              }
            }
            if (DeckHubNav.openTabs.isNotEmpty()) {
              Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                Arrangement.spacedBy(4.dp),
                Alignment.CenterVertically
              ) {
                DeckHubNav.openTabs.toList().forEach { oid ->
                  Row(
                    Modifier
                      .background(Color(0xFF14181E))
                      .border(1.dp, DkAmb.copy(0.85f))
                      .clickable {
                        jobsOpen = false
                        DeckHubNav.slideId = oid
                      }
                      .padding(horizontal = 4.dp, vertical = 2.dp),
                    Arrangement.spacedBy(4.dp),
                    Alignment.CenterVertically
                  ) {
                    Text("● $oid", color = DkAmb, fontFamily = Mono, fontSize = 5.8.sp, maxLines = 1)
                    Text("×", color = DkMut, fontFamily = Mono, fontSize = 6.2.sp,
                      modifier = Modifier.clickable {
                        DeckHubNav.openTabs.remove(oid)
                        if (DeckHubNav.slideId == oid) {
                          DeckHubNav.slideId = DeckHubNav.openTabs.lastOrNull().orEmpty()
                        }
                      })
                  }
                }
              }
            }
            if (DeckHubNav.minTabs.isNotEmpty()) {
              Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                Arrangement.spacedBy(4.dp),
                Alignment.CenterVertically
              ) {
                DeckHubNav.minTabs.toList().forEach { mid ->
                  Text(
                    "↗ $mid",
                    color = DkTxt,
                    fontFamily = Mono,
                    fontSize = 5.8.sp,
                    maxLines = 1,
                    modifier = Modifier
                      .background(Color(0xFF0E1720))
                      .border(1.dp, DkCyn)
                      .clickable {
                        DeckHubNav.minTabs.remove(mid)
                        if (mid !in DeckHubNav.openTabs) DeckHubNav.openTabs.add(mid)
                        jobsOpen = false
                        DeckHubNav.slideId = mid
                      }
                      .padding(horizontal = 4.dp, vertical = 2.dp)
                  )
                }
              }
            }
            Row(
              Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              Arrangement.spacedBy(4.dp),
              Alignment.CenterVertically
            ) {
              DeckKey("ТЕРМИНАЛ 09", border = DkAmb, textCol = DkAmb) {
                jobsOpen = false
                sel = "09"
                DeckHubNav.lastSel = "09"
                DeckHubNav.slideId = "09"
              }
              DeckKey("СОХР. СЕССИЮ", border = DkAmb, textCol = DkAmb) {
                d.sp.edit()
                  .putString("os_open_tabs", DeckHubNav.openTabs.joinToString(","))
                  .putString("os_min_tabs", DeckHubNav.minTabs.joinToString(","))
                  .apply()
              }
              DeckKey("ВОССТ. СЕССИЮ", border = DkCyn, textCol = DkCyn) {
                val savedOpen = d.sp.getString("os_open_tabs", "").orEmpty()
                  .split(",").filter { it in deckSlideOrder }.distinct()
                val savedMin = d.sp.getString("os_min_tabs", "").orEmpty()
                  .split(",").filter { it in deckSlideOrder && it !in savedOpen }.distinct()
                DeckHubNav.openTabs.clear()
                DeckHubNav.openTabs.addAll(savedOpen)
                DeckHubNav.minTabs.clear()
                DeckHubNav.minTabs.addAll(savedMin)
                DeckHubNav.slideId = savedOpen.firstOrNull().orEmpty()
                jobsOpen = false
              }
              if (DeckHubNav.openTabs.isNotEmpty() || DeckHubNav.minTabs.isNotEmpty()) {
                DeckKey("БЕЗ ДУБЛЕЙ", border = DkCyn, textCol = DkCyn) {
                  val uniqOpen = DeckHubNav.openTabs.distinct()
                  val uniqMin = DeckHubNav.minTabs.distinct().filter { it !in uniqOpen }
                  DeckHubNav.openTabs.clear()
                  DeckHubNav.openTabs.addAll(uniqOpen)
                  DeckHubNav.minTabs.clear()
                  DeckHubNav.minTabs.addAll(uniqMin)
                }
              }
              if (DeckHubNav.openTabs.size > 1 || DeckHubNav.minTabs.size > 1) {
                DeckKey("СОРТ 01–09", border = DkAmb, textCol = DkAmb) {
                  val sortedOpen = deckSlideOrder.filter { it in DeckHubNav.openTabs }
                  val sortedMin = deckSlideOrder.filter { it in DeckHubNav.minTabs }
                  DeckHubNav.openTabs.clear()
                  DeckHubNav.openTabs.addAll(sortedOpen)
                  DeckHubNav.minTabs.clear()
                  DeckHubNav.minTabs.addAll(sortedMin)
                }
              }
              if (DeckHubNav.openTabs.isNotEmpty() || DeckHubNav.minTabs.isNotEmpty()) {
                DeckKey("ИНВЕРТ 01–09", border = DkCyn, textCol = DkCyn) {
                  val wasOpen = DeckHubNav.openTabs.toList()
                  val wasMin = DeckHubNav.minTabs.toList()
                  DeckHubNav.openTabs.clear()
                  DeckHubNav.minTabs.clear()
                  wasMin.forEach { if (it !in DeckHubNav.openTabs) DeckHubNav.openTabs.add(it) }
                  wasOpen.forEach { if (it !in DeckHubNav.minTabs) DeckHubNav.minTabs.add(it) }
                  DeckHubNav.slideId = DeckHubNav.openTabs.firstOrNull().orEmpty()
                  jobsOpen = false
                }
              }
              if (DeckHubNav.minTabs.size < deckSlideOrder.size) {
                DeckKey("СВЕРНУТЬ 01–09", border = DkAmb, textCol = DkAmb) {
                  deckSlideOrder.forEach { mid ->
                    DeckHubNav.openTabs.remove(mid)
                    if (mid !in DeckHubNav.minTabs) DeckHubNav.minTabs.add(mid)
                  }
                  DeckHubNav.slideId = ""
                  jobsOpen = false
                }
              }
              if (DeckHubNav.openTabs.size < deckSlideOrder.size) {
                DeckKey("ОТКРЫТЬ 01–09", border = DkCyn, textCol = DkCyn) {
                  deckSlideOrder.forEach { oid ->
                    DeckHubNav.minTabs.remove(oid)
                    if (oid !in DeckHubNav.openTabs) DeckHubNav.openTabs.add(oid)
                  }
                  jobsOpen = false
                  DeckHubNav.slideId = sel
                }
              }
              if (DeckHubNav.openTabs.isNotEmpty()) {
                DeckKey("MIN ВСЕ", border = DkCyn, textCol = DkCyn) {
                  DeckHubNav.openTabs.toList().forEach { oid ->
                    if (oid !in DeckHubNav.minTabs) DeckHubNav.minTabs.add(oid)
                  }
                  DeckHubNav.openTabs.clear()
                  DeckHubNav.slideId = ""
                }
              }
              if (DeckHubNav.openTabs.size >= 2) {
                DeckKey("×OPEN", border = DkAmb, textCol = DkAmb) {
                  DeckHubNav.openTabs.clear()
                  DeckHubNav.slideId = ""
                }
              }
              if (DeckHubNav.openTabs.isNotEmpty() && DeckHubNav.minTabs.isNotEmpty()) {
                DeckKey("ЗАКРЫТЬ ВСЁ", border = DkAmb, textCol = DkAmb) {
                  DeckHubNav.openTabs.clear()
                  DeckHubNav.minTabs.clear()
                  DeckHubNav.slideId = ""
                  jobsOpen = false
                }
              }
              if (DeckHubNav.minTabs.isNotEmpty()) {
                DeckKey("↗ ВСЕ", border = DkCyn, textCol = DkCyn) {
                  val firstMin = DeckHubNav.minTabs.first()
                  DeckHubNav.minTabs.toList().forEach { mid ->
                    if (mid !in DeckHubNav.openTabs) DeckHubNav.openTabs.add(mid)
                  }
                  DeckHubNav.minTabs.clear()
                  jobsOpen = false
                  DeckHubNav.slideId = firstMin
                }
              }
              if (DeckHubNav.minTabs.isNotEmpty()) {
                DeckKey("СБРОС MIN", border = DkCyn, textCol = DkCyn) {
                  DeckHubNav.minTabs.clear()
                }
              }
            }
          }
        }
      }
      var clockTxt by remember { mutableStateOf("") }
      LaunchedEffect(Unit) {
        val fmt = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
        while (true) {
          clockTxt = fmt.format(java.util.Date())
          kotlinx.coroutines.delay(15_000L)
        }
      }
      Row(
        Modifier.fillMaxWidth()
          .background(Color(0xAA05090E))
          .border(1.dp, DkBrd)
          .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          "WIN:${focusedWin.uppercase()} · ${if (tileMode) "ТАЙЛ" else "СВОБ"}${if (cursorOn) " · CUR" else ""}",
          color = DkAmb,
          fontFamily = Mono,
          fontSize = 5.8.sp,
          maxLines = 1,
          modifier = Modifier.clickable {
            tileMode = !tileMode
            d.sp.edit().putBoolean("fw_tile", tileMode).apply()
          }
        )
        Text(
          "OPEN:${DeckHubNav.openTabs.size} MIN:${DeckHubNav.minTabs.size} · ${if (d.vDown) "MIC ON" else "MIC"}",
          color = DkCyn,
          fontFamily = Mono,
          fontSize = 5.8.sp,
          maxLines = 1,
          modifier = Modifier.clickable {
            jobsOpen = !jobsOpen
            cmdOpen = false
          }
        )
        Row(
          Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(5.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            "⌖ CUR",
            color = if (cursorOn) DkCyn else DkMut,
            fontFamily = Mono,
            fontSize = 5.6.sp,
            maxLines = 1,
            modifier = Modifier
              .border(1.dp, if (cursorOn) DkCyn else DkBrd)
              .clickable { cursorOn = !cursorOn }
              .padding(horizontal = 4.dp, vertical = 1.dp)
          )
          Text(
            if (d.vDown) "● MIC" else "○ MIC",
            color = if (d.vDown) DkCyn else DkMut,
            fontFamily = Mono,
            fontSize = 5.6.sp,
            maxLines = 1,
            modifier = Modifier
              .border(1.dp, if (d.vDown) DkCyn else DkBrd)
              .clickable { d.vDown = !d.vDown }
              .padding(horizontal = 4.dp, vertical = 1.dp)
          )
          Text(
            "↗ $sel",
            color = DkTxt,
            fontFamily = Mono,
            fontSize = 5.6.sp,
            maxLines = 1,
            modifier = Modifier
              .border(1.dp, DkBrd)
              .clickable {
                DeckHubNav.minTabs.remove(sel)
                if (sel !in DeckHubNav.openTabs) DeckHubNav.openTabs.add(sel)
                DeckHubNav.slideId = sel
              }
              .padding(horizontal = 4.dp, vertical = 1.dp)
          )
          Text(
            "⇄ $prevSel",
            color = DkCyn,
            fontFamily = Mono,
            fontSize = 5.6.sp,
            maxLines = 1,
            modifier = Modifier
              .border(1.dp, DkCyn.copy(0.65f))
              .clickable {
                val target = prevSel
                sel = target
                DeckHubNav.lastSel = target
              }
              .padding(horizontal = 4.dp, vertical = 1.dp)
          )
          Text(
            "+MIN $sel",
            color = DkAmb,
            fontFamily = Mono,
            fontSize = 5.6.sp,
            maxLines = 1,
            modifier = Modifier
              .border(1.dp, DkAmb.copy(0.65f))
              .clickable {
                if (sel !in DeckHubNav.minTabs) DeckHubNav.minTabs.add(sel)
                DeckHubNav.openTabs.remove(sel)
              }
              .padding(horizontal = 4.dp, vertical = 1.dp)
          )
          Text(clockTxt, color = DkTxt, fontFamily = Mono, fontSize = 5.8.sp, maxLines = 1,
            modifier = Modifier.clickable { cmdOpen = !cmdOpen; jobsOpen = false; cmdQuery = "" })
        }
      }
}

@Composable
fun CyberTabSlideHost(d: DeckState, id: String, onPick: (String) -> Unit, onClose: () -> Unit) {
  var drag by remember { mutableFloatStateOf(0f) }
  val curIdx = deckSlideOrder.indexOf(id).coerceAtLeast(0)
  val slideGlitch = remember {
    androidx.compose.animation.core.Animatable(0f)
  }
  LaunchedEffect(id) {
    DeckHubNav.lastSel = id
    slideGlitch.snapTo(1f)
    slideGlitch.animateTo(
      0f,
      androidx.compose.animation.core.tween(180)
    )
    if (id in d.folded) d.tog(id)
  }
  Box(Modifier.fillMaxSize()) {
    Box(Modifier.fillMaxSize().background(Color(0x2804080E)).dotGrid().cyberBackdropBlur(true))
    CyberOverlayWindow(
      title = deckSlideTitles[id] ?: "TAB $id",
      accent = if (id in listOf("03", "04", "05")) DkAmb else DkCyn,
      onClose = onClose
    ) {
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          DeckKey("←", border = DkBrd, textCol = DkCyn) {
            onPick(deckSlideOrder[(curIdx - 1 + deckSlideOrder.size) % deckSlideOrder.size])
          }
          DeckKey("ОБЗОР", border = DkCyn, textCol = DkCyn) {
            DeckHubNav.slideId = ""
            DeckHubNav.overview = true
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          Text("СЛАЙД $id / 09", color = DkAmb, fontFamily = Mono, fontSize = 8.sp)
          if (id == "03") {
            DeckKey("СЛАЙСЕР ↗", border = DkAmb, textCol = DkAmb) {
              DeckHubNav.slideId = ""
              SlicerNav.open = true
            }
          } else if (id == "08") {
            DeckKey("РИДЕР ↗", border = DkCyn, textCol = DkCyn) {
              DeckHubNav.slideId = ""
              WebNav.open = true
            }
          }
        }
        DeckKey("→", border = DkBrd, textCol = DkCyn) {
          onPick(deckSlideOrder[(curIdx + 1) % deckSlideOrder.size])
        }
      }
      Box(
        Modifier.fillMaxWidth().weight(1f)
          .pointerInput(id) {
            detectHorizontalDragGestures(
              onDragStart = { drag = 0f },
              onHorizontalDrag = { _, dx -> drag += dx },
              onDragEnd = {
                if (drag < -95f) onPick(deckSlideOrder[(curIdx + 1) % deckSlideOrder.size])
                else if (drag > 95f) onPick(deckSlideOrder[(curIdx - 1 + deckSlideOrder.size) % deckSlideOrder.size])
              }
            )
          }
      ) {
        val sg = slideGlitch.value
        if (sg > 0.04f) {
          Canvas(Modifier.matchParentSize()) {
            val st = Stroke(1.6.dp.toPx())
            val dx = sg * 10.dp.toPx()
            drawRect(Color(0x55FF2A54),
              androidx.compose.ui.geometry.Offset(-dx, 0f),
              size, style = st)
            drawRect(Color(0x5546F2FF),
              androidx.compose.ui.geometry.Offset(dx, 0f),
              size, style = st)
          }
        }
        AnimatedContent(
          modifier = Modifier.graphicsLayer {
            val g = slideGlitch.value
            rotationY = g * 6f
            val sc = 1f - g * 0.03f
            scaleX = sc; scaleY = sc
            cameraDistance = 16f * density
          },
          targetState = id,
          transitionSpec = {
            val dir = if (deckSlideOrder.indexOf(targetState) >= deckSlideOrder.indexOf(initialState)) 1 else -1
            (slideInHorizontally { it * dir } + fadeIn()) togetherWith (slideOutHorizontally { -it * dir } + fadeOut())
          },
          label = "tabSlide"
        ) { target ->
          Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            when (target) {
              "01" -> Section01(d)
              "02" -> Section02(d)
              "03" -> Section03(d)
              "04" -> Section04(d)
              "05" -> Section05(d)
              "06" -> Section06(d)
              "07" -> Section07(d)
              "08" -> Section08(d)
              else -> Section09(d)
            }
          }
        }
      }
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        deckSlideOrder.forEach { num ->
          val act = num == id
          Box(
            Modifier.weight(1f).height(20.dp)
              .background(if (act) DkAmb.copy(alpha = 0.24f) else Color(0xFF10151B))
              .border(1.dp, if (act) DkAmb else DkBrd)
              .clickable { if (num != id) onPick(num) },
            contentAlignment = Alignment.Center
          ) {
            Text(num, color = if (act) DkAmb else DkMut, fontFamily = Mono, fontSize = 7.sp, maxLines = 1)
          }
        }
      }
    }
  }
}
