package local.aideck.compose
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import org.json.JSONObject

@Composable
fun Section01(d: DeckState) {
  val h = "[01 // SYS-CTRL] · МОДЕЛЬ И ОЗУ"
  DeckSection(h, d.bg("01"), "01" in d.folded, {
    d.tog("01")
  }) {
    val lp = listOf(
      "1.7B" to "1.7", "CODER" to "coder",
      "4B" to "4b", "ONLINE" to "online",
      "ON-CODE" to "online-code"
    )
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(4.dp)
    ) {
      lp.forEach { (lbl, k) ->
        DeckKey(lbl, Modifier.weight(1f).height(34.dp)) {
          val nx = if (k == "online") "online"
          else d.llms.firstOrNull {
            it.contains(k, true)
          } ?: k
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
    }
    Box(
      Modifier.fillMaxWidth().background(DkWell)
        .border(1.dp, DkBrd).padding(6.dp, 3.dp)
    ) {
      val s = if (d.selLlm.isEmpty()) "OFF"
      else d.shortM(d.selLlm)
      Text(s, color = DkCyn, fontFamily = Mono,
        fontSize = 9.sp)
    }
    val lSt = if (d.selLlm.isEmpty()) "off" else "on"
    Text(
      "LLM:$lSt | ${d.badge} | Задача:-",
      color = Color(0xFFC4E86B),
      fontFamily = Mono, fontSize = 9.sp
    )
    DeckKey(
      "СТОП ВСЁ", Modifier.fillMaxWidth(),
      DkRed, Color(0xFFF87171)
    ) {
      NativeApi.cancelChat()
      d.voice.cancel()
      d.st = "ГОТОВ"
      d.sc.launch(Dispatchers.IO) {
        val j = JSONObject()
        NativeApi.post("/api/panic", j, 2000)
      }
    }
    DeckKey(
      "БЭКАП СКРИПТОВ", Modifier.fillMaxWidth(),
      DkAmbDim, DkAmb
    ) {
      d.sc.launch(Dispatchers.IO) {
        val j = JSONObject()
        NativeApi.post("/api/backup", j, 5000)
      }
    }
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.SpaceBetween
    ) {
      Text("RAM USED", color = DkMut,
        fontFamily = Mono, fontSize = 8.sp)
      Text(d.badge, color = DkMut,
        fontFamily = Mono, fontSize = 8.sp)
    }
    Box(
      Modifier.fillMaxWidth().height(5.dp)
        .background(DkWell).border(1.dp, DkAmbDim)
    ) {
      Box(
        Modifier.fillMaxWidth(0.48f)
          .fillMaxHeight().background(DkCyn)
      )
    }
    var lOp by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
      DeckKey(
        d.selLlm.ifEmpty { "Выбрать LLM" },
        Modifier.fillMaxWidth(), DkBrd, DkTxt
      ) { lOp = true }
      DropdownMenu(lOp, { lOp = false }) {
        d.llms.forEach { m ->
          DropdownMenuItem(
            text = { Text(m, fontSize = 10.sp) },
            onClick = {
              d.selLlm = m
              lOp = false
              d.sc.launch(Dispatchers.IO) {
                val j = JSONObject()
                  .put("model", m).put("llm", m)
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
          )
        }
      }
    }
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(4.dp)
    ) {
      DeckKey("СТАРТ", Modifier.weight(1f)) {
        d.sc.launch(Dispatchers.IO) {
          val j = JSONObject()
          NativeApi.post("/api/llm/start", j, 5000)
        }
      }
      DeckKey("СТОП LLM", Modifier.weight(1f)) {
        d.sc.launch(Dispatchers.IO) {
          val j = JSONObject()
          NativeApi.post("/api/llm/stop", j, 4000)
        }
      }
      DeckKey("СТОП ЗАДАЧУ", Modifier.weight(1f)) {
        d.sc.launch(Dispatchers.IO) {
          val j = JSONObject()
          NativeApi.post("/api/job/stop", j, 4000)
        }
      }
    }
  }
}

