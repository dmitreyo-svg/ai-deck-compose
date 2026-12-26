package local.aideck.compose
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.*
import java.net.*
import java.nio.*
import kotlin.math.*
import kotlinx.coroutines.*
import org.json.JSONObject
private class StlMesh(val tris: FloatArray, val radius: Float, val sx: Float, val sy: Float, val sz: Float)
private fun parseStlBytes(b: ByteArray): StlMesh? {
  if (b.size < 15) return null
  val raw = ArrayList<Float>()
  val bin = b.size >= 84 && 84L + ByteBuffer.wrap(b, 80, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() * 50L == b.size.toLong()
  if (bin) {
    val bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
    for (i in 0 until bb.getInt(80).coerceAtMost(25000)) {
      for (v in 0 until 9) raw.add(bb.getFloat(84 + i * 50 + 12 + v * 4))
    }
  } else {
    val num = "([-+]?\\d*\\.?\\d+(?:[eE][-+]?\\d+)?)"
    for (m in Regex("vertex\\s+$num\\s+$num\\s+$num").findAll(b.toString(Charsets.UTF_8))) {
      for (g in 1..3) raw.add(m.groupValues[g].toFloat())
    }
  }
  val n = raw.size / 9; if (n <= 0) return null
  val mn = FloatArray(3) { Float.POSITIVE_INFINITY }
  val mx = FloatArray(3) { Float.NEGATIVE_INFINITY }
  for (i in 0 until n * 3) for (k in 0..2) {
    val v = raw[i * 3 + k]; if (v < mn[k]) mn[k] = v; if (v > mx[k]) mx[k] = v
  }
  val out = FloatArray(n * 9); var mr = 1e-3f
  for (i in 0 until n * 3) {
    for (k in 0..2) out[i * 3 + k] = raw[i * 3 + k] - (mn[k] + mx[k]) * 0.5f
    val r = sqrt(out[i * 3].pow(2) + out[i * 3 + 1].pow(2) + out[i * 3 + 2].pow(2))
    if (r > mr) mr = r
  }
  return StlMesh(out, mr, mx[0] - mn[0], mx[1] - mn[1], mx[2] - mn[2])
}
@Composable
fun StlViewer3d(fileName: String, onStatus: (String) -> Unit = {}) {
  val sc = rememberCoroutineScope()
  var mesh by remember { mutableStateOf<StlMesh?>(null) }
  var yaw by remember { mutableFloatStateOf(38f) }
  var pitch by remember { mutableFloatStateOf(28f) }
  var zoom by remember { mutableFloatStateOf(1f) }
  var mode by remember { mutableStateOf("ref") }
  var fil by remember { mutableIntStateOf(0) }
  var layerH by remember { mutableFloatStateOf(0.2f) }
  var infPct by remember { mutableIntStateOf(20) }
  val fils = listOf("СЕРЫЙ" to Color(0xFF9AA4AE), "ЯНТАРЬ" to Color(0xFFD99A26), "БИРЮЗА" to Color(0xFF2FA396), "БЕЛЫЙ" to Color(0xFFE4E7EB))
  LaunchedEffect(fileName) {
    mesh = if (fileName.isBlank()) null else withContext(Dispatchers.IO) {
      runCatching {
        val u = URL("${NativeApi.BASE}/files/${URLEncoder.encode(fileName, "UTF-8")}?t=${System.currentTimeMillis()}")
        (u.openConnection() as HttpURLConnection).run { inputStream.use { parseStlBytes(it.readBytes()) }.also { disconnect() } }
      }.getOrNull()
    }
  }
  Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
    Text(mesh?.let { "STL: ${it.tris.size / 9} тр. · ${it.sx.toInt()}×${it.sy.toInt()}×${it.sz.toInt()} мм" } ?: "STL: 0 тр.", color = DkCyn, fontFamily = Mono, fontSize = 9.sp)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(4.dp)) {
      listOf("wire" to "КАРКАС", "ref" to "РЕФЕРЕНС", "pla" to "ПЛАСТИК", "xray" to "РЕНТГЕН").forEach { (id, cap) ->
        DeckKey(cap, border = if (mode == id) DkAmb else DkAmbDim, textCol = if (mode == id) DkAmb else DkTxt) { mode = id }
      }
    }
    if (mode == "pla") Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(4.dp)) {
      fils.forEachIndexed { i, (cap, c) -> DeckKey(cap, border = if (fil == i) c else DkBrd, textCol = if (fil == i) c else DkMut) { fil = i } }
    }
    Box(Modifier.fillMaxWidth().height(230.dp).background(Color(0xFF0A0C0E)).border(1.dp, DkAmbDim).pointerInput(Unit) {
      detectTransformGestures { _, pan, gz, _ ->
        yaw = (yaw + pan.x * 0.55f) % 360f
        pitch = (pitch - pan.y * 0.55f).coerceIn(-179f, 179f)
        zoom = (zoom * gz).coerceIn(0.35f, 4.5f)
      }
    }) {
      Canvas(Modifier.fillMaxSize()) {
        val cx = size.width * 0.5f; val cy = size.height * 0.5f
        val yr = yaw * (PI.toFloat() / 180f); val pr = pitch * (PI.toFloat() / 180f)
        fun rot(x: Float, y: Float, z: Float): Triple<Float, Float, Float> {
          val x1 = x * cos(yr) - y * sin(yr); val y1 = x * sin(yr) + y * cos(yr)
          return Triple(x1, y1 * cos(pr) - z * sin(pr), y1 * sin(pr) + z * cos(pr))
        }
        val m = mesh
        if (m != null) {
          val s = (min(size.width, size.height) * 0.39f * zoom) / m.radius
          val n = m.tris.size / 9; val dp = FloatArray(n); val ord = Array(n) { it }
          val px = FloatArray(n * 3); val py = FloatArray(n * 3); val sh = FloatArray(n)
          for (i in 0 until n) {
            val b = i * 9
            val a = rot(m.tris[b], m.tris[b + 1], m.tris[b + 2])
            val b1 = rot(m.tris[b + 3], m.tris[b + 4], m.tris[b + 5])
            val c = rot(m.tris[b + 6], m.tris[b + 7], m.tris[b + 8])
            px[i * 3] = cx + a.first * s; py[i * 3] = cy - a.third * s
            px[i * 3 + 1] = cx + b1.first * s; py[i * 3 + 1] = cy - b1.third * s
            px[i * 3 + 2] = cx + c.first * s; py[i * 3 + 2] = cy - c.third * s
            dp[i] = (a.second + b1.second + c.second) / 3f
            val ux = b1.first - a.first; val uy = b1.second - a.second; val uz = b1.third - a.third
            val vx = c.first - a.first; val vy = c.second - a.second; val vz = c.third - a.third
            val nx = uy * vz - uz * vy; val ny = uz * vx - ux * vz; val nz = ux * vy - uy * vx
            val ln = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-6f)
            val mz = (m.tris[b + 2] + m.tris[b + 5] + m.tris[b + 8]) / 3f
            val base = 0.30f + 0.70f * abs((nx * 0.36f - ny * 0.56f + nz * 0.74f) / ln)
            sh[i] = if (mode == "pla") (base * (0.94f + 0.06f * sin(mz * 5.2f))).coerceIn(0.22f, 1f) else base
          }
          ord.sortByDescending { dp[it] }
          val bc = if (mode == "pla") fils[fil].second else Color(0xFF2A9D8F)
          val pth = Path()
          for (i in ord) {
            pth.reset(); pth.moveTo(px[i * 3], py[i * 3]); pth.lineTo(px[i * 3 + 1], py[i * 3 + 1]); pth.lineTo(px[i * 3 + 2], py[i * 3 + 2]); pth.close()
            if (mode == "wire") drawPath(pth, DkCyn.copy(0.8f), style = Stroke(0.9f)) else {
              drawPath(pth, Color(bc.red * sh[i], bc.green * sh[i], bc.blue * sh[i], if (mode == "xray") 0.24f else 1f))
              if (mode == "ref" || mode == "xray") drawPath(pth, (if (mode == "xray") DkCyn else Color(0xFF194E4A)).copy(0.5f), style = Stroke(0.7f))
            }
          }
        }
        val ox = 26.dp.toPx(); val oy = size.height - 22.dp.toPx(); val al = 15.dp.toPx()
        listOf(Triple(1f, 0f, 0f) to Color(0xFFF87171), Triple(0f, 1f, 0f) to Color(0xFF4ADE80), Triple(0f, 0f, 1f) to Color(0xFF60A5FA)).forEach { (v, col) ->
          val r = rot(v.first, v.second, v.third)
          drawLine(col, Offset(ox, oy), Offset(ox + r.first * al, oy - r.third * al), 2.dp.toPx())
        }
      }
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(4.dp)) {
      DeckKey("ZOOM +") { zoom = (zoom * 1.25f).coerceAtMost(4.5f) }
      DeckKey("ZOOM -") { zoom = (zoom / 1.25f).coerceAtLeast(0.35f) }
      DeckKey("TOP") { yaw = 0f; pitch = 90f }
      DeckKey("СНИЗУ") { yaw = 0f; pitch = -90f }
      DeckKey("FRONT") { yaw = 0f; pitch = 0f }
      DeckKey("ISO") { yaw = 38f; pitch = 28f; zoom = 1f }
      DeckKey("H:$layerH", border = DkBrd) {
        layerH = if (layerH < 0.15f) 0.2f else if (layerH < 0.25f) 0.28f else 0.12f
      }
      DeckKey("INF:$infPct%", border = DkBrd) {
        infPct = if (infPct == 20) 40 else if (infPct == 40) 100 else 20
      }
      DeckKey("СЛАЙС", border = DkCyn, textCol = DkCyn) {
        onStatus("СЛАЙСИНГ...")
        sc.launch(Dispatchers.IO) {
          val j = JSONObject().put("file", fileName).put("layer", layerH.toDouble()).put("infill", infPct)
          val r = NativeApi.post("/api/slicer/run", j, 30000)
          val fn = r?.optString("file").orEmpty()
          val ly = r?.optInt("layers") ?: 0
          val mn = r?.optInt("est_min") ?: 0
          val er = r?.optString("error").orEmpty()
          withContext(Dispatchers.Main) {
            onStatus(if (fn.isNotEmpty()) "GCODE: $ly сл. · ~${mn}м" else "SLICE ERR: ${er.take(16)}")
          }
        }
      }
      DeckKey("СЛАЙСЕР ↗", border = DkCyn, textCol = DkCyn) { SlicerNav.file = fileName; SlicerNav.open = true }
      DeckKey("НА ПРИНТЕР", border = DkAmb, textCol = DkAmb) {
        onStatus("ОТПРАВКА...")
        sc.launch(Dispatchers.IO) {
          val r = NativeApi.post("/api/printer/send", JSONObject().put("file", fileName), 20000)
          val msg = r?.optString("msg").orEmpty().ifEmpty { r?.optString("error").orEmpty() }
          withContext(Dispatchers.Main) { onStatus(if (msg.isNotEmpty()) msg.take(28) else "ПРИНТЕР: НЕТ ОТВЕТА") }
        }
      }
    }
  }
}
