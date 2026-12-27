package local.aideck.compose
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
fun CyberOverviewPane(d: DeckState, onClassic: () -> Unit) {
  var sel by remember { mutableStateOf(DeckHubNav.lastSel) }
  var entered by remember { mutableStateOf(false) }
  var exiting by remember { mutableStateOf(false) }
  var demoPreview by remember { mutableStateOf(false) }
  var lastSelAt by remember { mutableLongStateOf(0L) }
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
        .background(Color(0xFF070A0E))
        .dotGrid()
        .cyberBackdropBlur(true)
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
        val stepPx = with(androidx.compose.ui.platform.LocalDensity.current) { 26.dp.toPx() }
        LaunchedEffect(selIdx) {
          if (!dirScroll.isScrollInProgress) {
            dirScroll.animateScrollTo(((selIdx - 2).coerceAtLeast(0) * stepPx).toInt())
          }
        }
        LaunchedEffect(dirScroll.isScrollInProgress) {
          if (!dirScroll.isScrollInProgress && stepPx > 1f) {
            val frac = if (dirScroll.maxValue > 0) dirScroll.value.toFloat() / dirScroll.maxValue else 0f
            val snap = kotlin.math.round(frac * deckSlideOrder.lastIndex).toInt()
              .coerceIn(0, deckSlideOrder.lastIndex)
            val nextId = deckSlideOrder[snap]
            if (nextId != sel) {
              sel = nextId
              DeckHubNav.lastSel = nextId
              lastSelAt = android.os.SystemClock.uptimeMillis()
            }
          }
        }
        Column(
          Modifier.fillMaxWidth().weight(1f)
            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            .drawWithContent {
              drawContent()
              drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(
                0f to Color.Transparent, 0.09f to Color.Black, 0.88f to Color.Black, 1f to Color.Transparent
              ), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
            }
            .verticalScroll(dirScroll).padding(top = 4.dp, bottom = 12.dp),
          verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
          deckSlideOrder.forEachIndexed { idx, id ->
            val act = sel == id
            val rowPos = (idx * stepPx - dirScroll.value) / stepPx.coerceAtLeast(1f)
            val dist = kotlin.math.abs(rowPos - 1.5f).coerceAtMost(4f)
            val fg = if (act) Color(0xFF0A0E12) else DkTxt
            val lbl = if (isLand) (deckSlideTitles[id] ?: id) else "$id ${shortNames[id] ?: ""}"
            Row(
              Modifier.fillMaxWidth().graphicsLayer {
                val sc = 1f - dist * 0.028f
                scaleX = sc; scaleY = sc
                alpha = (1f - dist * 0.12f).coerceIn(0.40f, 1f)
                rotationX = ((rowPos - 1.5f) * -8.5f).coerceIn(-24f, 24f)
                cameraDistance = 13f * density
              }.background(if (act) DkAmb else Color(0xFF10151B))
                .border(1.dp, if (act) DkAmb.copy(dirPulse) else DkBrd)
                .clickable { val now = android.os.SystemClock.uptimeMillis()
                if (sel == id && now - lastSelAt > 180L) DeckHubNav.slideId = id
                else if (sel != id) { sel = id; DeckHubNav.lastSel = id; lastSelAt = now } }
                .padding(4.dp, 2.5.dp),
              Arrangement.spacedBy(4.dp), Alignment.CenterVertically
            ) {
              DeckTabIcon(id, if (act) Color(0xFF0A0E12) else DkCyn)
              Text(lbl, color = fg, fontWeight = if (act) FontWeight.Bold else FontWeight.Normal,
                fontFamily = Mono, fontSize = 6.5.sp, maxLines = 1, modifier = Modifier.weight(1f))
              if (act) Text("»", color = Color(0xFF0A0E12), fontFamily = Mono, fontSize = 7.sp)
            }
          }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.End) {
          Text("ЗАКРЫТЬ", color = DkAmb, fontFamily = Mono, fontSize = 6.sp,
            modifier = Modifier.border(1.dp, DkAmb.copy(0.75f)).clickable { exiting = true }.padding(5.dp, 1.5.dp))
        }
      }
      val midCard: @Composable ColumnScope.() -> Unit = {
        val av = d.avBmp
        val avMod = Modifier.fillMaxWidth().aspectRatio(1f).border(1.dp, DkCyn)
        if (av != null) {
          Image(av.asImageBitmap(), null, avMod, contentScale = ContentScale.Crop)
        } else {
          Box(avMod.background(DkWell), Alignment.Center) {
            Text("HOLO", color = DkCyn, fontFamily = Mono, fontSize = 7.sp)
          }
        }
        RetroRadioEq(
          active = demoPreview || d.vDown || d.st.contains("ГОВОРИТ"),
          level = d.rms,
          tickerText = if (demoPreview) "PACIFIC DREAM 108.9" else if (d.vDown) d.prompt else d.reply.ifBlank { d.selLlm },
          roleTag = if (d.vDown) "LIVE // USER" else "LINK // AGENT",
          modifier = Modifier.fillMaxWidth().height(62.dp)
        )
        DeckKey(if (d.vDown) "СЛУШАЮ..." else "ГОЛОС",
          Modifier.fillMaxWidth(), DkAmb, DkAmb) { d.vDown = !d.vDown }
      }
      val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
      LaunchedEffect(sel) {
        haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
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
              translationX = pg * 7f
              alpha = 1f - pg * 0.35f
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
              drawRect(DkCyn.copy(0.24f * pg),
                androidx.compose.ui.geometry.Offset(-dx, size.height * 0.18f),
                androidx.compose.ui.geometry.Size(size.width, size.height * 0.15f))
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
        val leftW = (maxWidth * if (isLand) 0.36f else 0.40f).coerceIn(118.dp, 260.dp)
        val avBoxW = (maxWidth * if (isLand) 0.14f else 0.24f).coerceIn(88.dp, 106.dp)
        val panelH = if (isLand) maxHeight * 0.84f else (maxHeight * 0.62f).coerceIn(270.dp, 420.dp)
        Row(
          Modifier.fillMaxWidth().height(panelH).align(Alignment.Center),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.Top
        ) {
          CutFrame(
            DkAmb,
            Modifier.width(leftW).fillMaxHeight().graphicsLayer {
              rotationY = (if (isLand) 18f else 12f) * openP
              cameraDistance = 13f * density
            },
            dirList
          )
          Column(
            Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Row(
              Modifier.fillMaxWidth().height(184.dp),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.Top
            ) {
              CutFrame(
                DkCyn,
                Modifier.width(avBoxW).fillMaxHeight().graphicsLayer {
                  rotationY = -8f * openP
                  rotationX = 4f * openP
                  cameraDistance = 13f * density
                },
                midCard
              )
              if (isLand) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text("SYS // $sel · ${d.st.take(10)}", color = DkCyn,
                    fontFamily = Mono, fontSize = 6.sp, maxLines = 1)
                  DeckStatusBanner(sel, if (demoPreview) "DEMO SYNC" else d.st,
                    if (demoPreview) "МОДЕЛЬ .PIPE ГОТОВА // 42 МИН" else d.reply.ifBlank { "КАНАЛ ГОТОВ..." },
                    if (demoPreview) 0.64f else if (d.vDown) 0.72f else 0.18f)
                }
              }
            }
            if (!isLand) {
              DeckStatusBanner(sel, if (demoPreview) "DEMO SYNC" else d.st,
                if (demoPreview) "МОДЕЛЬ .PIPE ГОТОВА // 42 МИН" else d.reply.ifBlank { "КАНАЛ ГОТОВ..." },
                if (demoPreview) 0.64f else if (d.vDown) 0.72f else 0.18f)
            }
            CutFrame(
              DkAmb,
              Modifier.fillMaxWidth().heightIn(min = 92.dp, max = 148.dp).graphicsLayer {
                rotationY = (if (isLand) -14f else -9f) * openP
                cameraDistance = 13f * density
              },
              previewPane
            )
          }
        }
      }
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
    Box(Modifier.fillMaxSize().background(Color(0xFF070A0E)).dotGrid().cyberBackdropBlur(true))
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