@Composable
fun Section02(d: DeckState) {
  val h = "[02 // CHAT-CODE] · ЧАТ, КОД И TTS"
  DeckSection(h, d.bg("02"), "02" in d.folded, {
    d.tog("02")
  }) {
    var vOp by remember { mutableStateOf(false) }
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(6.dp),
      Alignment.CenterVertically
    ) {
      Box(Modifier.weight(1f)) {
        DeckKey("${d.vWho} ⌄", Modifier.fillMaxWidth(),
          DkBrd) { vOp = true }
        DropdownMenu(vOp, { vOp = false }) {
          listOf("Ирина (ж)", "Руслан (м)").forEach { v ->
            DropdownMenuItem(
              text = { Text(v, fontSize = 11.sp) },
              onClick = { d.vWho = v; vOp = false }
            )
          }
        }
      }
      val tb = if (d.ttsOn) DkAmb else DkAmbDim
      Row(
        Modifier.background(DkWell, tagShape(7f))
          .border(1.dp, tb, tagShape(7f))
          .clickable { d.ttsOn = !d.ttsOn }
          .padding(horizontal = 10.dp, vertical = 8.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically
      ) {
        Box(
          Modifier.size(14.dp)
            .background(if (d.ttsOn) DkAmb else DkPan)
            .border(1.dp, tb),
          Alignment.Center
        ) {
          if (d.ttsOn) {
            Text("✓", color = DkBg, fontSize = 10.sp,
              fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
          }
        }
        Text(
          "ОЗВУЧИВАТЬ",
          color = if (d.ttsOn) DkAmb else DkTxt,
          fontFamily = Mono, fontSize = 10.sp,
          fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
        )
      }
    }
    var pOp by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
      DeckKey("${d.prof} ⌄", Modifier.fillMaxWidth(),
        DkBrd) { pOp = true }
      DropdownMenu(pOp, { pOp = false }) {
        listOf("Чат", "Код", "3D .pipe", "SD промпт")
          .forEach { pr ->
            DropdownMenuItem(
              text = { Text(pr, fontSize = 11.sp) },
              onClick = { d.prof = pr; pOp = false }
            )
          }
      }
    }
    OutlinedTextField(
      d.prompt, { d.prompt = it },
      Modifier.fillMaxWidth().height(84.dp),
      textStyle = androidx.compose.ui.text.TextStyle(
        color = DkTxt, fontFamily = Mono, fontSize = 12.sp
      ),
      colors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = DkTxt,
        unfocusedTextColor = DkTxt,
        cursorColor = DkAmb,
        focusedBorderColor = DkAmb,
        unfocusedBorderColor = DkAmbDim,
        focusedContainerColor = DkWell,
        unfocusedContainerColor = DkWell
      )
    )
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      DeckKey("+ ФОТО", border = DkCyn, textCol = DkCyn) {
        d.st = "ФОТО В ЧАТЕ"
      }
      DeckKey("В РЕФ-ПРОМПТ", border = DkAmb,
        textCol = DkAmb) {
        d.drawP = d.prompt
        d.folded = d.folded - "04"
      }
    }
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(6.dp)
    ) {
      DeckKey("ОТПРАВИТЬ", Modifier.weight(1f),
        DkAmb, DkAmb) { d.sendChat(d.prompt) }
      DeckKey("ВСТАВИТЬ", border = DkCyn, textCol = DkCyn) {
        val cm = d.ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(d.ctx)?.toString().orEmpty()
        if (clip.isNotEmpty()) d.prompt = if (d.prompt.isBlank()) clip else "${d.prompt}\n$clip"
      }
      DeckKey("ОЧИСТИТЬ", Modifier.weight(1f),
        DkAmb, DkAmb) {
        d.prompt = ""
        d.reply = ""
        d.sc.launch(Dispatchers.IO) {
          val j = JSONObject()
          NativeApi.post("/api/chat/clear", j, 3000)
        }
      }
    }
    Box(
      Modifier.fillMaxWidth().heightIn(min = 34.dp)
        .background(DkWell).border(1.dp, DkBrd)
        .drawBehind {
          drawRect(DkCyn, size = Size(4f, size.height))
        }.padding(start = 10.dp, end = 6.dp,
          top = 6.dp, bottom = 6.dp)
    ) {
      Text(d.reply.ifEmpty { "▌" },
        color = if (d.reply.isEmpty()) DkAmb else DkTxt, fontFamily = Mono,
        fontSize = 10.sp)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      DeckKey("КОПИРОВАТЬ", border = DkCyn,
        textCol = DkCyn) {
        val cm = d.ctx.getSystemService(
          ClipboardManager::class.java
        )
        val cd = ClipData.newPlainText("reply", d.reply)
        cm?.setPrimaryClip(cd)
      }
      DeckKey("ОЗВУЧИТЬ", border = DkAmb,
        textCol = DkAmb) { d.speak(d.reply) }
    }
    DeckKey(
      "В 3D-BOB И СОБРАТЬ",
      Modifier.fillMaxWidth(), DkAmbDim, DkAmb
    ) {
      if (d.reply.isNotEmpty()) d.bobCode = d.reply
      d.folded = d.folded - "03"
    }
  }
}
