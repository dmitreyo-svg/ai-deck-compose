package local.aideck.compose
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawWithContent
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import org.json.JSONObject

@Composable
fun SecTop(d: DeckState) {
  val micAsk = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission()
  ) { ok -> d.st = if (ok) "ГОТОВ" else "НЕТ MIC" }
  val ramLow = Regex("^([0-9.]+)G").find(d.badge)
    ?.groupValues?.get(1)?.toFloatOrNull()
    ?.let { it < 2.6f } ?: false
  val hot = Regex("([0-9]+)°C").find(d.badge)
    ?.groupValues?.get(1)?.toIntOrNull()
    ?.let { it >= 40 } ?: false
  Row(
    Modifier.fillMaxWidth()
      .background(DkPan, tagShape(10f))
      .border(1.dp, DkAmbDim, tagShape(10f))
      .drawBehind {
        drawRect(
          androidx.compose.ui.graphics.Color(0xFFC4E86B),
          size = Size(4.dp.toPx(), size.height)
        )
      }
      .padding(start = 10.dp, end = 8.dp,
        top = 6.dp, bottom = 6.dp),
    Arrangement.SpaceBetween,
    Alignment.CenterVertically
  ) {
    Text(
      "[ AI-DECK // 8090 ]  TERMUX-NODE",
      color = DkAmb, fontFamily = Mono,
      fontSize = 10.sp, letterSpacing = 0.8.sp,
      fontWeight = FontWeight.Bold, maxLines = 1,
      softWrap = false,
      overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f).padding(end = 6.dp)
    )
    Text(
      d.badge,
      color = if (ramLow || hot) DkAmb else DkCyn,
      fontFamily = Mono, fontSize = 9.sp, maxLines = 1,
      softWrap = false,
      modifier = Modifier.background(DkWell)
        .border(1.dp, DkMut).padding(5.dp, 2.dp)
    )
  }
  Row(
    Modifier.fillMaxWidth(),
    Arrangement.spacedBy(3.dp)
  ) {
    d.ids.forEach { id ->
      val cut = with(androidx.compose.ui.platform.LocalDensity.current) { 7.dp.toPx() }
      val sh = tagShape(7f)
      Box(
        Modifier.weight(1f).height(28.dp)
          .background(androidx.compose.ui.graphics.Color(0xFF1B1F21), sh)
          .border(1.dp, DkMut, sh)
          .clickable { d.tog(id) },
        Alignment.Center
      ) {
        Text(id, color = DkAmb, fontFamily = Mono,
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold)
      }
    }
    val mCut = with(androidx.compose.ui.platform.LocalDensity.current) { 7.dp.toPx() }
    val mSh = tagShape(7f)
    Box(
      Modifier.weight(1f).height(28.dp)
        .background(androidx.compose.ui.graphics.Color(0xFF1B1F21), mSh)
        .border(1.dp, DkAmb, mSh)
        .clickable {
          val safeIds = d.ids.filter { it != "08" }
          val collapse = safeIds.any { it !in d.folded }
          d.folded = if (collapse) d.ids.toSet() else setOf("08")
          d.ids.forEach {
            d.sp.edit().putBoolean("f_$it", it in d.folded).apply()
          }
        },
      Alignment.Center
    ) {
      Text(if (d.ids.any { it != "08" && it !in d.folded }) "-" else "+", color = DkAmb, fontFamily = Mono,
        fontSize = 11.sp)
    }
  }
  Row(
    Modifier.fillMaxWidth(),
    Arrangement.spacedBy(5.dp),
    Alignment.CenterVertically
  ) {
    OffRocker(
      onTap = { d.voice.cancel(); d.crtOff = true },
      onHold = {
        d.sc.launch(Dispatchers.IO) {
          val j = JSONObject()
          NativeApi.post("/api/shutdown", j, 1500)
        }
        d.voice.cancel()
        d.crtOff = true
      }
    )
    DeckKey(
      "ПОВТОР TTS", Modifier.weight(0.36f).height(32.dp),
      border = DkAmbDim, textCol = DkAmb
    ) { d.speak(d.reply) }
    BgTaskSlot(Modifier.weight(0.40f).height(32.dp).clickable { val sec = if ("3D" in d.st) "03" else "04"; d.folded = d.folded - sec })
    DeckKey(
      "ОБЗОР", Modifier.weight(0.26f).height(32.dp),
      border = DkCyn, textCol = DkCyn
    ) { DeckHubNav.overview = true }
  }
  Row(
    Modifier.fillMaxWidth()
      .background(DkPan, cutShape(12f))
      .border(1.dp, DkAmbDim, cutShape(12f))
      .drawBehind {
        drawRect(DkCyn, size = Size(4.dp.toPx(), size.height))
      }
      .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
    Arrangement.SpaceBetween,
    Alignment.CenterVertically
  ) {
    val avSh = RoundedCornerShape(10.dp)
    Box(
      Modifier.size(116.dp, 132.dp)
        .clip(avSh).background(DkWell)
        .border(1.5.dp, DkCyn, avSh)
        .drawWithContent {
          drawContent()
          val bh = 6.dp.toPx()
          drawRect(
            DkCyn,
            Offset(0f, size.height - bh),
            Size(size.width, bh)
          )
        }
        .drawBehind {
          drawLine(
            DkCyn, Offset(0f, size.height - 3f),
            Offset(size.width, size.height - 3f), 10f
          )
        },
      Alignment.Center
    ) {
      val bm = d.avBmp
      if (bm != null) {
        Image(
          bm.asImageBitmap(), null,
          Modifier.fillMaxSize(),
          contentScale = ContentScale.Crop
        )
      } else {
        Text("AI", color = DkAmb, fontFamily = Mono,
          fontSize = 18.sp)
      }
    }
    EqPanel(
      active = d.vDown || d.st == "ДУМАЕТ...",
      rms = d.rms,
      modelTag = d.shortM(d.selLlm),
      onStop = {
        NativeApi.cancelChat()
        d.voice.cancel()
        d.st = "ГОТОВ"
      },
      onCycleModel = {
        val pool = (d.llms + listOf("online", "on-cod")).distinct()
        if (pool.isNotEmpty()) {
          val i = (pool.indexOf(d.selLlm) + 1) % pool.size
          val nx = pool[i]
          d.selLlm = nx
          d.sc.launch(Dispatchers.IO) {
            val j = JSONObject()
              .put("model", nx).put("llm", nx)
            NativeApi.post("/api/llm/switch", j)
          }
        }
      },
      tickerText = when {
        d.vDown || (d.prompt.isNotBlank() && !d.st.contains("ГОВОРИТ")) -> d.prompt
        d.reply.isNotBlank() -> d.reply
        else -> d.selLlm
      },
      roleTag = when {
        d.st.contains("ГОВОРИТ") || d.st.contains("ДУМАЕТ") -> "NOW PLAYING // AGENT"
        d.vDown || d.prompt.isNotBlank() -> "LIVE INPUT // USER"
        else -> "STANDBY // RADIO"
      }
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Box(
        Modifier.width(102.dp)
          .background(DkWell, tagShape(6f))
          .border(1.dp, DkAmbDim, tagShape(6f))
          .padding(vertical = 4.dp),
        Alignment.Center
      ) {
        val ready = d.st == "ГОТОВ"
        val dotCol = if (ready) Color(0xFFC4E86B) else DkAmb
        val txtCol = if (ready) DkCyn else DkAmb
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
          Box(
            Modifier.size(10.dp)
              .background(
                if (ready) Color(0x44C4E86B) else Color.Transparent
              ),
            Alignment.Center
          ) {
            Box(Modifier.size(6.dp).background(dotCol))
          }
          Text(
            d.st, color = txtCol,
            fontFamily = Mono, fontSize = 9.sp,
            fontWeight = FontWeight.Bold, maxLines = 1
          )
        }
      }
      Spacer(Modifier.height(6.dp))
      val voiceCtx = androidx.compose.ui.platform.LocalContext.current
      TriVoiceKey(
        down = d.vDown, rms = d.rms,
        onDown = {
          val p = Manifest.permission.RECORD_AUDIO
          val ok = ContextCompat.checkSelfPermission(
            d.ctx, p
          ) == PackageManager.PERMISSION_GRANTED
          if (!ok) {
            micAsk.launch(p)
            return@TriVoiceKey
          }
          d.vDown = true
          d.st = "СЛУШАЮ..."
          d.voice.start()
        },
        onUp = { c ->
          d.vDown = false
          if (c) {
            d.voice.cancel()
            d.st = "ГОТОВ"
          } else {
            d.st = "РАСПОЗНАЮ..."
            d.voice.stop()
          }
        }
      )
    }
  }
  val dlgCut = with(androidx.compose.ui.platform.LocalDensity.current) { 14.dp.toPx() }
  val dlgSh = androidx.compose.foundation.shape.GenericShape {
    z, _ ->
    moveTo(0f, 0f)
    lineTo(z.width, 0f)
    lineTo(z.width, z.height - dlgCut)
    lineTo(z.width - dlgCut, z.height)
    lineTo(0f, z.height)
    close()
  }
  Row(
    Modifier.fillMaxWidth().height(72.dp)
      .background(DkWell, dlgSh)
      .border(1.dp, DkTxt, dlgSh)
  ) {
    Box(
      Modifier.width(22.dp).fillMaxHeight()
        .background(DkTxt),
      Alignment.Center
    ) {
      Text(
        "AT // 04_32", color = DkBg,
        fontFamily = Mono, fontSize = 7.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1, softWrap = false,
        modifier = Modifier
          .wrapContentSize(unbounded = true)
          .graphicsLayer(rotationZ = -90f)
      )
    }
    Column(
      Modifier.weight(1f).fillMaxHeight()
        .drawBehind {
          val w = size.width
          val h = size.height
          for (r in 0..2) for (c in 0..r) {
            drawCircle(
              DkTxt.copy(0.85f), 1.4.dp.toPx(),
              Offset(
                w - 10.dp.toPx() - c * 5.dp.toPx(),
                h - 8.dp.toPx() - (2 - r) * 5.dp.toPx()
              )
            )
          }
        }.padding(8.dp)
    ) {
      val busy = "ДУМАЕТ" in d.st ||
        "СЛУШАЮ" in d.st || "ГОВОРИТ" in d.st
      var blk by remember { mutableStateOf(true) }
      var pct by remember { mutableIntStateOf(0) }
      LaunchedEffect(busy) {
        while (true) {
          blk = !blk
          pct = if (busy) (pct + 7) % 100 else 0
          delay(750)
        }
      }
      Row(
        Modifier.fillMaxWidth(),
        Arrangement.SpaceBetween
      ) {
        Text(if (busy) "04 · ${d.st}" else "04 · IDLE",
          color = if (busy) DkAmb else DkMut,
          fontFamily = Mono, fontSize = 8.sp)
        Text("%02d%%".format(pct), color = DkMut,
          fontFamily = Mono, fontSize = 8.sp)
      }
      Spacer(Modifier.height(3.dp))
      Box(
        Modifier.fillMaxWidth().height(2.dp)
          .background(DkAmbDim)
      ) {
        Box(
          Modifier.fillMaxWidth(if (busy) (pct / 100f).coerceIn(0.12f, 1f) else 0.14f)
            .fillMaxHeight().background(if (busy) DkCyn else DkAmb)
        )
      }
      Spacer(Modifier.height(6.dp))
      Text(
        androidx.compose.ui.text.buildAnnotatedString {
          append(d.reply.ifEmpty { "КАНАЛ ГОТОВ...  " })
          pushStyle(
            androidx.compose.ui.text.SpanStyle(
              color = DkAmb.copy(
                alpha = if (blk) 1f else 0f
              )
            )
          )
          append("▮")
          pop()
        },
        color = DkTxt, fontFamily = Mono,
        fontSize = 11.sp, maxLines = 2
      )
    }
  }
}

