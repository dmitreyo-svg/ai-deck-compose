package local.aideck.compose
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import org.json.JSONObject

@Composable
fun Section03(d: DeckState) {
  val h = "[03 // 3D-BOB] · 3D МОДЕЛИ .PIPE -> STL"
  DeckSection(h, d.bg("03"), "03" in d.folded, {
    d.tog("03")
  }) {
    var d1 by remember { mutableStateOf("20") }
    var d2 by remember { mutableStateOf("10") }
    var d3 by remember { mutableStateOf("15") }
    var nm by remember { mutableStateOf("part") }
    var fmt by remember { mutableStateOf("stl") }
    var ren by remember { mutableStateOf(false) }
    var pipes by remember {
      mutableStateOf(listOf<String>())
    }
    var pOp by remember { mutableStateOf(false) }
    val loadPipes = {
      d.sc.launch(Dispatchers.IO) {
        val r = NativeApi.get("/api/pipes", 3000)
        val a = r?.optJSONArray("pipes")
          ?: r?.optJSONArray("items")
        val ls = if (a == null) emptyList()
        else (0 until a.length()).map {
          a.getString(it)
        }
        withContext(Dispatchers.Main) { pipes = ls }
      }
    }
    LaunchedEffect("03" in d.folded) {
      if ("03" !in d.folded) loadPipes()
    }
    var eng by remember { mutableStateOf("bob") }
    var tol by remember { mutableStateOf("") }
    val buildBob = { code: String, fix: Boolean ->
      d.bobCode = code
      d.sc.launch(Dispatchers.IO) {
        val j = JSONObject()
          .put("name", nm).put("fmt", fmt)
          .put("code", code).put("render", ren)
          .put("fix", fix).put("engine", eng).apply { if (tol.isNotEmpty()) put("tol", tol) }
        val r = NativeApi.post("/api/bob", j, 180000)
        val o = r?.optString("out").orEmpty()
        val nc = r?.optString("code").orEmpty()
        val nf = r?.optString("file").orEmpty()
        val er = r?.optString("error").orEmpty()
        withContext(Dispatchers.Main) {
          if (nc.isNotEmpty()) d.bobCode = nc
          val head = if (nf.isNotEmpty()) "FILE: $nf\n" else ""
          d.bobOut = (head + o.ifEmpty { er }).trim()
          d.st = if (nf.isNotEmpty()) "STL: $nf" else if (er.isNotEmpty()) "BOB ERR" else "BOB OK"
        }
      }
    }
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(4.dp),
      Alignment.CenterVertically
    ) {
      OutlinedTextField(d1, { d1 = it }, Modifier.weight(1f),
        singleLine = true, textStyle = deckFieldStyle(), colors = deckFieldColors())
      OutlinedTextField(d2, { d2 = it }, Modifier.weight(1f),
        singleLine = true, textStyle = deckFieldStyle(), colors = deckFieldColors())
      OutlinedTextField(d3, { d3 = it }, Modifier.weight(1f),
        singleLine = true, textStyle = deckFieldStyle(), colors = deckFieldColors())
      DeckKey("СОБРАТЬ STL", Modifier.weight(1.3f),
        DkCyn, DkCyn) {
        buildBob("pipe($d1, $d2, $d3)", false)
      }
    }
    val od = d1.toDoubleOrNull() ?: 0.0
    val id = d2.toDoubleOrNull() ?: 0.0
    val hh = d3.toDoubleOrNull() ?: 0.0
    val cm3 = if (od > id && hh > 0.0) {
      kotlin.math.PI * ((od * od - id * id) / 4.0) * hh / 1000.0
    } else 0.0
    val pla = cm3 * 1.24
    Text(
      "pipe($d1, $d2, $d3): %.2f см³ · ~%.1f г PLA (100%%) · $fmt".format(cm3, pla),
      color = DkMut, fontFamily = Mono,
      fontSize = 8.sp
    )
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(6.dp)
    ) {
      OutlinedTextField(nm, { nm = it }, Modifier.weight(1f),
        singleLine = true, textStyle = deckFieldStyle(), colors = deckFieldColors())
      DeckKey(fmt, Modifier.weight(1f), DkBrd) {
        fmt = when (fmt) {
          "stl" -> "glb"
          "glb" -> "obj"
          else -> "stl"
        }
      }
    }
    val rl = if (ren) "☑ Превью (--render)"
    else "☐ Превью (--render)"
    DeckKey(rl, border = if (ren) DkAmb else DkBrd) {
      ren = !ren
    }
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(6.dp)
    ) {
      Box(Modifier.weight(1f)) {
        DeckKey("ШАБЛОНЫ .PIPE (${pipes.size})",
          Modifier.fillMaxWidth(), DkBrd) {
          if (pipes.isEmpty()) loadPipes()
          pOp = true
        }
        DropdownMenu(pOp, { pOp = false }) {
          pipes.forEach { fn ->
            DropdownMenuItem(
              text = { Text(fn, fontSize = 10.sp) },
              onClick = {
                pOp = false
                nm = fn.removeSuffix(".pipe")
                d.sc.launch(Dispatchers.IO) {
                  val e = java.net.URLEncoder
                    .encode(fn, "UTF-8")
                  val u = "/api/pipe?name=$e"
                  val r = NativeApi.get(u, 4000)
                  val c = r?.optString("code")
                    .orEmpty()
                  withContext(Dispatchers.Main) {
                    if (c.isNotEmpty()) d.bobCode = c
                  }
                }
              }
            )
          }
        }
      }
      DeckKey("ОБНОВИТЬ", border = DkAmbDim,
        textCol = DkAmb) { loadPipes() }
    }
    DeckKey(
      "СОХРАНИТЬ .PIPE", Modifier.fillMaxWidth(),
      DkAmbDim, DkAmb
    ) {
      d.sc.launch(Dispatchers.IO) {
        val j = JSONObject()
          .put("name", nm).put("code", d.bobCode)
        NativeApi.post("/api/pipe/save", j, 4000)
      }
    }
    OutlinedTextField(
      d.bobCode, { d.bobCode = it },
      Modifier.fillMaxWidth().height(76.dp),
      textStyle = deckFieldStyle(),
      colors = deckFieldColors(),
      label = { Text(if (eng == "openscad") "Код .scad (OpenSCAD)" else "Код .pipe ($eng)", fontSize = 10.sp) }
    )
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(6.dp)
    ) {
      listOf("" to "TOL 0", "0.15" to "TOL +0.15", "0.25" to "TOL +0.25").forEach { (v, cap) ->
        val act = tol == v
        DeckKey(
          cap,
          Modifier.weight(1f),
          if (act) DkAmb else DkAmbDim,
          if (act) DkAmb else DkTxt
        ) { tol = v }
      }
    }
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(6.dp)
    ) {
      listOf("bob" to "BOB", "sculta" to "SCULTA", "openscad" to "OPENSCAD").forEach { (id, cap) ->
        val act = eng == id
        DeckKey(
          cap,
          Modifier.weight(1f),
          if (act) DkAmb else DkAmbDim,
          if (act) DkAmb else DkTxt
        ) { eng = id }
      }
    }
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(6.dp)
    ) {
      DeckKey("СОБРАТЬ", Modifier.weight(1f),
        DkAmbDim, DkAmb) { buildBob(d.bobCode, false) }
      DeckKey("СОБРАТЬ И ПОЧИНИТЬ",
        Modifier.weight(1f), DkAmbDim, DkAmb) {
        buildBob(d.bobCode, true)
      }
    }
    if (d.bobOut.isNotEmpty()) {
      Text(d.bobOut, color = DkCyn, fontSize = 9.sp)
    }
    val curStl = if (d.bobOut.startsWith("FILE: ")) {
      d.bobOut.lineSequence().first().removePrefix("FILE: ").trim()
    } else "$nm.stl"
    StlViewer3d(curStl) { d.st = it }
  }
}

