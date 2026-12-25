package local.aideck.compose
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
  Row(
    Modifier.fillMaxWidth()
      .background(DkPan, tagShape(8f))
      .border(1.dp, DkBrd, tagShape(8f))
      .drawBehind {
        drawRect(androidx.compose.ui.graphics.Color(0xFFA3E635), size = Size(4.dp.toPx(), size.height))
      }
      .padding(start = 10.dp, end = 6.dp,
        top = 7.dp, bottom = 7.dp),
    Arrangement.SpaceBetween,
    Alignment.CenterVertically
  ) {
    Text(
      "[ AI-DECK // 8090 ] TERMUX-NODE",
      color = DkAmb, fontFamily = Mono,
      fontSize = 10.sp, fontWeight = FontWeight.Bold
    )
    Text(
      d.badge, color = DkCyn, fontFamily = Mono,
      fontSize = 8.sp, maxLines = 1,
      modifier = Modifier.background(DkWell)
        .border(1.dp, DkBrd).padding(4.dp, 2.dp)
    )
  }
  Row(
    Modifier.fillMaxWidth(),
    Arrangement.spacedBy(3.dp)
  ) {
    d.ids.forEach { id ->
      val on = id !in d.folded
      val sh = tagShape(6f)
      Box(
        Modifier.weight(1f).height(26.dp)
          .background(if (on) DkPan else DkWell, sh)
          .border(1.dp, if (on) DkAmb else DkBrd, sh)
          .clickable { d.tog(id) },
        Alignment.Center
      ) {
        Text(id, color = DkAmb, fontFamily = Mono,
          fontSize = 9.sp)
      }
    }
    Box(
      Modifier.width(24.dp).height(26.dp)
        .background(DkWell).border(1.dp, DkAmb)
        .clickable {
          val allF = d.folded.size < d.ids.size
          d.folded = if (allF) d.ids.toSet()
          else emptySet()
          d.ids.forEach {
            d.sp.edit().putBoolean("f_$it", allF).apply()
          }
        },
      Alignment.Center
    ) {
      Text("-", color = DkAmb, fontFamily = Mono,
        fontSize = 11.sp)
    }
  }
  Row(
    Modifier.fillMaxWidth(),
    Arrangement.spacedBy(8.dp),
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
      "ПОВТОР TTS", Modifier.weight(1f).height(32.dp),
      border = DkAmbDim, textCol = DkAmb
    ) { d.speak(d.reply) }
  }
  Row(
    Modifier.fillMaxWidth()
      .background(DkPan, cutShape(12f))
      .border(1.dp, DkBrd, cutShape(12f))
      .padding(8.dp),
    Arrangement.SpaceBetween,
    Alignment.CenterVertically
  ) {
    val avSh = RoundedCornerShape(10.dp)
    Box(
      Modifier.size(112.dp, 132.dp)
        .clip(avSh).background(DkWell)
        .border(1.dp, DkCyn, avSh)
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
        if (d.llms.isNotEmpty()) {
          val i = (d.llms.indexOf(d.selLlm) + 1) %
            d.llms.size
          val nx = d.llms[i]
          d.selLlm = nx
          d.sc.launch(Dispatchers.IO) {
            val j = JSONObject()
              .put("model", nx).put("llm", nx)
            val md = java.net.URLEncoder.encode(
              j.optString("model", "4b").lowercase().let {
                when {
                  "online-code" in it -> "online-code"
                  "online" in it -> "online"
                  "coder" in it -> "coder"
                  "1.7" in it -> "1.7b"
                  else -> "4b"
                }
              }, "UTF-8"
            )
            NativeApi.post(
              "/api/llm/switch?mode=$md", j
            )
          }
        }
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
        Text(
          "■ ${d.st}", color = DkAmb,
          fontFamily = Mono, fontSize = 9.sp,
          fontWeight = FontWeight.Bold, maxLines = 1
        )
      }
      Spacer(Modifier.height(6.dp))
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
          d.st = "СЛУШАЮ"
          d.voice.start()
        },
        onUp = { c ->
          d.vDown = false
          if (c) {
            d.voice.cancel()
            d.st = "ГОТОВ"
          } else {
            d.st = "РАСПОЗНАЮ"
            d.voice.stop()
          }
        }
      )
    }
  }
  Row(
    Modifier.fillMaxWidth().height(72.dp)
      .background(DkWell, tagShape(12f))
      .border(1.dp, DkTxt, tagShape(12f))
  ) {
    Box(
      Modifier.width(22.dp).fillMaxHeight()
        .background(androidx.compose.ui.graphics.Color(0xFFEAECEF)),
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
        "СЛУШАЮ" in d.st
      var blk by remember { mutableStateOf(true) }
      var pct by remember { mutableIntStateOf(0) }
      LaunchedEffect(busy) {
        while (true) {
          blk = !blk
          pct = if (busy) (pct + 7) % 100 else 0
          delay(480)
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
            .fillMaxHeight().background(DkAmb)
        )
      }
      Spacer(Modifier.height(6.dp))
      Text(
        d.reply.ifEmpty { if (blk) "КАНАЛ ГОТОВ...  ▌" else "КАНАЛ ГОТОВ...   " },
        color = DkTxt, fontFamily = Mono,
        fontSize = 11.sp, maxLines = 2
      )
    }
  }
}