@Composable
private fun BgTaskSlot(mod: Modifier) {
  var label by remember { mutableStateOf("SD / 3D · IDLE") }
  var col by remember { mutableStateOf(DkAmbDim) }
  var frac by remember { mutableStateOf(0f) }

  LaunchedEffect(Unit) {
    var tick = 0
    while (true) {
      val st = withContext(Dispatchers.IO) {
        NativeApi.get("/api/status", 2000)
      }
      val q = st?.optJSONObject("q")
      val cur = q?.optJSONObject("cur")
      val pend = q?.optJSONArray("pending")?.length() ?: 0
      val bp = st?.optJSONObject("bprog")

      val sdActive = cur != null
      val b3dActive = bp != null
      val show3d = b3dActive && (!sdActive || (tick / 2) % 2 == 1)

      when {
        show3d && bp != null -> {
          val sec = bp.optDouble("sec", 0.0).toInt()
          val est = bp.optDouble("est", 20.0).toInt().coerceAtLeast(1)
          val extra = if (sdActive) " · +SD" else ""
          label = "3D $sec/${est}с$extra"
          col = DkCyn
          frac = (sec.toFloat() / est.toFloat()).coerceIn(0.06f, 0.97f)
        }
        sdActive && cur != null -> {
          val sec = cur.optInt("sec", 0)
          val est = cur.optInt("est", 45).coerceAtLeast(1)
          val tail = when {
            pend > 0 -> " · +$pend"
            b3dActive -> " · +3D"
            else -> ""
          }
          label = "SD $sec/${est}с$tail"
          col = DkAmb
          frac = (sec.toFloat() / est.toFloat()).coerceIn(0.06f, 0.97f)
        }
        pend > 0 -> {
          label = "SD ОЧЕРЕДЬ: $pend"
          col = DkAmb
          frac = 0.08f
        }
        else -> {
          label = "SD / 3D · IDLE"
          col = DkAmbDim
          frac = 0f
        }
      }
      tick++
      kotlinx.coroutines.delay(if (sdActive || b3dActive || pend > 0) 1200L else 2500L)
    }
  }

  Box(
    mod
      .background(DkPan, cutShape(8f))
      .border(1.dp, col, cutShape(8f))
      .drawBehind {
        if (frac > 0f) {
          val h = 2.5.dp.toPx()
          drawRect(
            color = col,
            topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - h),
            size = Size(size.width * frac, h)
          )
        }
      },
    contentAlignment = Alignment.Center
  ) {
    Text(
      label,
      color = if (frac > 0f) col else DkTxt,
      fontSize = 10.sp,
      maxLines = 1
    )
  }
}