@Composable
fun Section04(d: DeckState) {
  val h = "[04 // IMG-SD] · ГЕНЕРАЦИЯ КАРТИНОК"
  DeckSection(h, d.bg("04"), "04" in d.folded, {
    d.tog("04")
  }) {
    var str by remember { mutableFloatStateOf(0.65f) }
    var sz by remember { mutableStateOf("512") }
    var stp by remember { mutableStateOf("6") }
    var cfg by remember { mutableStateOf("1.5") }
    var dNm by remember { mutableStateOf("") }
    var l1 by remember { mutableStateOf(false) }
    var w1 by remember { mutableFloatStateOf(0.7f) }
    var l2 by remember { mutableStateOf(true) }
    var w2 by remember { mutableFloatStateOf(1.0f) }
    val saveLoras = {
      d.sc.launch(Dispatchers.IO) {
        val arr = org.json.JSONArray()
        arr.put(
          JSONObject()
            .put("name", "add_detail.safetensors")
            .put("enabled", l1)
            .put("weight", w1.toDouble())
        )
        arr.put(
          JSONObject()
            .put("name", "lcm-lora-sdv1-5.safetensors")
            .put("enabled", l2)
            .put("weight", w2.toDouble())
        )
        val enc = java.net.URLEncoder.encode(
          arr.toString(), "UTF-8"
        )
        val u = "/api/sd/loras/save?cfg=$enc"
        NativeApi.post(u, JSONObject(), 4000)
      }
    }
    val refCtx = androidx.compose.ui.platform.LocalContext.current
    val pickRef = androidx.activity.compose.rememberLauncherForActivityResult(
      androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri ->
      if (uri != null) d.sc.launch(Dispatchers.IO) {
        val raw = runCatching {
          refCtx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()
        if (raw != null && raw.isNotEmpty() && raw.size <= 15 * 1024 * 1024) {
          val b64 = android.util.Base64.encodeToString(
            raw, android.util.Base64.NO_WRAP
          )
          val j = JSONObject().put("data", b64)
          val res = NativeApi.post("/api/sd/upload", j, 15000)
          d.st = if (res != null) "РЕФ ЗАГРУЖЕН" else "ОШИБКА РЕФА"
        } else {
          d.st = "ПЛОХОЙ РАЗМЕР РЕФА"
        }
      }
    }
    DeckKey("ЗАГРУЗИТЬ РЕФ", Modifier.fillMaxWidth(), DkAmbDim, DkAmb) {
      pickRef.launch("image/*")
    }
    val pickLora = androidx.activity.compose.rememberLauncherForActivityResult(
      androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri ->
      if (uri != null) d.sc.launch(Dispatchers.IO) {
        val raw = runCatching {
          refCtx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()
        val rawName = uri.lastPathSegment?.substringAfterLast("/")
          ?.ifBlank { "custom.safetensors" } ?: "custom.safetensors"
        val fn = if (rawName.endsWith(".safetensors")) rawName else "$rawName.safetensors"
        if (raw != null && raw.isNotEmpty()) {
          val qn = java.net.URLEncoder.encode(fn, "UTF-8")
          val b64 = android.util.Base64.encodeToString(raw, android.util.Base64.NO_WRAP)
          val res = NativeApi.post("/api/sd/loras/upload?name=$qn", JSONObject().put("data", b64), 30000)
          d.st = if (res != null) "LORA ЗАГРУЖЕНА" else "ОШИБКА LORA"
        } else {
          d.st = "ПУСТОЙ ФАЙЛ LORA"
        }
      }
    }
    DeckKey("ЗАГРУЗИТЬ LORA", Modifier.fillMaxWidth(), DkAmbDim, DkAmb) {
      pickLora.launch("*/*")
    }
    LaunchedEffect(Unit) {
      val r = withContext(Dispatchers.IO) {
        NativeApi.get("/api/sd/loras", 4000)
      }
      val arr = r?.optJSONArray("items")
        ?: r?.optJSONArray("loras")
      if (arr != null) {
        for (i in 0 until arr.length()) {
          val it = arr.optJSONObject(i) ?: continue
          val nm = it.optString("name").lowercase()
          val on = it.optBoolean("enabled", false)
          val wt = it.optDouble("weight", 0.7).toFloat()
          if ("detail" in nm) { l1 = on; w1 = wt }
          if ("lcm" in nm) { l2 = on; w2 = wt }
        }
      }
    }
    var op by remember { mutableStateOf(false) }
    var sdSt by remember { mutableStateOf("") }
    LaunchedEffect("04" in d.folded) {
      while ("04" !in d.folded) {
        val r = withContext(Dispatchers.IO) {
          NativeApi.get("/api/sd/status", 2500)
        }
        if (r != null) {
          val stg = r.optString("stage")
            .ifEmpty { if (r.optBoolean("running")) "RUN" else "IDLE" }
          val mdl = r.optString("model").substringAfterLast("/")
          val dn = r.optJSONArray("done")?.length() ?: 0
          val pn = r.optJSONArray("pending")?.length() ?: 0
          sdSt = "SD [$stg] $mdl · готово: $dn · очередь: $pn"
        } else {
          sdSt = "HUB OFFLINE"
        }
        delay(2500)
      }
    }
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(6.dp)
    ) {
      DeckKey("ФОТО С ТЕЛЕФОНА",
        Modifier.weight(1.4f), DkAmb, DkAmb) { pickRef.launch("image/*") }
      DeckKey("СБРОС ФОТО",
        Modifier.weight(1f), DkAmb, DkAmb) {
        d.sc.launch(Dispatchers.IO) {
          val j = JSONObject()
          NativeApi.post("/api/sd/clear_ref", j, 3000)
        }
      }
    }
    Text(
      "Режим: с нуля (txt2img)\n" +
      "Сила перерисовки (STRENGTH): " +
      "${"%.2f".format(str)}",
      color = DkMut, fontFamily = Mono, fontSize = 9.sp
    )
    Slider(colors = SliderDefaults.colors(thumbColor = DkAmb, activeTrackColor = DkCyn, inactiveTrackColor = DkWell), str, { str = it }, valueRange = 0.1f..1f)
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(4.dp)
    ) {
      listOf(
        Triple("ЭСКИЗ 384×1", "384", "1"),
        Triple("АВАТАР 512×2", "512", "2"),
        Triple("ДЕТАЛЬ 512×3", "512", "3")
      ).forEach { (lbl, s0, t0) ->
        DeckKey(lbl, Modifier.weight(1f),
          DkAmbDim, DkAmb) {
          sz = s0; stp = t0; cfg = "1.0"
        }
      }
    }
    DeckKey("ПРОМПТ ИЗ ЧАТА", Modifier.fillMaxWidth(),
      DkAmbDim, DkAmb) {
      d.drawP = d.reply.ifEmpty { d.prompt }
    }
    val ps = listOf(
      "TURBO" to "turbo", "EPIC" to "epic",
      "DREAM" to "dream", "ANIME" to "meina",
      "BOOK" to "counterfeit", "GHOST" to "ghost",
      "ONLINE" to "online"
    )
    ps.chunked(4).forEach { row ->
      Row(
        Modifier.fillMaxWidth(),
        Arrangement.spacedBy(4.dp)
      ) {
        row.forEach { (lbl, k) ->
          DeckKey(lbl, Modifier.weight(1f),
            DkAmbDim, DkAmb) {
            val m = if (k == "online") "online"
            else d.sds.firstOrNull {
              it.contains(k, true)
            } ?: k
            d.selSd = m
            d.sp.edit().putString("sdm", m).apply()
            d.sc.launch(Dispatchers.IO) {
              val md = java.net.URLEncoder.encode(
                lbl.lowercase(), "UTF-8"
              )
              val j = JSONObject().put("sd_model", m)
              NativeApi.post(
                "/api/sd/switch?mode=$md", j, 3000
              )
            }
          }
        }
      }
    }
    Row(
      Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Checkbox(l1, { l1 = it; saveLoras() })
      Text("add_detail", color = DkTxt,
        fontSize = 9.sp, modifier = Modifier.weight(1f))
      Slider(colors = SliderDefaults.colors(thumbColor = DkAmb, activeTrackColor = DkCyn, inactiveTrackColor = DkWell), w1, { w1 = it }, Modifier.weight(1f),
        onValueChangeFinished = { saveLoras() },
        valueRange = 0f..1.5f)
    }
    Row(
      Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Checkbox(l2, { l2 = it; saveLoras() })
      Text("lcm-lora-sdv1-5", color = DkTxt,
        fontSize = 9.sp, modifier = Modifier.weight(1f))
      Slider(colors = SliderDefaults.colors(thumbColor = DkAmb, activeTrackColor = DkCyn, inactiveTrackColor = DkWell), w2, { w2 = it }, Modifier.weight(1f),
        onValueChangeFinished = { saveLoras() },
        valueRange = 0f..1.5f)
    }
    Box(Modifier.fillMaxWidth()) {
      val cur = d.selSd.ifEmpty { "SD по умолчанию" }
      DeckKey(cur, Modifier.fillMaxWidth(), DkBrd) {
        op = true
      }
      DropdownMenu(op, { op = false }) {
        (listOf("") + d.sds).forEach { m ->
          val t = m.ifEmpty { "SD по умолчанию" }
          DropdownMenuItem(
            text = { Text(t, fontSize = 10.sp) },
            onClick = {
              d.selSd = m
              op = false
              d.sp.edit().putString("sdm", m).apply()
              d.sc.launch(Dispatchers.IO) {
                val j = JSONObject().put("sd_model", m)
                NativeApi.post("/api/sd/model", j, 3000)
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
      OutlinedTextField(sz, { sz = it }, label = { Text("РАЗМЕР", fontSize = 9.sp) },
        Modifier.weight(1f),
      textStyle = deckFieldStyle(),
      colors = deckFieldColors()
    )
      OutlinedTextField(stp, { stp = it }, label = { Text("ШАГИ", fontSize = 9.sp) },
        Modifier.weight(1f),
      textStyle = deckFieldStyle(),
      colors = deckFieldColors()
    )
      OutlinedTextField(cfg, { cfg = it }, label = { Text("CFG", fontSize = 9.sp) },
        Modifier.weight(1f),
      textStyle = deckFieldStyle(),
      colors = deckFieldColors()
    )
    }
    OutlinedTextField(
      d.drawP, { d.drawP = it }, Modifier.fillMaxWidth(),
      label = {
        Text("Промпт на английском", fontSize = 10.sp)
      },
      textStyle = deckFieldStyle(),
      colors = deckFieldColors()
    )
    var negP by remember { mutableStateOf("lowres, bad anatomy, bad hands, blurry, text, watermark") }
    var seedTxt by remember { mutableStateOf("") }
    OutlinedTextField(
      negP, { negP = it },
      Modifier.fillMaxWidth(),
      label = { Text("Negative prompt", fontSize = 10.sp) },
      textStyle = deckFieldStyle(),
      colors = deckFieldColors()
    )
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(6.dp)
    ) {
      OutlinedTextField(
        dNm, { dNm = it },
        Modifier.weight(1f),
        singleLine = true,
        label = { Text("Имя (пусто = авто)", fontSize = 10.sp) },
        textStyle = deckFieldStyle(),
        colors = deckFieldColors()
      )
      OutlinedTextField(
        seedTxt, { seedTxt = it },
        Modifier.weight(0.6f),
        singleLine = true,
        label = { Text("Seed", fontSize = 10.sp) },
        textStyle = deckFieldStyle(),
        colors = deckFieldColors()
      )
    }
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(6.dp)
    ) {
      DeckKey("3D СКЕТЧ", Modifier.weight(1f), DkAmbDim, DkCyn) {
        val base = d.drawP.trim().ifEmpty { "mechanical bracket" }
        d.drawP = "$base, industrial product design sketch, isometric orthographic view, white background, crisp ink linework, no text"
        stp = "6"
        cfg = "1.8"
      }
      DeckKey("×2 АПСКЕЙЛ", Modifier.weight(1f), DkAmbDim, DkAmb) {
        d.st = "АПСКЕЙЛ ×2..."
        d.sc.launch(Dispatchers.IO) {
          val j = JSONObject().put("factor", 2)
          val r = NativeApi.post("/api/sd/upscale", j, 180000)
          val fn = r?.optString("file").orEmpty()
          val er = r?.optString("error").orEmpty()
          withContext(Dispatchers.Main) {
            d.st = if (fn.isNotEmpty()) "X2: $fn" else "X2 ERR: ${er.take(18)}"
          }
        }
      }
    }
    DeckKey("В ОЧЕРЕДЬ DRAW.SH",
      Modifier.fillMaxWidth(), DkAmbDim, DkAmb) {
      val cleanNm = if (dNm.trim().equals("img", ignoreCase = true)) "" else dNm.trim()
      d.sc.launch(Dispatchers.IO) {
        val j = JSONObject().put("prompt", d.drawP)
          .put("name", cleanNm).put("sd_model", d.selSd)
          .put("size", sz).put("steps", stp)
          .put("cfg", cfg).put("neg", negP.trim())
          .put("seed", seedTxt.trim())
        NativeApi.post("/api/draw", j, 5000)
      }
    }
    if (sdSt.isNotEmpty()) {
      Text(sdSt, color = DkCyn,
        fontFamily = Mono, fontSize = 9.sp)
    }
    SdGalleryBlock(d)
    DeckKey("GIF ИЗ КАДРА", border = DkCyn,
      textCol = DkCyn) {
      d.sc.launch(Dispatchers.IO) {
        val j = JSONObject()
        val gn = java.net.URLEncoder.encode(
          j.optString("name", ""), "UTF-8"
        )
        NativeApi.post(
          "/api/sd/gif?name=$gn", j, 8000
        )
      }
    }
  }
}
