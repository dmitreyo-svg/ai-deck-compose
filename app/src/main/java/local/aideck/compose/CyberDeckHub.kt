package local.aideck.compose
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
  LaunchedEffect(Unit) { entered = true }
  val openP by androidx.compose.animation.core
    .animateFloatAsState(
      targetValue = if (entered && !exiting) 1f else 0f,
      animationSpec = androidx.compose.animation.core
        .spring(dampingRatio = 0.80f, stiffness = 300f),
      label = "hub3dOpen"
    )
  val isLand = androidx.compose.ui.platform
    .LocalConfiguration.current.orientation ==
    android.content.res.Configuration.ORIENTATION_LANDSCAPE
  Box(Modifier.fillMaxSize()) {
    Box(
      Modifier.fillMaxSize()
        .background(Color(0xFF070A0E))
        .dotGrid()
        .cyberBackdropBlur(true)
        .graphicsLayer {
          val bg = 1.0f - 0.08f * openP
          scaleX = bg; scaleY = bg; alpha = 0.48f
        }
    )
    Box(Modifier.fillMaxSize().background(Color(0x8804070B)))
    Column(
      Modifier.fillMaxSize()
        .statusBarsPadding().navigationBarsPadding()
        .padding(8.dp)
        .graphicsLayer {
          val sc = 1.14f - 0.14f * openP
          scaleX = sc; scaleY = sc
          alpha = openP.coerceIn(0f, 1f)
          cameraDistance = 18f * density
        },
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("▮▮ 3D DIR", color = DkAmb, fontFamily = Mono,
          fontSize = 9.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
          DeckKey("СЛАЙД $sel", border = DkCyn, textCol = DkCyn) {
            DeckHubNav.lastSel = sel
            DeckHubNav.slideId = sel
          }
          DeckKey("КЛАССИКА", border = DkAmb, textCol = DkAmb) {
            exiting = true
          }
        }
      }
      val dirW = if (isLand) 1.05f else 1f
      val midW = if (isLand) 196.dp else 172.dp
      Row(
        Modifier.fillMaxWidth()
          .let { if (isLand) it.weight(1f) else it.height(238.dp) },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        CutFrame(
          DkAmb,
          Modifier.weight(dirW).fillMaxHeight().graphicsLayer {
            rotationY = (if (isLand) 18f else 14f) * openP
            translationX = -24f * (1f - openP)
            cameraDistance = 16f * density
          }
        ) {
          Text("DIR // 01–09", color = DkAmb, fontFamily = Mono,
            fontSize = 7.sp)
          Column(
            Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(3.dp)
          ) {
            val selIdx = deckSlideOrder.indexOf(sel).coerceAtLeast(0)
          deckSlideOrder.forEachIndexed { rIdx, id ->
            val dRow = (rIdx - selIdx).toFloat()
            val aRow = kotlin.math.abs(dRow).coerceAtMost(4f)
              val act = sel == id
              val bg = if (act) DkAmb.copy(0.24f) else Color(0xFF10151B)
              val lbl = if (isLand) (deckSlideTitles[id] ?: id) else id
              Row(
                Modifier.fillMaxWidth()
                .graphicsLayer {
                  val sc = if (rIdx == selIdx) 1.03f else (1f - aRow * 0.035f)
                  scaleX = sc; scaleY = sc
                  rotationX = (-dRow * 7f).coerceIn(-24f, 24f)
                  alpha = (1f - aRow * 0.11f).coerceIn(0.45f, 1f)
                  cameraDistance = 14f * density
                }
                .background(bg)
                  .border(1.dp, if (act) DkAmb else DkBrd)
                  .clickable {
                    sel = id
                    DeckHubNav.lastSel = id
                    DeckHubNav.slideId = id
                  }
                  .padding(horizontal = 4.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                DeckTabIcon(id, if (act) DkAmb else DkCyn)
                Text(lbl, color = if (act) DkAmb else DkTxt,
                  fontFamily = Mono, fontSize = 7.sp, maxLines = 1)
              }
            }
          }
        }
        CutFrame(DkCyn, Modifier.width(midW).fillMaxHeight()) {
          val av = d.avBmp
          val avMod = Modifier.fillMaxWidth().height(126.dp)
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
            modifier = Modifier.fillMaxWidth().height(64.dp)
          )
          DeckKey(if (d.vDown) "СЛУШАЮ..." else "ГОЛОС",
            Modifier.fillMaxWidth(), DkAmb, DkAmb) {
            d.vDown = !d.vDown
          }
        }
      }
      CutFrame(
        DkAmb,
        Modifier.fillMaxWidth().weight(1f).graphicsLayer {
          rotationX = (if (isLand) 0f else 8f) * openP
          rotationY = (if (isLand) -14f else 0f) * openP
          translationY = 18f * (1f - openP)
          cameraDistance = 16f * density
        }
      ) {
        Text("DOSSIER // $sel · ${d.st}", color = DkAmb,
          fontFamily = Mono, fontSize = 7.sp, maxLines = 1)
        Column(
          Modifier.fillMaxWidth().weight(1f)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
          if (d.prompt.isNotBlank()) {
            Row(Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.End) {
              Text(d.prompt, color = DkAmb, fontFamily = Mono,
                fontSize = 8.sp,
                modifier = Modifier.fillMaxWidth(0.86f)
                  .background(DkAmb.copy(0.12f))
                  .border(1.dp, DkAmb).padding(5.dp))
            }
          }
          Row(Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start) {
            Text(d.reply.ifBlank { "КАНАЛ ГОТОВ // 01–09" },
              color = DkCyn, fontFamily = Mono, fontSize = 8.sp,
              modifier = Modifier.fillMaxWidth(0.88f)
                .background(DkCyn.copy(0.09f))
                .border(1.dp, DkCyn.copy(0.7f)).padding(5.dp))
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
              .clickable { onPick(num) },
            contentAlignment = Alignment.Center
          ) {
            Text(num, color = if (act) DkAmb else DkMut, fontFamily = Mono, fontSize = 7.sp, maxLines = 1)
          }
        }
      }
    }
  }
}
