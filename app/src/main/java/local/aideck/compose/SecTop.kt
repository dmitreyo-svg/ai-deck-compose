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
        drawRect(androidx.compose.ui.graphics.Color(0xFFC4E86B), size = Size(4.dp.toPx(), size.height))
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
      val avAct = d.vDown || "ДУМАЕТ" in d.st ||
        "ГОВОР" in d.st || "СЛУШАЮ" in d.st
      val avCol = if (avAct) DkAmb else DkCyn
      val dotCol = if (avAct) DkAmb else androidx.compose.ui.graphics.Color(0xFFC4E86B)
      Row(
        Modifier.widthIn(min = 96.dp)
          .background(DkWell, tagShape(6f))
          .border(
            1.dp, if (avAct) DkAmb else DkAmbDim,
            tagShape(6f)
          )
          .padding(horizontal = 8.dp, vertical = 4.dp),
        Arrangement.spacedBy(6.dp),
        Alignment.CenterVertically
      ) {
        Box(Modifier.size(6.dp).background(dotCol))
        Text(
          d.st, color = avCol, fontFamily = Mono,
          fontSize = 10.sp, fontWeight = FontWeight.Bold,
          maxLines = 1
        )
      }
    }
  }
  Row(
    Modifier.fillMaxWidth().height(72.dp)
      .background(DkWell, tagShape(12f))
      .border(1.dp, DkTxt, tagShape(12f))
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
        "СЛУШАЮ" in d.st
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
            .fillMaxHeight().background(DkAmb)
        )
      }
      Spacer(Modifier.height(6.dp))
      Text(
        d.reply.ifEmpty { androidx.compose.ui.text.buildAnnotatedString {
          append("КАНАЛ ГОТОВ...  ")
          pushStyle(androidx.compose.ui.text.SpanStyle(color = DkAmb.copy(
            alpha = if (blk) 1f else 0f
          )))
          append("▮")
          pop()
        } },
        color = DkTxt, fontFamily = Mono,
        fontSize = 11.sp, maxLines = 2
      )
    }
  }
}
