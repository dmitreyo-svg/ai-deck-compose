package local.aideck.compose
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
fun CyberOverviewPane(d: DeckState, onClassic: () -> Unit) {
  var sel by remember { mutableStateOf(DeckHubNav.lastSel) }
  var entered by remember { mutableStateOf(false) }
  var exiting by remember { mutableStateOf(false) }
  LaunchedEffect(exiting) {
    if (exiting) {
      kotlinx.coroutines.delay(190L)
      onClassic()
    }
  }
  LaunchedEffect(Unit) { exiting = false; entered = true }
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
        .graphicsLayer { alpha = 0.45f }
    )
    Box(Modifier.fillMaxSize().background(Color(0x8804070B)))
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
        Text("▮▮ COMLINK // $sel", color = DkAmb,
          fontFamily = Mono, fontSize = 9.sp)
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
        Text("DIRECTORY", color = DkAmb, fontFamily = Mono,
          fontSize = 7.sp)
        val selIdx = deckSlideOrder.indexOf(sel).coerceAtLeast(0)
        Column(
          Modifier.verticalScroll(rememberScrollState())
            .padding(top = 2.dp, bottom = 14.dp),
          verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
          deckSlideOrder.forEachIndexed { idx, id ->
            val act = sel == id
            val dist = kotlin.math.abs(idx - selIdx).coerceAtMost(5)
            val drumSc = 1f - dist * 0.025f
            val drumAlpha = (1f - dist * 0.11f).coerceIn(0.45f, 1f)
            val drumRot = ((idx - selIdx) * -3.5f).coerceIn(-14f, 14f)
            val bg = if (act) DkAmb.copy(0.28f) else Color(0xFF10151B)
            val lbl = if (isLand) (deckSlideTitles[id] ?: id)
              else "$id ${shortNames[id] ?: ""}"
            Row(
              Modifier.fillMaxWidth()
                .graphicsLayer {
                  scaleX = drumSc
                  scaleY = drumSc
                  alpha = drumAlpha
                  rotationX = drumRot
                  cameraDistance = 14f * density
                }
                .background(bg)
                .border(1.dp, if (act) DkAmb.copy(dirPulse) else DkBrd)
                .clickable {
                  if (sel == id) {
                    DeckHubNav.slideId = id
                  } else {
                    sel = id
                    DeckHubNav.lastSel = id
                  }
                }
                .padding(horizontal = 4.dp, vertical = 2.5.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              DeckTabIcon(id, if (act) DkAmb else DkCyn)
              Text(lbl, color = if (act) DkAmb else DkTxt,
                fontFamily = Mono, fontSize = 6.5.sp, maxLines = 1)
            }
          }
        }
      }
      val midCard: @Composable ColumnScope.() -> Unit = {
        val av = d.avBmp
        val avH = if (isLand) 92.dp else 124.dp
        val avMod = Modifier.fillMaxWidth().height(avH)
          .border(1.dp, DkCyn)
        if (av != null) {
          Image(av.asImageBitmap(), null, avMod,
            contentScale = ContentScale.Crop)
        } else {
          Box(avMod.background(DkWell), Alignment.Center) {
            Text("HOLO", color = DkCyn, fontFamily = Mono,
              fontSize = 8.sp)
          }
        }
        RetroRadioEq(
          active = d.vDown || d.st.contains("ГОВОРИТ"),
          level = d.rms,
          tickerText = if (d.vDown) d.prompt
            else d.reply.ifBlank { d.selLlm },
          roleTag = if (d.vDown) "LIVE // USER" else "LINK // AGENT",
          modifier = Modifier.fillMaxWidth()
            .height(if (isLand) 56.dp else 64.dp)
        )
        DeckKey(if (d.vDown) "СЛУШАЮ..." else "ГОЛОС",
          Modifier.fillMaxWidth(), DkAmb, DkAmb) {
          d.vDown = !d.vDown
        }
        Row(
          Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text("NODE-$sel", color = DkAmb, fontFamily = Mono, fontSize = 6.5.sp)
          Text(shortNames[sel] ?: "SYS", color = DkCyn, fontFamily = Mono, fontSize = 6.5.sp)
        }
        DeckBarStrip(DkAmb)
      }
      val dosGlitch = remember { androidx.compose.animation.core.Animatable(0f) }
      LaunchedEffect(sel) {
        dosGlitch.snapTo(1f)
        dosGlitch.animateTo(0f, androidx.compose.animation.core.tween(190))
      }
      val dossierCard: @Composable ColumnScope.() -> Unit = {
        val dg = dosGlitch.value
        val nodeTitle = deckSlideTitles[sel] ?: "NODE $sel"
        Row(
          Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("DOSSIER // $sel · ${shortNames[sel] ?: "SYS"}",
            color = DkAmb, fontFamily = Mono, fontSize = 7.sp, maxLines = 1)
          Text(if (d.vDown) "LIVE" else "READY",
            color = DkCyn, fontFamily = Mono, fontSize = 6.5.sp,
            modifier = Modifier.border(1.dp, DkCyn.copy(0.7f))
              .padding(horizontal = 4.dp, vertical = 1.dp))
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
          Column(
            Modifier.fillMaxSize()
              .graphicsLayer {
                translationX = dg * 6f
                alpha = 1f - dg * 0.35f
              }
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Text(nodeTitle, color = DkTxt, fontFamily = Mono, fontSize = 8.sp, maxLines = 1)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              Column(
                Modifier.weight(1f).background(Color(0xFF0E141A))
                  .border(1.dp, DkBrd).padding(4.dp)
              ) {
                Text("SLOT", color = DkMut, fontFamily = Mono, fontSize = 5.5.sp)
                Text("$sel / 09", color = DkAmb, fontFamily = Mono, fontSize = 7.sp)
              }
              Column(
                Modifier.weight(1f).background(Color(0xFF0E141A))
                  .border(1.dp, DkBrd).padding(4.dp)
              ) {
                Text("LINK", color = DkMut, fontFamily = Mono, fontSize = 5.5.sp)
                Text(d.st.take(10), color = DkCyn, fontFamily = Mono, fontSize = 7.sp, maxLines = 1)
              }
            }
            if (d.prompt.isNotBlank()) {
              Row(Modifier.fillMaxWidth(), Arrangement.End) {
                Text(d.prompt, color = DkAmb, fontFamily = Mono,
                  fontSize = 7.5.sp,
                  modifier = Modifier.fillMaxWidth(0.90f)
                    .background(DkAmb.copy(0.12f))
                    .border(1.dp, DkAmb).padding(4.dp))
              }
            }
            Text(d.reply.ifBlank { "КАНАЛ ГОТОВ // ПОВТОРНЫЙ ТАП ОТКРЫВАЕТ СЛАЙД $sel" },
              color = DkCyn, fontFamily = Mono, fontSize = 7.5.sp,
              modifier = Modifier.fillMaxWidth()
                .background(DkCyn.copy(0.09f))
                .border(1.dp, DkCyn.copy(0.7f)).padding(4.dp))
          }
          if (dg > 0.03f) {
            Canvas(Modifier.matchParentSize()) {
              val dx = dg * 10.dp.toPx()
              drawRect(DkCyn.copy(0.22f * dg), androidx.compose.ui.geometry.Offset(-dx, size.height * 0.2f),
                androidx.compose.ui.geometry.Size(size.width, size.height * 0.14f))
              drawRect(DkAmb.copy(0.24f * dg), androidx.compose.ui.geometry.Offset(dx, size.height * 0.58f),
                androidx.compose.ui.geometry.Size(size.width, size.height * 0.10f))
              drawRect(DkCyn.copy(0.65f * dg), androidx.compose.ui.geometry.Offset(0f, size.height * (1f - dg)),
                androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx()))
            }
          }
        }
        DeckBarStrip(DkCyn)
      }
      if (isLand) {
        Row(
          Modifier.fillMaxWidth().weight(1f),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          CutFrame(
            DkAmb,
            Modifier.weight(1.05f).fillMaxHeight(0.92f).graphicsLayer {
              rotationY = 18f * openP
              cameraDistance = 16f * density
            },
            dirList
          )
          CutFrame(DkCyn, Modifier.width(166.dp).fillMaxHeight(0.94f),
            midCard)
          CutFrame(
            DkAmb,
            Modifier.weight(1.1f).fillMaxHeight(0.86f).graphicsLayer {
              rotationY = -18f * openP
              cameraDistance = 16f * density
            },
            dossierCard
          )
        }
      } else {
        Row(
          Modifier.fillMaxWidth().height(236.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          CutFrame(
            DkAmb,
            Modifier.weight(1f).fillMaxHeight().graphicsLayer {
              rotationY = 12f * openP
              cameraDistance = 16f * density
            },
            dirList
          )
          CutFrame(DkCyn, Modifier.width(172.dp).fillMaxHeight(),
            midCard)
        }
        CutFrame(
          DkAmb,
          Modifier.fillMaxWidth().weight(1f).graphicsLayer {
            rotationX = 7f * openP
            cameraDistance = 16f * density
          },
          dossierCard
        )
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
