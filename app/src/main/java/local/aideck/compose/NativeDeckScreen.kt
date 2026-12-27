package local.aideck.compose
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.*
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*


fun androidx.compose.ui.Modifier.dotGrid(): androidx.compose.ui.Modifier =
  this.then(drawBehind {
    val step = 14.dp.toPx()
    val rad = 1.dp.toPx()
    val col = androidx.compose.ui.graphics.Color(0x44D99A26)
    var y = step * 0.5f
    while (y < size.height) {
      var x = step * 0.5f
      while (x < size.width) {
        drawCircle(col, rad, androidx.compose.ui.geometry.Offset(x, y))
        x += step
      }
      y += step
    }
  })

@Composable
fun NativeDeckScreen() {
  val ctx = LocalContext.current
  val sc = rememberCoroutineScope()
  val d = remember { DeckState(ctx, sc) }
  d.voice = remember {
    NativeVoice(
      ctx = ctx,
      onRms = { d.rms = it },
      onPart = {
        if (it.startsWith("STT ") || it.startsWith("НЕТ ")) {
          d.st = it
        } else if (it.isNotEmpty()) {
          d.prompt = it
        }
      },
      onDone = {
        d.vDown = false
        d.rms = 0f
        if (it.isNotEmpty()) {
          d.prompt = it
          d.sendChat(it)
        } else if (!d.st.startsWith("STT ") && !d.st.startsWith("НЕТ ")) {
          d.st = "ГОТОВ"
        }
      }
    )
  }
  DisposableEffect(Unit) {
    VoiceHook.onText = { txt ->
      d.vDown = false
      d.rms = 0f
      d.prompt = txt
      d.sendChat(txt)
    }
    onDispose {
      VoiceHook.onText = null
      d.voice.cancel()
      NativeApi.cancelChat()
      runCatching { d.mp?.release() }
    }
  }
  LaunchedEffect(Unit) {
    d.loadAvatar()
    while (true) {
      val j = withContext(Dispatchers.IO) {
        NativeApi.get("/api/status", 1800)
      }
      if (j == null) {
        d.st = "HUB OFFLINE"
      } else {
        val m = j.optJSONObject("mem")
        val av = m?.optDouble("avail") ?: 0.0
        val tp = j.optString("temp", "--")
        val dk = j.optString("disk", "--")
        d.badge = "${av}G · ${tp}°C · ${dk}%"
        j.optJSONArray("llms")?.let { la ->
          d.llms = (0 until la.length()).map {
            la.getString(it)
          }
        }
        if (d.selLlm.isEmpty()) {
          d.selLlm = j.optString("sel")
        }
        j.optJSONArray("sds")?.let { sa ->
          d.sds = (0 until sa.length()).map {
            sa.getString(it)
          }
        }
      }

        val sg = NativeApi.get("/api/sys/storage", 1800)
        if (sg != null && sg.has("rf")) {
          val rf = sg.optDouble("rf", 0.0)
          val ps = mutableListOf(
            "%.1fG".format(java.util.Locale.US, rf)
          )
          if (sg.has("bt") && !sg.isNull("bt")) {
            ps.add("${kotlin.math.round(sg.optDouble("bt")).toInt()}°C")
          }
          if (sg.has("bp") && !sg.isNull("bp")) {
            ps.add("BAT ${sg.optInt("bp")}%")
          }
          withContext(Dispatchers.Main) {
            d.badge = ps.joinToString(" · ")
          }
        }
      delay(3000)
    }
  }
  val crtAnim = remember { Animatable(0f) }
  val crt = crtAnim.value
  LaunchedEffect(d.crtOff) {
    if (d.crtOff) {
      crtAnim.snapTo(0f)
      crtAnim.animateTo(
        1f,
        tween(
          620,
          easing = androidx.compose.animation.core.LinearEasing
        )
      )
      delay(40)
      d.closeApp()
    }
  }
  val sx = when {
    crt < 0.48f -> 1f
    crt < 0.82f -> (1f - (crt - 0.48f) / 0.34f).coerceAtLeast(0.01f)
    else -> 0.01f
  }
  val sy = when {
    crt < 0.48f -> {
      val k = crt / 0.48f
      (1f - k * k * 0.992f).coerceAtLeast(0.008f)
    }
    else -> 0.008f
  }
  val curView = androidx.compose.ui.platform.LocalView.current
  SideEffect {
    (curView.context as? android.app.Activity)?.window?.let { win ->
      androidx.core.view.WindowCompat.getInsetsController(win, curView).isAppearanceLightStatusBars = false
    }
  }
  val activeSlide = DeckHubNav.slideId
  val showOv = DeckHubNav.overview
  Box(Modifier.fillMaxSize()) {
  Box(Modifier.fillMaxSize().cyberBackdropBlur(showOv || activeSlide.isNotEmpty())) {
  var prevJobSt by remember { mutableStateOf(d.st) }
  LaunchedEffect(d.st) {
    val was = prevJobSt.uppercase()
    val now = d.st.uppercase()
    val done = now.contains("ГОТОВ") || now.contains("IDLE")
    if (done && was != now) {
      if (was.contains("3D") || was.contains("BOB") || was.contains("STL")) {
        DeckHubNav.slideId = "03"
      } else if (was.contains("SD") || was.contains("IMG") || was.contains("ГЕНЕР")) {
        DeckHubNav.slideId = "04"
      }
    }
    prevJobSt = d.st
  }
  androidx.activity.compose.BackHandler(
    enabled = DeckHubNav.slideId.isNotEmpty() || DeckHubNav.overview || WebNav.open || SlicerNav.open
  ) {
    when {
      DeckHubNav.slideId.isNotEmpty() -> DeckHubNav.slideId = ""
      DeckHubNav.overview -> DeckHubNav.overview = false
      WebNav.open -> WebNav.open = false
      SlicerNav.open -> SlicerNav.open = false
    }
  }
  val winIdx = if (WebNav.open) 2 else if (SlicerNav.open) 1 else 0
  if (winIdx > 0) {
    Box(Modifier.fillMaxSize()) {
      Box(Modifier.fillMaxSize().background(Color(0xFF070A0E)).dotGrid().cyberBackdropBlur(true))
      CyberOverlayWindow(
        title = if (winIdx == 2) "WEB-DECK // READER" else "ORCA-MINI // SLICER",
        accent = if (winIdx == 2) DkCyn else DkAmb,
        onClose = { WebNav.open = false; SlicerNav.open = false }
      ) {
        AnimatedContent(
          targetState = winIdx,
          transitionSpec = {
            val dir = if (targetState > initialState) 1 else -1
            (slideInHorizontally { it * dir } + fadeIn()) togetherWith (slideOutHorizontally { -it * dir } + fadeOut())
          }
        ) { w ->
          if (w == 2) WebWindow(d) { WebNav.open = false }
          else SlicerWindow { SlicerNav.open = false }
        }
      }
    }
    return
  }
  Box(Modifier.fillMaxSize().dotGrid().background(Color.Black)) {
  Column(
    Modifier.fillMaxSize()
      .graphicsLayer(
        scaleX = sx,
        scaleY = sy,
        alpha = if (crt < 0.48f) 1f else 0f
      )
      .drawWithContent {
        drawContent()
        if (crt > 0.15f && crt < 0.48f) {
          val b = ((crt - 0.15f) / 0.33f).coerceIn(0f, 1f)
          drawRect(Color.White.copy(alpha = b * 0.85f))
        }
      }
      .background(DkBg)
      .background(androidx.compose.ui.graphics.Color(0xFFF5A623))
      .statusBarsPadding()
      .background(DkBg)
      .navigationBarsPadding()
      .imePadding()
      .dotGrid().pointerInput(Unit) {
        awaitPointerEventScope {
          var prevDist = 0f
          while (true) {
            val ev = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
            val pts = ev.changes.filter { it.pressed }
            if (pts.size >= 2) {
              val dx = pts[0].position.x - pts[1].position.x
              val dy = pts[0].position.y - pts[1].position.y
              val dist = kotlin.math.hypot(dx, dy)
              if (prevDist > 10f && dist > 10f) {
                val ratio = dist / prevDist
                if (ratio < 0.90f) DeckHubNav.overview = true
                else if (ratio > 1.12f) DeckHubNav.overview = false
              }
              prevDist = dist
            } else {
              prevDist = 0f
            }
          }
        }
      }.verticalScroll(rememberScrollState())
      .padding(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    SecTop(d)
    Section01(d)
    Section02(d)
    Section03(d)
    Section04(d)
    Section05(d)
    Section06(d)
    Section07(d)
    Section08(d)
    Section09(d)
  }
  if (crt >= 0.42f) {
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
      val cy = size.height * 0.5f
      val cx = size.width * 0.5f
      if (crt < 0.82f) {
        val p = ((crt - 0.42f) / 0.40f).coerceIn(0f, 1f)
        val hw = size.width * 0.5f * (1f - p * p)
        drawLine(
          Color(0x66C8FFF4),
          androidx.compose.ui.geometry.Offset(cx - hw, cy),
          androidx.compose.ui.geometry.Offset(cx + hw, cy),
          strokeWidth = 10.dp.toPx()
        )
        drawLine(
          Color.White,
          androidx.compose.ui.geometry.Offset(cx - hw, cy),
          androidx.compose.ui.geometry.Offset(cx + hw, cy),
          strokeWidth = 2.5.dp.toPx()
        )
      } else {
        val fade = (1f - (crt - 0.82f) / 0.18f).coerceIn(0f, 1f)
        drawCircle(
          Color(0x88C8FFF4).copy(alpha = fade * 0.6f),
          radius = 12.dp.toPx() * (0.4f + 0.6f * fade),
          center = androidx.compose.ui.geometry.Offset(cx, cy)
        )
        drawCircle(
          Color.White.copy(alpha = fade),
          radius = 3.5.dp.toPx() * fade,
          center = androidx.compose.ui.geometry.Offset(cx, cy)
        )
      }
    }
  }
  }
  }
  if (showOv) {
    CyberOverviewPane(d) { DeckHubNav.overview = false }
  }
  if (activeSlide.isEmpty() && !showOv && DeckHubNav.minTabs.isNotEmpty()) {
    Row(
      Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .padding(horizontal = 6.dp, vertical = 4.dp)
        .background(Color(0xCC05090E))
        .border(1.dp, DkCyn.copy(0.75f))
        .padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text("MIN", color = DkCyn, fontFamily = Mono, fontSize = 6.sp, fontWeight = FontWeight.Bold)
      Row(
        Modifier.weight(1f).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
      DeckHubNav.minTabs.toList().forEach { mid ->
        Row(
          Modifier.background(Color(0xFF0C141C))
            .border(1.dp, DkCyn.copy(0.8f))
            .clickable {
              DeckHubNav.minTabs.remove(mid)
              if (mid !in DeckHubNav.openTabs) DeckHubNav.openTabs.add(mid)
              DeckHubNav.slideId = mid
            }
            .padding(horizontal = 6.dp, vertical = 2.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(mid, color = DkTxt, fontFamily = Mono, fontSize = 6.5.sp, maxLines = 1)
          Text("×", color = DkMut, fontFamily = Mono, fontSize = 7.sp,
            modifier = Modifier.clickable { DeckHubNav.minTabs.remove(mid) })
        }
      }
      }
      if (DeckHubNav.minTabs.size >= 2) {
        DeckKey("×ВСЕ", border = DkMut, textCol = DkMut) {
          curView.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
          DeckHubNav.minTabs.clear()
        }
      }
      DeckKey("+", border = DkCyn, textCol = DkCyn) {
        val nxt = deckSlideOrder.firstOrNull { it !in DeckHubNav.openTabs && it !in DeckHubNav.minTabs }
          ?: deckSlideOrder.first()
        if (nxt !in DeckHubNav.openTabs) DeckHubNav.openTabs.add(nxt)
        DeckHubNav.slideId = nxt
      }
    }
  }
  if (activeSlide.isNotEmpty()) {
    Box(
      Modifier.fillMaxSize()
        .background(Color(0x4404080E))
        .pointerInput(activeSlide) {
          var dragSum = 0f
          detectHorizontalDragGestures(
            onDragEnd = {
              val list = DeckHubNav.openTabs.ifEmpty { deckSlideOrder }
              val cur = list.indexOf(activeSlide).coerceAtLeast(0)
              if (dragSum < -150f && list.size > 1) {
                DeckHubNav.slideId = list[(cur + 1) % list.size]
              } else if (dragSum > 150f && list.size > 1) {
                DeckHubNav.slideId = list[(cur - 1 + list.size) % list.size]
              }
              dragSum = 0f
            },
            onHorizontalDrag = { _, dx -> dragSum += dx }
          )
        }
    ) {
      CyberTabSlideHost(d, activeSlide, { DeckHubNav.slideId = it }, { DeckHubNav.slideId = "" })
      DeckWindowDockOverlay(
        activeId = activeSlide,
        onSelect = { DeckHubNav.slideId = it },
        onCloseTab = { tid ->
          DeckHubNav.openTabs.remove(tid)
          if (DeckHubNav.slideId == tid) {
            DeckHubNav.slideId = DeckHubNav.openTabs.lastOrNull().orEmpty()
          }
        },
        onMinimize = { tid ->
          if (tid.isNotEmpty() && tid !in DeckHubNav.minTabs) DeckHubNav.minTabs.add(tid)
          DeckHubNav.openTabs.remove(tid)
          DeckHubNav.slideId = DeckHubNav.openTabs.lastOrNull().orEmpty()
        },
        onAddNext = {
          val nxt = deckSlideOrder.firstOrNull { it !in DeckHubNav.openTabs && it !in DeckHubNav.minTabs }
            ?: deckSlideOrder.first()
          if (nxt !in DeckHubNav.openTabs) DeckHubNav.openTabs.add(nxt)
          DeckHubNav.slideId = nxt
        },
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 30.dp)
      )
    }
  }
  }
}
