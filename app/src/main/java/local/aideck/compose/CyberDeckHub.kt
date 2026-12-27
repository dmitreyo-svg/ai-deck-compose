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
  Column(
    Modifier.fillMaxSize().background(Color(0xFF070A0E)).dotGrid()
      .statusBarsPadding().navigationBarsPadding().padding(6.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Text("▮▮ AI-DECK // DIRECTORY", color = DkAmb, fontFamily = Mono, fontSize = 9.sp)
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        DeckKey("ОТКР. $sel", border = DkCyn, textCol = DkCyn) { DeckHubNav.slideId = sel }
        DeckKey("КЛАССИКА", border = DkAmb, textCol = DkAmb) { onClassic() }
      }
    }
    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      CutFrame(DkAmb, Modifier.weight(1.05f).fillMaxHeight()) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          deckSlideOrder.forEach { id ->
            val act = sel == id
            Row(
              Modifier.fillMaxWidth()
                .background(if (act) DkAmb.copy(alpha = 0.22f) else Color(0xFF10151B))
                .border(1.dp, if (act) DkAmb else DkBrd)
                .clickable { sel = id; DeckHubNav.lastSel = id; DeckHubNav.slideId = id }
                .padding(horizontal = 5.dp, vertical = 4.dp),
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              DeckTabIcon(id, if (act) DkAmb else DkCyn)
              Text(deckSlideTitles[id] ?: id, color = if (act) DkAmb else DkTxt, fontFamily = Mono, fontSize = 7.sp, maxLines = 1)
            }
          }
        }
      }
      CutFrame(DkCyn, Modifier.weight(0.95f).fillMaxHeight()) {
        val av = d.avBmp
        if (av != null) {
          Image(av.asImageBitmap(), null, Modifier.fillMaxWidth().weight(1f).border(1.dp, DkCyn), contentScale = ContentScale.Crop)
        } else {
          Box(Modifier.fillMaxWidth().weight(1f).background(DkWell).border(1.dp, DkCyn), contentAlignment = Alignment.Center) {
            Text("AVATAR", color = DkCyn, fontFamily = Mono, fontSize = 8.sp)
          }
        }
        RetroRadioEq(
          active = d.vDown || d.st.contains("ГОВОРИТ"),
          level = d.rms,
          tickerText = if (d.vDown) d.prompt else d.reply.ifBlank { d.selLlm },
          roleTag = if (d.vDown) "LIVE // USER" else "LINK // AGENT",
          modifier = Modifier.fillMaxWidth().height(54.dp)
        )
        DeckKey(if (d.vDown) "СЛУШАЮ..." else "ГОЛОС", Modifier.fillMaxWidth(), DkAmb, DkAmb) {
          d.vDown = !d.vDown
        }
      }
      CutFrame(DkAmb, Modifier.weight(1.1f).fillMaxHeight()) {
        Text("TRANSCRIPT // ${d.st}", color = DkAmb, fontFamily = Mono, fontSize = 7.sp, maxLines = 1)
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          if (d.prompt.isNotBlank()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
              Text(
                d.prompt, color = DkAmb, fontFamily = Mono, fontSize = 8.sp,
                modifier = Modifier.fillMaxWidth(0.86f)
                  .background(DkAmb.copy(alpha = 0.10f))
                  .border(1.dp, DkAmb).padding(5.dp)
              )
            }
          }
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
            Text(
              d.reply.ifBlank { "КАНАЛ ГОТОВ..." }, color = DkCyn, fontFamily = Mono, fontSize = 8.sp,
              modifier = Modifier.fillMaxWidth(0.88f)
                .background(DkCyn.copy(alpha = 0.08f))
                .border(1.dp, DkCyn.copy(alpha = 0.65f)).padding(5.dp)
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
  LaunchedEffect(id) {
    DeckHubNav.lastSel = id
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
