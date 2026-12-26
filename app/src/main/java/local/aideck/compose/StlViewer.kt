package local.aideck.compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun parseStlTris(raw: ByteArray): FloatArray {
  if (raw.size >= 84) {
    val cnt = ByteBuffer.wrap(raw, 80, 4)
      .order(ByteOrder.LITTLE_ENDIAN).int
    if (cnt > 0 && raw.size >= 84L + cnt.toLong() * 50L) {
      val out = FloatArray(cnt * 9)
      val bb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
      var o = 0
      for (i in 0 until cnt) {
        val base = 84 + i * 50 + 12
        for (k in 0 until 9) out[o++] = bb.getFloat(base + k * 4)
      }
      return out
    }
  }
  val txt = raw.toString(Charsets.UTF_8)
  val vals = ArrayList<Float>(1024)
  for (ln in txt.lineSequence()) {
    val t = ln.trim()
    if (t.startsWith("vertex ")) {
      val p = t.split(Regex("\\s+"))
      if (p.size >= 4) {
        vals.add(p[1].toFloatOrNull() ?: 0f)
        vals.add(p[2].toFloatOrNull() ?: 0f)
        vals.add(p[3].toFloatOrNull() ?: 0f)
      }
    }
  }
  val n = (vals.size / 9) * 9
  return FloatArray(n) { vals[it] }
}

@Composable
fun StlViewer3d(fileName: String, onStatus: (String) -> Unit) {
  var tris by remember { mutableStateOf(FloatArray(0)) }
  var yaw by remember { mutableFloatStateOf(0.65f) }
  var pitch by remember { mutableFloatStateOf(0.55f) }
  var zoom by remember { mutableFloatStateOf(1.0f) }
  var zShift by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(fileName) {
    if (fileName.isBlank()) return@LaunchedEffect
    val loaded = withContext(Dispatchers.IO) {
      runCatching {
        val enc = URLEncoder.encode(fileName, "UTF-8")
        val u = URL("http://" + "127.0.0.1:8090" + "/files/$enc")
        val c = (u.openConnection() as HttpURLConnection).apply {
          connectTimeout = 4000
          readTimeout = 8000
        }
        val b = c.inputStream.use { it.readBytes() }
        c.disconnect()
        parseStlTris(b)
      }.getOrElse { FloatArray(0) }
    }
    tris = loaded
    zShift = 0f
  }

  val triCount = tris.size / 9
  Text(
    "Треугольников STL: $triCount",
    color = DkCyn,
    fontFamily = Mono,
    fontSize = 9.sp
  )
  Canvas(
    Modifier
      .fillMaxWidth()
      .height(190.dp)
      .background(Color(0xFF0A0C0D))
      .border(1.dp, DkBrd)
      .pointerInput(Unit) {
        detectDragGestures { change, drag ->
          change.consume()
          yaw += drag.x * 0.012f
          pitch = (pitch + drag.y * 0.012f).coerceIn(-1.55f, 1.55f)
        }
      }
  ) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val cyw = cos(yaw); val syw = sin(yaw)
    val cph = cos(pitch); val sph = sin(pitch)

    if (triCount > 0) {
      var minX = Float.POSITIVE_INFINITY; var maxX = Float.NEGATIVE_INFINITY
      var minY = Float.POSITIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY
      var minZ = Float.POSITIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY
      var i = 0
      while (i < tris.size) {
        val x = tris[i]; val y = tris[i + 1]; val z = tris[i + 2] + zShift
        if (x < minX) minX = x; if (x > maxX) maxX = x
        if (y < minY) minY = y; if (y > maxY) maxY = y
        if (z < minZ) minZ = z; if (z > maxZ) maxZ = z
        i += 3
      }
      val mx = (minX + maxX) * 0.5f
      val my = (minY + maxY) * 0.5f
      val mz = (minZ + maxZ) * 0.5f
      val span = max(1e-3f, max(maxX - minX, max(maxY - minY, maxZ - minZ)))
      val sc = (min(size.width, size.height) * 0.68f / span) * zoom
      val step = max(1, triCount / 600)
      val path = Path()
      var t = 0
      while (t < triCount) {
        val b = t * 9
        for (v in 0 until 3) {
          val x = tris[b + v * 3] - mx
          val y = tris[b + v * 3 + 1] - my
          val z = tris[b + v * 3 + 2] + zShift - mz
          val rx = x * cyw - y * syw
          val ry = x * syw + y * cyw
          val py = ry * cph - z * sph
          val sx = cx + rx * sc
          val sy = cy - py * sc
          if (v == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
        }
        path.close()
        t += step
      }
      drawPath(path, Color(0x5522B8A6))
      drawPath(path, DkCyn, style = Stroke(width = 0.8f))
    }

    val ox = 28f; val oy = size.height - 22f; val al = 18f
    drawLine(Color(0xFFE05A47), Offset(ox, oy), Offset(ox + al * cyw, oy - al * syw * cph), 2f)
    drawLine(Color(0xFF4CD964), Offset(ox, oy), Offset(ox - al * syw, oy - al * cyw * cph), 2f)
    drawLine(Color(0xFF4DA6FF), Offset(ox, oy), Offset(ox, oy - al * sph), 2f)
  }
  Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
    DeckKey("ZOOM +", Modifier.weight(1f), DkBrd) { zoom = (zoom * 1.25f).coerceAtMost(5f) }
    DeckKey("ZOOM -", Modifier.weight(1f), DkBrd) { zoom = (zoom / 1.25f).coerceAtLeast(0.25f) }
    DeckKey("СБРОС ВИДА", Modifier.weight(1f), DkBrd) {
      yaw = 0.65f; pitch = 0.55f; zoom = 1.0f
    }
    DeckKey("НА СТОЛ (z=0)", Modifier.weight(1f), DkBrd) {
      if (triCount > 0) {
        var mz = Float.POSITIVE_INFINITY
        var i = 2
        while (i < tris.size) {
          if (tris[i] < mz) mz = tris[i]
          i += 3
        }
        zShift = -mz
        onStatus("НА СТОЛЕ z=0")
      }
    }
    DeckKey("ЗАЗОР +0.15", Modifier.weight(1f), DkAmbDim, DkAmb) {
      zShift += 0.15f
      onStatus("ЗАЗОР +0.15")
    }
  }
  Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
    DeckKey("TOP", Modifier.weight(1f), DkBrd) { yaw = 0f; pitch = 0f }
    DeckKey("FRONT", Modifier.weight(1f), DkBrd) { yaw = 0f; pitch = 1.55f }
    DeckKey("ISO", Modifier.weight(1f), DkBrd) { yaw = 0.65f; pitch = 0.55f }
  }
}
