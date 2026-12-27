package local.aideck.compose

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Composable
private fun RemoteImgTile(fileName: String) {
  var bmp by remember(fileName) { mutableStateOf<Bitmap?>(null) }
  LaunchedEffect(fileName) {
    bmp = withContext(Dispatchers.IO) {
      runCatching {
        val enc = URLEncoder.encode(fileName, "UTF-8")
        val u = URL("http://" + "127.0.0.1:8090" + "/files/$enc")
        val c = (u.openConnection() as HttpURLConnection).apply {
          connectTimeout = 4000
          readTimeout = 8000
        }
        val b = c.inputStream.use { it.readBytes() }
        c.disconnect()
        BitmapFactory.decodeByteArray(b, 0, b.size)
      }.getOrNull()
    }
  }
  val im = bmp
  if (im != null) {
    Image(
      bitmap = im.asImageBitmap(),
      contentDescription = fileName,
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .fillMaxWidth()
        .height(110.dp)
        .background(Color(0xFF0A0C0D))
    )
  } else {
    Box(
      Modifier
        .fillMaxWidth()
        .height(110.dp)
        .background(Color(0xFF0A0C0D))
        .border(1.dp, DkBrd)
    )
  }
}

@Composable
fun SdGalleryBlock(d: DeckState) {
  val fPrefs = LocalContext.current.getSharedPreferences("sd_folders", 0)
  var selFolder by remember { mutableStateOf("all") }
  var customFolders by remember { mutableStateOf((fPrefs.getString("list", "") ?: "").split("|").filter { it.isNotBlank() }) }
  val imgFiles = d.files.filter {
    val lo = it.lowercase()
    lo.endsWith(".png") || lo.endsWith(".jpg") || lo.endsWith(".jpeg") || lo.endsWith(".webp")
  }
  val fCounts = mapOf(
    "all" to imgFiles.size,
    "avatar" to imgFiles.count { it.lowercase().contains("av") },
    "chat" to imgFiles.count { it.lowercase().contains("chat") },
    "ref" to imgFiles.count { it.lowercase().contains("ref") }
  )
  SdFoldersGrid(fCounts, customFolders, selFolder, { selFolder = it; cat = it.removePrefix("c:") }) { nm ->
    val nx = (customFolders + nm).distinct()
    customFolders = nx
    fPrefs.edit().putString("list", nx.joinToString("|")).apply()
    selFolder = "c:$nm"
  }

  SdQueueBanner()

  val ctx = LocalContext.current
  var open by remember { mutableStateOf(false) }
  var cat by remember { mutableStateOf("all") }
  var askFolder by remember { mutableStateOf(false) }
  var newFolder by remember { mutableStateOf("") }

  DeckKey(
    "БАТЧ ПО СТРОКАМ",
    Modifier.fillMaxWidth(),
    DkAmbDim,
    DkAmb
  ) {
    val lines = d.prompt.lineSequence()
      .map { it.trim() }
      .filter { it.isNotEmpty() }
      .toList()
    if (lines.isEmpty()) {
      d.st = "БАТЧ: ПУСТОЙ ПРОМПТ"
    } else {
      d.sc.launch(Dispatchers.IO) {
        lines.forEachIndexed { idx, line ->
          val j = JSONObject()
            .put("prompt", line)
            .put("name", "batch_${idx + 1}")
            .put("size", "512")
            .put("steps", "4")
            .put("cfg", "1.5")
          NativeApi.post("/api/draw", j, 8000)
        }
        withContext(Dispatchers.Main) {
          d.st = "БАТЧ: ${lines.size} ШТ."
        }
      }
    }
  }

  val toggleLabel = if (open) "СКРЫТЬ КАРТИНКИ" else "ПОКАЗАТЬ КАРТИНКИ"
  DeckKey(toggleLabel, Modifier.fillMaxWidth(), DkAmbDim, DkAmb) {
    open = !open
    if (open) {
      d.sc.launch(Dispatchers.IO) {
        val r = NativeApi.get("/api/files", 4000)
        val a = r?.optJSONArray("files")
        val ls = if (a == null) emptyList()
        else (0 until a.length()).map { a.getString(it) }
        withContext(Dispatchers.Main) {
          if (ls.isNotEmpty()) d.files = ls
        }
      }
    }
  }

  if (askFolder) {
    AlertDialog(
      onDismissRequest = { askFolder = false },
      title = { Text("Название папки:", fontSize = 12.sp) },
      text = {
        OutlinedTextField(
          newFolder,
          { newFolder = it },
          singleLine = true,
          textStyle = deckFieldStyle(),
          colors = deckFieldColors()
        )
      },
      confirmButton = {
        DeckKey("OK", border = DkAmb, textCol = DkAmb) {
          val nm = newFolder.trim()
          if (nm.isNotEmpty() && nm !in customFolders) {
            customFolders = customFolders + nm
            cat = nm
          }
          newFolder = ""
          askFolder = false
        }
      },
      dismissButton = {
        DeckKey("ОТМЕНА", border = DkBrd) { askFolder = false }
      }
    )
  }

  if (!open) return

  val imgs = d.files.filter {
    it.endsWith(".png", true) || it.endsWith(".jpg", true) || it.endsWith(".webp", true)
  }
  val filtered = imgs.filter { fn ->
    val l = fn.lowercase()
    when (cat) {
      "all" -> true
      "avatar" -> "avatar" in l || "_av" in l
      "chat" -> l.startsWith("chat_")
      "ref" -> "ref" in l
      else -> cat.lowercase() in l
    }
  }

  Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
    listOf(
      "all" to "ВСЕ",
      "avatar" to "АВАТАРЫ",
      "chat" to "ИЗ ЧАТА",
      "ref" to "РЕФЫ"
    ).forEach { (k, lbl) ->
      DeckKey(
        lbl,
        Modifier.weight(1f),
        if (cat == k) DkAmb else DkBrd
      ) { cat = k }
    }
  }
  Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
    customFolders.forEach { f ->
      DeckKey(
        f.uppercase(),
        Modifier.weight(1f),
        if (cat == f) DkAmb else DkBrd
      ) { cat = f }
    }
    DeckKey("+ ПАПКА", Modifier.weight(1f), DkCyn, DkCyn) {
      askFolder = true
    }
  }

  filtered.take(16).chunked(2).forEach { pair ->
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
      pair.forEach { fn ->
        var selFolder by remember { mutableStateOf("all") }
  Column(
          Modifier
            .weight(1f)
            .border(1.dp, DkBrd)
            .padding(4.dp),
          verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
          Text(fn, color = DkMut, fontFamily = Mono, fontSize = 8.sp, maxLines = 1)
          RemoteImgTile(fn)
          Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(3.dp)) {
            DeckKey("В АВАТАР", Modifier.weight(1f), DkCyn, DkCyn) {
              d.sc.launch(Dispatchers.IO) {
                NativeApi.post("/api/avatar/set", JSONObject().put("name", fn), 4000)
                d.loadAvatar()
              }
            }
            DeckKey("СКАЧ.", Modifier.weight(1f), DkBrd) {
              runCatching {
                val enc = URLEncoder.encode(fn, "UTF-8")
                val u = Uri.parse("http://" + "127.0.0.1:8090" + "/files/$enc?dl=1")
                ctx.startActivity(Intent(Intent.ACTION_VIEW, u))
              }
            }
          }
          DeckKey("УДАЛИТЬ", Modifier.fillMaxWidth(), Color(0xFF9E3A2A), Color(0xFFE05A47)) {
            d.sc.launch(Dispatchers.IO) {
              val enc = URLEncoder.encode(fn, "UTF-8")
              NativeApi.post("/api/sys/rm?cat=ai-out&name=$enc", JSONObject(), 4000)
              val r = NativeApi.get("/api/files", 4000)
              val a = r?.optJSONArray("files")
              val ls = if (a == null) emptyList()
              else (0 until a.length()).map { a.getString(it) }
              withContext(Dispatchers.Main) { d.files = ls }
            }
          }
        }
      }
      if (pair.size == 1) Spacer(Modifier.weight(1f))
    }
  }
}

