package local.aideck.compose
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import java.net.URLEncoder
import kotlin.math.min
import kotlinx.coroutines.*
import org.json.JSONObject

object SlicerNav {
  var open by mutableStateOf(false)
  var file by mutableStateOf("")
}
@Composable
fun SlicerWindow(onClose: () -> Unit) {
  val sc = rememberCoroutineScope()
  val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("slicer_prefs", 0)
  var view3d by remember { mutableStateOf(true) }
  var yaw by remember { mutableFloatStateOf(0.55f) }
  var pitch by remember { mutableFloatStateOf(0.68f) }
  var stepPct by remember { mutableFloatStateOf(1f) }
  var playHead by remember { mutableStateOf(false) }
  var posX by remember { mutableFloatStateOf(90f) }
  var posY by remember { mutableFloatStateOf(90f) }
  var supOn by remember { mutableStateOf(false) }
  var showW by remember { mutableStateOf(true) }
  var showI by remember { mutableStateOf(true) }
  var showT by remember { mutableStateOf(false) }
  var brkTxt by remember { mutableStateOf("") }
  var tab by remember { mutableStateOf("bed") }
  val isLand = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
  var layerH by remember { mutableFloatStateOf(prefs.getFloat("layerH", 0.2f)) }
  var nozD by remember { mutableFloatStateOf(prefs.getFloat("nozD", 0.4f)) }
  var adapt by remember { mutableStateOf(prefs.getBoolean("adapt", false)) }
  var playing by remember { mutableStateOf(false) }
  var stlList by remember { mutableStateOf<List<String>>(emptyList()) }
  var bedSx by remember { mutableFloatStateOf(42f) }
  var bedSy by remember { mutableFloatStateOf(34f) }
  var walls by remember { mutableIntStateOf(prefs.getInt("walls", 2)) }
  var inf by remember { mutableIntStateOf(prefs.getInt("inf", 20)) }
  var pat by remember { mutableStateOf(prefs.getString("pat", "grid") ?: "grid") }
  var brim by remember { mutableStateOf(prefs.getString("brim", "skirt") ?: "skirt") }
  var mat by remember { mutableStateOf(prefs.getString("mat", "PLA") ?: "PLA") }
  LaunchedEffect(layerH, nozD, adapt, walls, inf, pat, brim, mat) {
    prefs.edit().putFloat("layerH", layerH).putFloat("nozD", nozD)
      .putBoolean("adapt", adapt).putInt("walls", walls).putInt("inf", inf)
      .putString("pat", pat).putString("brim", brim).putString("mat", mat).apply()
  }
  var scalePct by remember { mutableIntStateOf(100) }
  var rotDeg by remember { mutableIntStateOf(0) }
  var gcode by remember { mutableStateOf("") }
  var totalLay by remember { mutableIntStateOf(1) }
  var curLay by remember { mutableIntStateOf(0) }
  var layZ by remember { mutableFloatStateOf(0f) }
  var segs by remember { mutableStateOf<List<FloatArray>>(emptyList()) }
  val segLens = remember(segs) {
    val arr = FloatArray(segs.size)
    var acc = 0f
    for (i in segs.indices) {
      val g = segs[i]
      val d = kotlin.math.hypot(g[2] - g[0], g[3] - g[1]).coerceAtLeast(0.05f)
      acc += d
      arr[i] = acc
    }
    arr
  }
  val totalMm = segLens.lastOrNull() ?: 0f
  LaunchedEffect(playHead, curLay, totalMm) {
    while (playHead && totalMm > 0.1f) {
      kotlinx.coroutines.delay(24L)
      val dPct = (1.6f / totalMm).coerceIn(0.002f, 0.025f)
      stepPct = if (stepPct >= 0.998f) 0.005f else (stepPct + dPct).coerceAtMost(1f)
    }
  }
  var kinds by remember { mutableStateOf<List<String>>(emptyList()) }
  var info by remember { mutableStateOf("ВЫБЕРИ ДЕТАЛЬ И НАЖМИ НАРЕЗАТЬ") }
  LaunchedEffect(SlicerNav.file) {
    if (SlicerNav.file.isNotBlank()) {
      val dims = withContext(Dispatchers.IO) {
        runCatching {
          val enc = URLEncoder.encode(SlicerNav.file, "UTF-8")
          val u = java.net.URL("${NativeApi.BASE}/files/$enc")
          val c = (u.openConnection() as java.net.HttpURLConnection).apply { connectTimeout = 4000; readTimeout = 10000 }
          val m = c.inputStream.use { parseStlBytes(it.readBytes()) }.also { c.disconnect() }
          m?.let { it.sx to it.sy }
        }.getOrNull()
      }
      if (dims != null) { bedSx = dims.first.coerceAtLeast(1f); bedSy = dims.second.coerceAtLeast(1f) }
    }
  }
  val keepView = androidx.compose.ui.platform.LocalView.current
  DisposableEffect(keepView) {
    val win = (keepView.context as? android.app.Activity)?.window
    win?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    onDispose {
      playHead = false
      win?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
  }
  LaunchedEffect(Unit) {
    stlList = withContext(Dispatchers.IO) {
      val a = NativeApi.get("/api/files", 5000)?.optJSONArray("files")
      if (a == null) emptyList() else (0 until a.length()).map { a.getString(it) }.filter { it.endsWith(".stl", true) }
    }
  }
  val loadLayer: (Int) -> Unit = { idx ->
    if (gcode.isNotEmpty()) sc.launch(Dispatchers.IO) {
      val enc = URLEncoder.encode(gcode, "UTF-8")
      val r = NativeApi.get("/api/slicer/layer?file=$enc&idx=$idx&span=${if (view3d) 12 else 1}", 10000)
      val arr = r?.optJSONArray("segs")
      val sL = ArrayList<FloatArray>(); val kL = ArrayList<String>()
      if (arr != null) for (i in 0 until arr.length()) {
        val it = arr.optJSONArray(i) ?: continue
        sL.add(floatArrayOf(it.optDouble(0).toFloat(), it.optDouble(1).toFloat(), it.optDouble(2).toFloat(), it.optDouble(3).toFloat(), it.optDouble(5, 0.0).toFloat()))
        kL.add(it.optString(4, "W"))
      }
      withContext(Dispatchers.Main) {
        layZ = (r?.optDouble("z") ?: 0.0).toFloat(); segs = sL; kinds = kL
      }
    }
  }
  LaunchedEffect(playing, totalLay, tab) {
    while (playing && tab == "layers" && totalLay > 1) {
      kotlinx.coroutines.delay(140L)
      curLay = (curLay + 1) % totalLay
      loadLayer(curLay)
    }
  }
  val runSlice = {
    val noz = if (mat == "PETG") 240 else if (mat == "TPU") 225 else 210
    val bed = if (mat == "PETG") 80 else if (mat == "TPU") 50 else 60
    info = "НАРЕЗКА..."
    sc.launch(Dispatchers.IO) {
      val j = JSONObject().put("file", SlicerNav.file).put("layer", layerH.toDouble())
        .put("infill", inf).put("walls", walls).put("brim", brim).put("pattern", pat)
        .put("scale", scalePct).put("rot", rotDeg).put("nozzle", noz).put("bed", bed).put("nozzle_d", nozD.toDouble()).put("adaptive", adapt).put("pos_x", posX.toDouble()).put("pos_y", posY.toDouble()).put("supports", supOn)
      val r = NativeApi.post("/api/slicer/run", j, 45000)
      val fn = r?.optString("file").orEmpty()
      val ly = (r?.optInt("layers") ?: 1).coerceAtLeast(1)
      withContext(Dispatchers.Main) {
        if (fn.isNotEmpty()) {
          gcode = fn; totalLay = ly; curLay = 0; tab = "layers"
          val warn = if (r?.optBoolean("fit_bed", true) == false) " · >180ММ!" else ""
          val bk = r?.optJSONObject("breakdown")
          brkTxt = if (bk == null) "" else "СТ:${bk.optJSONObject("W")?.optDouble("g", 0.0)}г ЗАП:${bk.optJSONObject("I")?.optDouble("g", 0.0)}г ПОД:${bk.optJSONObject("S")?.optDouble("g", 0.0)}г"
          info = "$fn · $ly сл. · ${r?.optDouble("grams", 0.0)} г · ~${r?.optInt("est_min")} м$warn"
          loadLayer(0)
        } else info = "ERR: ${r?.optString("error").orEmpty().take(30)}"
      }
    }
  }
  val tabOrder = listOf("bed", "layers", "cfg")
  var dragSum by remember { mutableFloatStateOf(0f) }
  Column(
    Modifier
      .fillMaxSize()
      .background(Color(0xFF0A0C0E))
      .statusBarsPadding()
      .navigationBarsPadding()
      .padding(8.dp)
      .pointerInput(tab) {
        detectHorizontalDragGestures(
          onDragStart = { dragSum = 0f },
          onHorizontalDrag = { _, dx -> dragSum += dx },
          onDragEnd = {
            val i = tabOrder.indexOf(tab)
            if (dragSum < -110f && i < tabOrder.lastIndex) tab = tabOrder[i + 1]
            else if (dragSum > 110f) {
              if (i > 0) tab = tabOrder[i - 1] else onClose()
            }
          }
        )
      },
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
      DeckKey("ДЕКА", Modifier.weight(0.7f), DkBrd, DkTxt) { onClose() }
      DeckKey("ВЕБ", Modifier.weight(0.6f), DkCyn, DkCyn) { SlicerNav.open = false; WebNav.open = true }
      DeckKey("STL: ${SlicerNav.file.ifEmpty { "ВЫБРАТЬ" }.take(12)}", Modifier.weight(1.6f), DkAmb, DkAmb) {
        if (stlList.isNotEmpty()) {
          val i = (stlList.indexOf(SlicerNav.file) + 1) % stlList.size
          SlicerNav.file = stlList[i]
          gcode = ""; segs = emptyList(); playing = false; info = "ВЫБРАН: ${SlicerNav.file}"
        }
      }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
      listOf("bed" to "СТОЛ", "layers" to "СЛОИ", "cfg" to "ПАРАМЕТРЫ").forEach { (id, cap) ->
        DeckKey(cap, Modifier.weight(1f), if (tab == id) DkCyn else DkBrd, if (tab == id) DkCyn else DkMut) { tab = id }
      }
    }
    Text(info, color = DkAmb, fontFamily = Mono, fontSize = 9.sp, maxLines = 1)
    if (tab != "cfg") {
      Row(
        Modifier.fillMaxWidth().let { if (isLand) it else it.weight(1f) },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(if (isLand) Modifier.width(168.dp).height(168.dp).background(Color(0xFF0E1216)).border(1.dp, DkAmbDim) else Modifier.fillMaxWidth().weight(1f).background(Color(0xFF0E1216)).border(1.dp, DkAmbDim)) {
        Canvas(
          Modifier.fillMaxSize().pointerInput(view3d) {
            if (view3d) detectDragGestures { ch, d ->
              ch.consume()
              yaw += d.x * 0.008f
              pitch = (pitch + d.y * 0.007f).coerceIn(0.18f, 1.48f)
            }
          }
        ) {
          val side = min(size.width, size.height) - 16f
          val ox = (size.width - side) * 0.5f; val oy = (size.height - side) * 0.5f
          val k = side / 180f
          for (g in 0..18) {
            val c = if (g == 9) DkAmb.copy(0.35f) else DkBrd.copy(0.45f)
            drawLine(c, Offset(ox + g * 10f * k, oy), Offset(ox + g * 10f * k, oy + side), 1f)
            drawLine(c, Offset(ox, oy + g * 10f * k), Offset(ox + side, oy + g * 10f * k), 1f)
          }
          if (tab == "bed" && segs.isEmpty() && SlicerNav.file.isNotEmpty()) {
            val rad = Math.toRadians(rotDeg.toDouble())
            val ca = kotlin.math.abs(kotlin.math.cos(rad)).toFloat()
            val sa = kotlin.math.abs(kotlin.math.sin(rad)).toFloat()
            val scF = scalePct / 100f
            val bw = (bedSx * ca + bedSy * sa) * scF * k
            val bh = (bedSx * sa + bedSy * ca) * scF * k
            val cxB = ox + side * 0.5f
            val cyB = oy + side * 0.5f
            drawRect(
              DkCyn.copy(0.20f),
              Offset(cxB - bw * 0.5f, cyB - bh * 0.5f),
              androidx.compose.ui.geometry.Size(bw, bh)
            )
            drawRect(
              DkCyn,
              Offset(cxB - bw * 0.5f, cyB - bh * 0.5f),
              androidx.compose.ui.geometry.Size(bw, bh),
              style = androidx.compose.ui.graphics.drawscope.Stroke(1.6f)
            )
          }
          val lim = (segs.size * stepPct).toInt()
          val cy = kotlin.math.cos(yaw)
          val sy = kotlin.math.sin(yaw)
          val cp = kotlin.math.cos(pitch)
          val sp = kotlin.math.sin(pitch)
          segs.take(lim).forEachIndexed { idx, sg ->
            val kd = kinds.getOrNull(idx) ?: "W"
            if (kd == "W" && !showW) return@forEachIndexed
            if (kd == "I" && !showI) return@forEachIndexed
            if (kd == "T" && !showT) return@forEachIndexed
            val z0 = if (view3d && sg.size > 4) sg[4] else 0f
            val a0 = sg[0] - 90f; val b0 = sg[1] - 90f
            val a1 = sg[2] - 90f; val b1 = sg[3] - 90f
            val p0x = ox + side * 0.5f + (a0 * cy - b0 * sy) * k
            val p0y = oy + side * 0.5f + ((a0 * sy + b0 * cy) * sp - z0 * cp) * k
            val p1x = ox + side * 0.5f + (a1 * cy - b1 * sy) * k
            val p1y = oy + side * 0.5f + ((a1 * sy + b1 * cy) * sp - z0 * cp) * k
            val col = when (kinds.getOrNull(idx)) { "S" -> Color(0xFF4ADE80); "O" -> Color(0xFFF87171); "I" -> DkAmb; "W" -> DkCyn; else -> DkMut.copy(0.3f) }
            drawLine(col, Offset(p0x, p0y), Offset(p1x, p1y), if (kinds.getOrNull(idx) == "T") 0.8f else 2f)
          }
          if (segs.isNotEmpty() && totalMm > 0.05f) {
            val targetMm = (totalMm * stepPct).coerceIn(0f, totalMm)
            var hIdx = 0
            while (hIdx < segLens.lastIndex && segLens[hIdx] < targetMm) hIdx++
            val prevMm = if (hIdx == 0) 0f else segLens[hIdx - 1]
            val segMm = (segLens[hIdx] - prevMm).coerceAtLeast(0.01f)
            val frac = ((targetMm - prevMm) / segMm).coerceIn(0f, 1f)
            val hs = segs[hIdx]
            val mx = hs[0] + (hs[2] - hs[0]) * frac
            val my = hs[1] + (hs[3] - hs[1]) * frac
            val hz = if (view3d && hs.size > 4) hs[4] else 0f
            val ha = mx - 90f
            val hb = my - 90f
            val hx = ox + side * 0.5f + (ha * cy - hb * sy) * k
            val hy = oy + side * 0.5f + ((ha * sy + hb * cy) * sp - hz * cp) * k
            val railY = hy - 14.dp.toPx()
            drawLine(Color(0xFF9BA5B0).copy(0.65f), Offset(ox, railY), Offset(ox + side, railY), 4.dp.toPx())
            drawLine(Color(0xFFE2E8F0).copy(0.55f), Offset(ox, railY - 1.dp.toPx()), Offset(ox + side, railY - 1.dp.toPx()), 1.dp.toPx())
            val cw = 18.dp.toPx()
            val ch = 20.dp.toPx()
            drawRect(Color(0xFFD6DCE2), Offset(hx - cw * 0.5f, hy - ch - 3.dp.toPx()), androidx.compose.ui.geometry.Size(cw, ch))
            drawRect(Color(0xFF232931), Offset(hx - cw * 0.34f, hy - ch + 1.dp.toPx()), androidx.compose.ui.geometry.Size(cw * 0.68f, ch * 0.58f))
            drawCircle(DkCyn, 1.8.dp.toPx(), Offset(hx, hy - ch * 0.56f))
            val tip = androidx.compose.ui.graphics.Path().apply {
              moveTo(hx - 3.dp.toPx(), hy - 3.dp.toPx())
              lineTo(hx + 3.dp.toPx(), hy - 3.dp.toPx())
              lineTo(hx, hy)
              close()
            }
            drawPath(tip, DkAmb)
            drawCircle(Color.White, 1.4.dp.toPx(), Offset(hx, hy))
          }
        }
      }
        if (isLand) {
          Column(
            Modifier.weight(1f).height(168.dp)
              .background(Color(0xFF0E1216))
              .border(1.dp, DkBrd).padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Text(info, color = DkAmb, fontFamily = Mono, fontSize = 8.sp, maxLines = 2)
            if (brkTxt.isNotEmpty()) Text(brkTxt, color = DkCyn, fontFamily = Mono, fontSize = 7.sp, maxLines = 2)
            DeckKey(if (view3d) "РЕЖИМ: 3D" else "РЕЖИМ: 2D", Modifier.fillMaxWidth()) {
              view3d = !view3d; loadLayer(curLay)
            }
            DeckKey("ПОДДЕРЖКИ: ${if (supOn) "ВКЛ" else "ВЫКЛ"}", Modifier.fillMaxWidth()) {
              supOn = !supOn
            }
            DeckKey("СДВИГ X:${posX.toInt()} Y:${posY.toInt()}", Modifier.fillMaxWidth()) {
              posX = if (posX < 90f) 90f else if (posX < 120f) 120f else 60f
            }
          }
        }
      }
    }
    if (tab == "layers") {
      Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text("Сл. ${curLay + 1}/$totalLay · Z=${"%.2f".format(layZ)} · СТ/ЗАП/НАВ", color = DkCyn, fontFamily = Mono, fontSize = 8.sp)
        DeckKey(if (playing) "СТОП" else "АНИМ.", border = DkAmbDim, textCol = DkAmb) { playing = !playing }
      }
      Slider(value = curLay.toFloat(), onValueChange = { curLay = it.toInt().coerceIn(0, (totalLay - 1).coerceAtLeast(0)); loadLayer(curLay) },
        valueRange = 0f..(totalLay - 1).coerceAtLeast(1).toFloat(),
        colors = SliderDefaults.colors(thumbColor = DkAmb, activeTrackColor = DkCyn, inactiveTrackColor = DkWell))
      if (brkTxt.isNotEmpty()) Text(brkTxt, color = DkAmb, fontFamily = Mono, fontSize = 7.sp)
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        DeckKey(if (playHead) "ПАУЗА" else "ПУСК", Modifier.weight(1f), if (playHead) DkAmb else DkCyn) { if (segs.isNotEmpty()) playHead = !playHead }
        DeckKey(if (view3d) "3D" else "2D", Modifier.weight(1f)) { playHead = false; view3d = !view3d; loadLayer(curLay) }
        DeckKey("0°", Modifier.weight(0.7f)) { playHead = false; yaw = 0.55f; pitch = 0.68f; stepPct = 1f }
        DeckKey("СТ", Modifier.weight(1f), if (showW) DkCyn else DkBrd) { showW = !showW }
        DeckKey("ЗАП", Modifier.weight(1f), if (showI) DkAmb else DkBrd) { showI = !showI }
        DeckKey("ХОЛ", Modifier.weight(1f), if (showT) DkTxt else DkBrd) { showT = !showT }
      }
      Slider(value = stepPct, onValueChange = { stepPct = it }, valueRange = 0.05f..1f)
    } else if (tab == "bed") {
      Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
        DeckKey("МАСШТАБ $scalePct%", Modifier.weight(1f)) { scalePct = if (scalePct == 100) 75 else if (scalePct == 75) 125 else 100 }
        DeckKey("ПОВОРОТ $rotDeg°", Modifier.weight(1f)) { rotDeg = (rotDeg + 90) % 360 }
      }
    } else {
      Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        DeckKey("СОПЛО: $nozD мм", Modifier.fillMaxWidth()) { nozD = if (nozD < 0.3f) 0.4f else if (nozD < 0.5f) 0.6f else 0.2f }
        DeckKey("СЛОЙ: $layerH мм", Modifier.fillMaxWidth()) { layerH = if (layerH < 0.14f) 0.16f else if (layerH < 0.18f) 0.2f else if (layerH < 0.24f) 0.28f else 0.12f }
        DeckKey("СТЕНКИ: $walls", Modifier.fillMaxWidth()) { walls = (walls % 3) + 1 }
        DeckKey("ЗАПОЛНЕНИЕ: $inf% ($pat)", Modifier.fillMaxWidth()) { inf = if (inf == 20) 40 else if (inf == 40) 100 else if (inf == 100) 0 else 20 }
        DeckKey("ШАБЛОН: ${if (pat == "grid") "СЕТКА ±45°" else "ЛИНИИ"}", Modifier.fillMaxWidth()) { pat = if (pat == "grid") "lines" else "grid" }
        DeckKey("АДГЕЗИЯ: ${brim.uppercase()}", Modifier.fillMaxWidth()) { brim = if (brim == "skirt") "brim" else if (brim == "brim") "none" else "skirt" }
        DeckKey("АДАПТИВНЫЙ СЛОЙ: ${if (adapt) "ВКЛ" else "ВЫКЛ"}", Modifier.fillMaxWidth()) { adapt = !adapt }
                DeckKey("ПОДДЕРЖКИ: ${if (supOn) "ВКЛ" else "ВЫКЛ"}", Modifier.fillMaxWidth()) { supOn = !supOn }
        DeckKey("СДВИГ X:${posX.toInt()} Y:${posY.toInt()}", Modifier.fillMaxWidth()) {
          posX = if (posX < 90f) 90f else if (posX < 120f) 120f else 60f
        }
        DeckKey("ПЛАСТИК: $mat", Modifier.fillMaxWidth()) { mat = if (mat == "PLA") "PETG" else if (mat == "PETG") "TPU" else "PLA" }
      }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
      DeckKey("НАРЕЗАТЬ", Modifier.weight(1f), DkCyn, DkCyn) { runSlice() }
      DeckKey("НА ПРИНТЕР", Modifier.weight(1f), DkAmb, DkAmb) {
        val target = gcode.ifEmpty { SlicerNav.file }
        sc.launch(Dispatchers.IO) {
          val r = NativeApi.post("/api/printer/send", JSONObject().put("file", target), 20000)
          withContext(Dispatchers.Main) { info = r?.optString("msg").orEmpty().ifEmpty { "ОТПРАВЛЕНО" }.take(34) }
        }
      }
    }
  }
}