private data class SdCurJob(
  val file: String,
  val stage: String,
  val sec: Int,
  val est: Int,
  val pending: Int,
  val doneCount: Int
)

@Composable
private fun SdQueueBanner(onDoneChange: () -> Unit = {}) {
  val sc = rememberCoroutineScope()
  var job by remember { mutableStateOf<SdCurJob?>(null) }
  var prevFile by remember { mutableStateOf<String?>(null) }
  var prevDone by remember { mutableStateOf(-1) }

  LaunchedEffect(Unit) {
    while (true) {
      val st = withContext(Dispatchers.IO) {
        NativeApi.get("/api/status", 2500)
      }
      val q = st?.optJSONObject("q")
      val cur = q?.optJSONObject("cur")
      val pend = q?.optJSONArray("pending")?.length() ?: 0
      val doneCnt = q?.optJSONArray("done")?.length() ?: 0
      val parsed = if (cur != null) {
        SdCurJob(
          file = cur.optString("file", "render.png"),
          stage = cur.optString("stage", "Генерация"),
          sec = cur.optInt("sec", 0),
          est = cur.optInt("est", 30).coerceAtLeast(1),
          pending = pend,
          doneCount = doneCnt
        )
      } else null

      if ((prevFile != null && parsed == null) || (prevDone >= 0 && doneCnt != prevDone)) {
        onDoneChange()
      }
      prevFile = parsed?.file
      prevDone = doneCnt
      job = parsed
      kotlinx.coroutines.delay(if (parsed != null || pend > 0) 1200L else 2500L)
    }
  }

  val cur = job ?: return
  val frac = (cur.sec.toFloat() / cur.est.toFloat()).coerceIn(0.04f, 0.97f)
  val left = cur.est - cur.sec
  val timeText = if (left >= 0) {
    "прошло ${cur.sec} с · осталось ~$left с"
  } else {
    "прошло ${cur.sec} с · финализация +${-left} с"
  }

  Column(
    Modifier
      .fillMaxWidth()
      .background(Color(0xFF14181B))
      .border(1.dp, DkAmb)
      .padding(8.dp),
    verticalArrangement = Arrangement.spacedBy(5.dp)
  ) {
    Row(
      Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text(
        "SD: ${cur.stage.uppercase()}",
        color = DkAmb,
        fontSize = 11.sp
      )
      Text(
        if (cur.pending > 0) "В ОЧЕРЕДИ: ${cur.pending}" else "АКТИВНО",
        color = Color(0xFF38D9C0),
        fontSize = 10.sp
      )
    }
    Text(
      "${cur.file} · $timeText",
      color = DkTxt,
      fontSize = 10.sp
    )
    Box(
      Modifier
        .fillMaxWidth()
        .height(6.dp)
        .background(Color(0xFF090B0C))
        .border(1.dp, DkAmbDim)
    ) {
      Box(
        Modifier
          .fillMaxHeight()
          .fillMaxWidth(frac)
          .background(DkAmb)
      )
    }
    DeckKey(
      "СТОП ЗАДАЧУ",
      Modifier.fillMaxWidth(),
      border = DkAmbDim,
      textCol = DkAmb
    ) {
      sc.launch(Dispatchers.IO) {
        NativeApi.post("/api/job/stop", JSONObject(), 4000)
      }
    }
  }
}

