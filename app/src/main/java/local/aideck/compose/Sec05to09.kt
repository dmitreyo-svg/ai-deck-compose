package local.aideck.compose
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder

@Composable
fun Section05(d: DeckState) {
  val h = "[05 // OUT-FILES] · ФАЙЛЫ AI-OUT"
  DeckSection(h, d.bg("05"), "05" in d.folded, {
    d.tog("05")
  }) {
    var stor by remember { mutableStateOf("") }
    val ld = {
      d.sc.launch(Dispatchers.IO) {
        val r = NativeApi.get("/api/files", 4000)
        val a = r?.optJSONArray("files")
        val ls = if (a == null) emptyList()
        else (0 until a.length()).map {
          a.getString(it)
        }
        val st = NativeApi.get("/api/sys/storage", 4000)
        val tx = if (st != null) {
          val sb = StringBuilder()
          val df = st.optDouble("df", 0.0)
          val dt = st.optDouble("dt", 0.0)
          val rf = st.optDouble("rf", 0.0)
          val mg = st.optDouble("mg", 0.0)
          sb.append("ДИСК %.2f/%.2f ГБ · ОЗУ %.2f ГБ · МОДЕЛИ %.2f ГБ".format(df, dt, rf, mg))
          val cats = st.optJSONObject("cats")
          if (cats != null) {
            listOf("llm", "sd", "lora", "tts").forEach { k ->
              val arr = cats.optJSONArray(k)
              if (arr != null && arr.length() > 0) {
                var sum = 0.0
                for (i in 0 until arr.length()) {
                  sum += arr.optJSONObject(i)?.optDouble("mb", 0.0) ?: 0.0
                }
                sb.append("\n[${k.uppercase()}] (%.1f МБ)".format(sum))
                for (i in 0 until arr.length()) {
                  val o = arr.optJSONObject(i) ?: continue
                  sb.append("\n• ${o.optString("name")} — %.1f МБ".format(o.optDouble("mb", 0.0)))
                }
              }
            }
          }
          sb.toString()
        } else ""
        withContext(Dispatchers.Main) {
          d.files = ls
          if (tx.isNotEmpty()) stor = tx
        }
      }
    }
    if (stor.isNotEmpty()) {
      Text(stor, color = Color(0xFFC4E86B),
        fontFamily = Mono, fontSize = 9.sp)
    }
    LaunchedEffect("05" in d.folded) {
      if ("05" !in d.folded) ld()
    }
    DeckKey(
      "ОБНОВИТЬ ФАЙЛЫ (DOWNLOADS/AI-OUT)",
      Modifier.fillMaxWidth(), DkAmb, DkAmb
    ) {
      ld()
    }
    DeckKey(
      "ЧИСТКА ПРЕВЬЮ",
      Modifier.fillMaxWidth(), DkAmb, DkAmb
    ) {
      d.sc.launch(Dispatchers.IO) {
        val j = JSONObject()
        NativeApi.post("/api/files/cleanup", j, 4000)
      }
    }
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(4.dp)
    ) {
      listOf(
        "all" to "ВСЕ", "stl" to "STL",
        "png" to "PNG", "wav" to "WAV"
      ).forEach { (x, lbl) ->
        val bd = if (d.fExt == x) DkAmb else DkAmbDim
        DeckKey(lbl, Modifier.weight(1f), bd) {
          d.fExt = x; ld()
        }
      }
    }
    val stlCtx = androidx.compose.ui.platform.LocalContext.current
    val stls = d.files.filter { it.endsWith(".stl", true) }
    if (stls.isNotEmpty() && (d.fExt == "all" || d.fExt == "stl")) {
      stls.take(12).forEach { sfn ->
        Column(
          Modifier.fillMaxWidth()
            .border(1.dp, DkBrd)
            .padding(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Text(sfn, color = Color(0xFFC4E86B), fontFamily = Mono, fontSize = 9.sp)
          Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
            DeckKey("3D", Modifier.weight(1f), DkCyn, DkCyn) {
              d.bobOut = "FILE: $sfn"
              if ("03" in d.folded) d.tog("03")
              d.st = "3D: $sfn"
            }
            DeckKey("СКАЧАТЬ", Modifier.weight(1f), DkBrd) {
              runCatching {
                val enc = URLEncoder.encode(sfn, "UTF-8")
                val u = Uri.parse("http://" + "127.0.0.1:8090" + "/files/$enc?dl=1")
                stlCtx.startActivity(Intent(Intent.ACTION_VIEW, u))
              }
            }
            DeckKey("УДАЛИТЬ", Modifier.weight(1f), Color(0xFF9E3A2A), Color(0xFFE05A47)) {
              d.sc.launch(Dispatchers.IO) {
                val enc = URLEncoder.encode(sfn, "UTF-8")
                NativeApi.post("/api/sys/rm?cat=ai-out&name=$enc", JSONObject(), 4000)
                ld()
              }
            }
          }
        }
      }
    }
    d.files.filter {
      d.fExt == "all" || it.endsWith(".${d.fExt}", true)
    }.take(25).forEach { fn ->
      Row(
        Modifier.fillMaxWidth(),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically
      ) {
        Text(
          "• $fn", color = DkCyn,
          fontFamily = Mono, fontSize = 9.sp,
          modifier = Modifier.weight(1f).clickable {
            d.pvName = fn
            val e = URLEncoder.encode(fn, "UTF-8")
            val u = "${NativeApi.BASE}/files/$e"
            val lo = fn.lowercase()
            runCatching { d.mp?.release() }
            d.mp = null
            if (lo.endsWith(".png") ||
              lo.endsWith(".jpg") ||
              lo.endsWith(".webp")
            ) {
              d.sc.launch(Dispatchers.IO) {
                val bm = runCatching {
                  URL(u).openStream().use {
                    BitmapFactory.decodeStream(it)
                  }
                }.getOrNull()
                withContext(Dispatchers.Main) {
                  d.pvBmp = bm
                }
              }
            } else if (lo.endsWith(".wav") ||
              lo.endsWith(".mp3") ||
              lo.endsWith(".ogg")
            ) {
              d.pvBmp = null
              runCatching {
                val pl = MediaPlayer()
                pl.setDataSource(u)
                pl.prepareAsync()
                pl.setOnPreparedListener { it.start() }
                d.mp = pl
              }
            }
          }
        )
        DeckKey("×", border = DkRed, textCol = DkRed) {
          d.sc.launch(Dispatchers.IO) {
            val j = JSONObject().put("name", fn)
            val en = URLEncoder.encode(fn, "UTF-8")
            NativeApi.post(
              "/api/sys/rm?cat=ai-out&name=$en",
              j, 3000
            )
          }
          d.files = d.files - fn
        }
      }
    }
    val bm = d.pvBmp
    if (bm != null) {
      Text(d.pvName, color = DkCyn, fontSize = 8.sp)
      Image(
        bm.asImageBitmap(), null,
        Modifier.fillMaxWidth().height(180.dp),
        contentScale = ContentScale.Fit
      )
      DeckKey("АВАТАР", Modifier.fillMaxWidth(),
        DkCyn, DkCyn) {
        d.sc.launch(Dispatchers.IO) {
          val j = JSONObject().put("name", d.pvName)
          NativeApi.post("/api/avatar/set", j, 4000)
          d.loadAvatar()
        }
      }
      DeckKey("В РЕФ (04)", Modifier.fillMaxWidth(),
        DkAmbDim, DkAmb) {
        d.sc.launch(Dispatchers.IO) {
          val j = JSONObject().put("name", d.pvName)
          NativeApi.post("/api/sd/set_ref", j, 4000)
        }
      }
    }
    if (d.mp != null) {
      DeckKey("СТОП: ${d.pvName}",
        Modifier.fillMaxWidth(), DkRed) {
        runCatching { d.mp?.stop(); d.mp?.release() }
        d.mp = null
      }
    }
  }
}

@Composable
fun Section06(d: DeckState) {
  val h = "[06 // SETTINGS] · НАСТРОЙКИ ТЕМ И UI"
  DeckSection(h, d.bg("06"), "06" in d.folded, {
    d.tog("06")
  }) {
    var uiJ by remember { mutableStateOf("") }
    val sks = listOf(
      "DECK", "SCAN", "CORP", "CRT",
      "MAJOR", "FUI", "PAPER"
    )
    sks.chunked(4).forEach { row ->
      Row(
        Modifier.fillMaxWidth(),
        Arrangement.spacedBy(4.dp)
      ) {
        row.forEach { k ->
          val bd = if (d.skin == k) DkAmb else DkAmbDim
          DeckKey(k, Modifier.weight(1f), bd) {
            d.skin = k
            d.sp.edit().putString("skin", k).apply()
          }
        }
      }
    }
    val ths = listOf(
      "AMBER", "CYAN", "RED",
      "LIME", "VIOLET", "ICE"
    )
    ths.chunked(3).forEach { row ->
      Row(
        Modifier.fillMaxWidth(),
        Arrangement.spacedBy(4.dp)
      ) {
        row.forEach { t ->
          DeckKey(t, Modifier.weight(1f)) {
            d.sp.edit().putString("theme", t).apply()
          }
        }
      }
    }
    OutlinedTextField(
      uiJ, { uiJ = it }, Modifier.fillMaxWidth(),
      textStyle = deckFieldStyle(),
      colors = deckFieldColors()
    )
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(4.dp)
    ) {
      DeckKey("ЭКСПОРТ UI", Modifier.weight(1f)) {
        val th = d.sp.getString("theme", "AMBER")
        uiJ = JSONObject()
          .put("deckUi", d.skin)
          .put("deckTheme", th).toString()
      }
      DeckKey("ИМПОРТ UI", Modifier.weight(1f)) {
        runCatching {
          val j = JSONObject(uiJ)
          d.skin = j.optString("deckUi", d.skin)
          d.sp.edit().putString("skin", d.skin).apply()
        }
      }
    }
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(4.dp)
    ) {
      listOf(
        "IRINA (Ж)" to "irina",
        "RUSLAN (М)" to "ruslan"
      ).forEach { (lbl, who) ->
        DeckKey(lbl, Modifier.weight(1f)) {
          d.sc.launch(Dispatchers.IO) {
            val j = JSONObject().put("who", who)
            NativeApi.post("/api/avatar/select", j)
            d.loadAvatar()
          }
        }
      }
    }
  }
}

@Composable
fun Section07(d: DeckState) {
  DeckSection(
    "// 07 // MODEL-HUB", "HF SEARCH",
    "07" in d.folded, { d.tog("07") }, DkCyn
  ) {
    var dlSt by remember { mutableStateOf("") }
    LaunchedEffect("07" in d.folded) {
      while ("07" !in d.folded) {
        val r = withContext(Dispatchers.IO) {
          NativeApi.get("/api/sys/dl/status", 2500)
        }
        if (r != null) {
          val tx = r.optString("text")
            .ifEmpty { r.optString("status") }
            .ifEmpty { r.optString("msg") }
          if (tx.isNotEmpty()) dlSt = tx
        }
        delay(2000)
      }
    }
    val runHf = {
      d.sc.launch(Dispatchers.IO) {
        val e = URLEncoder.encode(d.hfQ, "UTF-8")
        val u = "/api/sys/search?cat=${d.hfCat}&q=$e"
        val r = NativeApi.get(u, 10000)
        val a = r?.optJSONArray("items")
          ?: r?.optJSONArray("results")
        val ls = if (a == null) {
          listOf(r?.toString()?.take(120) ?: "Пусто")
        } else {
          (0 until a.length()).map { i ->
            val it = a.opt(i)
            if (it is JSONObject) {
              it.optString("id")
                .ifEmpty { it.optString("name") }
            } else it.toString()
          }.filter { it.isNotEmpty() }
        }
        withContext(Dispatchers.Main) { d.hfRes = ls }
      }
    }
    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(4.dp),
      Alignment.CenterVertically
    ) {
      DeckKey(d.hfCat.uppercase(), border = DkBrd) {
        d.hfCat = when (d.hfCat) {
          "lora" -> "sd"
          "sd" -> "gguf"
          else -> "lora"
        }
      }
      OutlinedTextField(
        d.hfQ, { d.hfQ = it }, Modifier.weight(1f),
      textStyle = deckFieldStyle(),
      colors = deckFieldColors()
    )
      DeckKey("НАЙТИ", border = DkAmb, textCol = DkAmb) { runHf() }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      listOf("DETAIL", "ANIME", "LIGHTING").forEach { tg ->
        DeckKey(tg) {
          d.hfQ = tg.lowercase()
          runHf()
        }
      }
    }
    if (dlSt.isNotEmpty()) {
      Text(dlSt, color = DkCyn,
        fontFamily = Mono, fontSize = 9.sp)
    }
    var pickId by remember { mutableStateOf("") }
    var pickBmp by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var pickMsg by remember { mutableStateOf("") }
    LaunchedEffect(pickId) {
      pickBmp = null
      if (pickId.isEmpty()) return@LaunchedEffect
      pickMsg = "ЗАГРУЗКА ПРЕВЬЮ..."
      val b = withContext(Dispatchers.IO) {
        runCatching {
          val enc = URLEncoder.encode(pickId, "UTF-8")
          val c = URL("${NativeApi.BASE}/api/sys/preview?id=$enc").openConnection() as java.net.HttpURLConnection
          c.connectTimeout = 5000; c.readTimeout = 15000
          val raw = if (c.responseCode == 200) c.inputStream.use { it.readBytes() } else null
          c.disconnect()
          raw?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        }.getOrNull()
      }
      pickBmp = b
      pickMsg = if (b != null) pickId else "НЕТ ПРЕВЬЮ: $pickId"
    }
    if (pickId.isNotEmpty()) {
      Text(pickMsg, color = DkAmb, fontFamily = Mono, fontSize = 8.sp, maxLines = 1)
      pickBmp?.let { bm ->
        Image(bm.asImageBitmap(), null, Modifier.fillMaxWidth().height(170.dp).border(1.dp, DkAmbDim), contentScale = ContentScale.Fit)
      }
    }
    d.hfRes.take(12).forEach { id ->
      Row(
        Modifier.fillMaxWidth()
          .background(DkWell).border(1.dp, if (pickId == id) DkAmb else DkBrd)
          .clickable { pickId = id }
          .padding(horizontal = 6.dp, vertical = 4.dp),
        Arrangement.spacedBy(6.dp),
        Alignment.CenterVertically
      ) {
        Text(
          id, color = DkTxt, fontFamily = Mono,
          fontSize = 9.sp, maxLines = 1,
          modifier = Modifier.weight(1f)
        )
        DeckKey(
          "СКАЧАТЬ", border = DkCyn, textCol = DkCyn
        ) {
          d.sc.launch(Dispatchers.IO) {
            val e = URLEncoder.encode(id, "UTF-8")
            val u = "/api/sys/dl?cat=${d.hfCat}&src=$e"
            NativeApi.post(u, JSONObject(), 8000)
          }
        }
      }
    }
  }
}

@Composable
fun Section08(d: DeckState) {
  DeckSection(
    "// 08 // WEB-DECK", "LIVE VIEW",
    "08" in d.folded, { d.tog("08") }, DkCyn
  ) {
    var direct by remember { mutableStateOf(false) }
    var prog by remember { mutableIntStateOf(0) }
    var webSt by remember { mutableStateOf("ГОТОВО") }

    val buildUrl: (String) -> String = { raw ->
      val u0 = raw.trim().let {
        if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
      }
      if (direct || u0.startsWith("http://127.0.0.1")) {
        u0
      } else {
        val th = if (d.styled) "1" else "0"
        val e = URLEncoder.encode(u0, "UTF-8")
        "${NativeApi.BASE}/api/proxy?theme=$th&url=$e"
      }
    }

    val ld: (String) -> Unit = { u0 ->
      val norm = u0.trim().let {
        if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
      }
      d.webUrl = norm
      webSt = "ЗАГРУЗКА..."
      d.wRef?.loadUrl(buildUrl(norm))
    }

    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(4.dp),
      Alignment.CenterVertically
    ) {
      DeckKey("←") { d.wRef?.goBack() }
      DeckKey("↻") { d.wRef?.reload() }
      val modeLbl = when {
        direct -> "ПРЯМО"
        d.styled -> "СТИЛЬ"
        else -> "ПРОКСИ"
      }
      DeckKey(modeLbl, border = DkAmb, textCol = DkAmb) {
        when {
          !direct && d.styled -> d.styled = false
          !direct && !d.styled -> direct = true
          else -> {
            direct = false
            d.styled = true
          }
        }
        ld(d.webUrl)
      }
      DeckKey("ОТКР.", border = DkCyn, textCol = DkCyn) { ld(d.webUrl) }
      DeckKey("↗") {
        val u = Uri.parse(d.webUrl)
        d.ctx.startActivity(Intent(Intent.ACTION_VIEW, u))
      }
    }

    OutlinedTextField(
      d.webUrl,
      { d.webUrl = it },
      Modifier.fillMaxWidth(),
      singleLine = true,
      textStyle = deckFieldStyle(),
      colors = deckFieldColors()
    )

    val hf = "https://huggingface.co"
    Row(
      Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      listOf(
        "GOOGLE" to "https://google.com",
        "HF SD" to "$hf?pipeline_tag=text-to-image",
        "HF LORA" to "$hf?search=lora",
        "HF GGUF" to "$hf?search=gguf",
        "HUB" to "http://127.0.0.1:8090"
      ).forEach { (lbl, u) ->
        DeckKey(lbl) { ld(u) }
      }
    }

    Box(
      Modifier
        .fillMaxWidth()
        .height(3.dp)
        .background(DkWell)
    ) {
      if (prog in 1..99) {
        Box(
          Modifier
            .fillMaxHeight()
            .fillMaxWidth(prog / 100f)
            .background(DkCyn)
        )
      }
    }

    Text(webSt, color = DkMut, fontFamily = Mono, fontSize = 8.sp, maxLines = 1)

    AndroidView(
      modifier = Modifier
        .fillMaxWidth()
        .height(320.dp),
      factory = { c ->
        WebView(c).apply {
          setBackgroundColor(0xFF14181C.toInt())
          settings.javaScriptEnabled = true
          settings.domStorageEnabled = true
          settings.loadsImagesAutomatically = true
          settings.useWideViewPort = true
          settings.loadWithOverviewMode = true
          settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
          webChromeClient = object : android.webkit.WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
              prog = newProgress
              webSt = if (newProgress in 1..99) "ЗАГРУЗКА $newProgress%" else "ГОТОВО"
            }
          }
          webViewClient = object : WebViewClient() {
            override fun onReceivedError(
              view: WebView?,
              request: android.webkit.WebResourceRequest?,
              error: android.webkit.WebResourceError?
            ) {
              if (request?.isForMainFrame == true) {
                val desc = error?.description?.toString().orEmpty()
                if (!direct && d.webUrl.startsWith("http")) {
                  direct = true
                  webSt = "ПРОКСИ ERR -> ПРЯМО"
                  view?.loadUrl(d.webUrl)
                } else {
                  webSt = "ERR: $desc"
                }
              }
            }

            override fun onReceivedHttpError(
              view: WebView?,
              request: android.webkit.WebResourceRequest?,
              errorResponse: android.webkit.WebResourceResponse?
            ) {
              if (request?.isForMainFrame == true) {
                val code = errorResponse?.statusCode ?: 0
                if (code >= 400 && !direct && d.webUrl.startsWith("http")) {
                  direct = true
                  webSt = "HTTP $code -> ПРЯМО"
                  view?.loadUrl(d.webUrl)
                } else if (code >= 400) {
                  webSt = "HTTP $code"
                }
              }
            }
          }
          loadUrl(buildUrl(d.webUrl))
          d.wRef = this
        }
      }
    )
  }
}

@Composable
fun Section09(d: DeckState) {
  DeckSection(
    "// 09 // TERMUX-SH", "CODEX SHELL",
    "09" in d.folded, { d.tog("09") }, DkCyn
  ) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var entries by remember { mutableStateOf<List<Triple<String, String, Boolean>>>(emptyList()) }
    var hist by remember { mutableStateOf<List<String>>(emptyList()) }
    var stateTag by remember { mutableStateOf("IDLE") }
    var armedKey by remember { mutableStateOf("") }

    val expandAlias: (String) -> String = { raw ->
      val t = raw.trim()
      when (t.lowercase()) {
        "/smoke" -> "python3 ~/ai-deck-compose/smoke_hub.py"
        "/check" -> "cd ~/ai-deck-compose && ./deck_check.sh"
        "/restart" -> "pkill -f 'python.*hub.py' || true; sleep 1; nohup python -u ~/hub.py > ~/hub.log 2>&1 & sleep 2; head -n 5 ~/hub.log"
        "/status" -> "cd ~/ai-deck-compose && git status -s && git tag -l 'v3.0.*' | tail -n 3"
        "/diff" -> "cd ~/ai-deck-compose && git diff --stat"
        "/logs" -> "tail -n 25 ~/.llama-server.log ~/hub.log"
        "/err" -> "grep -iE 'error|traceback|fail|killed|oom' ~/hub.log ~/.llama-server.log | tail -n 30 || echo CLEAN"
        "/disk" -> "df -h ~ && free -h && du -sh ~/models ~/storage/downloads/ai-out"
        "/models" -> "du -sh ~/models/* ~/storage/downloads/ai-out"
        "/clean" -> "find ~/storage/downloads/ai-out -maxdepth 1 -type f \\( -name '*_preview.png' -o -name '*_blueprint.svg' \\) -print -delete"
        "/stop" -> "pkill -f sd-cli && echo STOPPED || echo IDLE"
        else -> t
      }
    }

    val runSh: (String) -> Unit = { raw ->
      val cmd = expandAlias(raw)
      if (cmd.isNotEmpty()) {
        armedKey = ""
        d.shCmd = raw
        stateTag = "RUN"
        hist = (listOf(raw.trim()) + hist.filter { it != raw.trim() }).take(5)
        d.sc.launch(Dispatchers.IO) {
          val j = JSONObject().put("cmd", cmd)
          val r = NativeApi.post("/api/sys/sh", j, 30000)
          val errTxt = r?.optString("error").orEmpty()
          val outTxt = r?.optString("out").orEmpty()
          val o = outTxt.ifEmpty { errTxt }.ifEmpty { "нет ответа" }
          val bad = r == null || (errTxt.isNotEmpty() && outTxt.isEmpty()) ||
            Regex("(?i)(traceback|syntaxerror|assertionerror|command not found)").containsMatchIn(o)
          withContext(Dispatchers.Main) {
            d.shOut = o
            stateTag = if (bad) "ERR" else "OK"
            entries = (entries + Triple(cmd, o, bad)).takeLast(8)
          }
        }
      }
    }

    Row(
      Modifier
        .fillMaxWidth()
        .background(DkWell)
        .border(1.dp, DkBrd)
        .padding(horizontal = 8.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        "~/ai-deck-compose · native-v3",
        color = DkTxt,
        fontFamily = Mono,
        fontSize = 9.sp,
        maxLines = 1
      )
      val badgeCol = when (stateTag) {
        "OK" -> DkCyn
        "ERR" -> Color(0xFFF87171)
        "RUN" -> DkAmb
        else -> DkMut
      }
      Text(
        stateTag,
        color = badgeCol,
        fontFamily = Mono,
        fontSize = 9.sp
      )
    }

    val chips = listOf(
      Triple("SMOKE", "python3 ~/ai-deck-compose/smoke_hub.py", false),
      Triple("CHECK", "cd ~/ai-deck-compose && ./deck_check.sh", false),
      Triple("STATUS", "cd ~/ai-deck-compose && git status -s && git tag -l 'v3.0.*' | tail -n 3", false),
      Triple("DIFF", "cd ~/ai-deck-compose && git diff --stat", false),
      Triple("HUB RESTART", "/restart", true),
      Triple("ЛОГИ", "tail -n 20 ~/.llama-server.log ~/hub.log", false),
      Triple("ОШИБКИ", "grep -iE \"error|traceback|fail|killed|oom\" ~/hub.log ~/.llama-server.log | tail -n 30 || echo CLEAN", false),
      Triple("ДИСК", "df -h ~ && free -h", false),
      Triple("МОДЕЛИ", "du -sh ~/models/* ~/storage/downloads/ai-out", false),
      Triple("СТОП SD", "pkill -f sd-cli && echo STOPPED || echo IDLE", true),
      Triple("ЧИСТКА", "/clean", true),
      Triple("БЭКАП", "cp ~/hub.py ~/hub.py.clean && echo BACKUP_OK", false),
      Triple("ВОССТ.", "~/bin/deck-check --fix", false),
      Triple("ПРОВЕРКА ТАР", "tar -tzf ~/storage/downloads/ai-deck-backup.tar.gz | wc -l", false),
      Triple("ОТКАТ UI", "[ -f ~/hub.py.clean ] && cp ~/hub.py.clean ~/hub.py && echo ROLLBACK_OK || echo NO_CLEAN", true)
    )

    Row(
      Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
      chips.forEach { (lbl, cmd, guard) ->
        val armed = guard && armedKey == lbl
        DeckKey(
          if (armed) "ЕЩЁ РАЗ?" else lbl,
          border = if (armed) DkAmb else DkAmbDim,
          textCol = if (armed) DkAmb else DkTxt
        ) {
          if (guard && !armed) {
            armedKey = lbl
          } else {
            runSh(cmd)
          }
        }
      }
    }

    if (hist.isNotEmpty()) {
      Row(
        Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        hist.forEach { hCmd ->
          DeckKey("↺ ${hCmd.take(18)}", border = DkBrd, textCol = DkMut) {
            runSh(hCmd)
          }
        }
      }
    }

    if (entries.isNotEmpty() || d.shOut.isNotEmpty()) {
      Column(
        Modifier
          .fillMaxWidth()
          .background(Color(0xFF0B0E11))
          .border(1.dp, DkBrd)
          .padding(7.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        if (entries.isEmpty()) {
          Text(d.shOut, color = DkCyn, fontFamily = Mono, fontSize = 9.sp)
        } else {
          entries.forEach { (cmdLine, outLine, isBad) ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("› $cmdLine", color = DkAmb, fontFamily = Mono, fontSize = 9.sp)
              Text(
                outLine,
                color = if (isBad) Color(0xFFF87171) else DkCyn,
                fontFamily = Mono,
                fontSize = 9.sp
              )
            }
          }
        }
        Row(
          Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          DeckKey("КОПИРОВАТЬ", Modifier.weight(1f), border = DkAmbDim, textCol = DkAmb) {
            val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
              as? android.content.ClipboardManager
            cm?.setPrimaryClip(android.content.ClipData.newPlainText("termux-out", d.shOut))
            d.st = "СКОПИРОВАНО"
          }
          DeckKey("ОЧИСТИТЬ", Modifier.weight(1f), border = DkBrd, textCol = DkMut) {
            entries = emptyList()
            d.shOut = ""
            stateTag = "IDLE"
          }
        }
      }
    }

    Row(
      Modifier.fillMaxWidth(),
      Arrangement.spacedBy(5.dp),
      Alignment.CenterVertically
    ) {
      Text("›", color = DkCyn, fontFamily = Mono, fontSize = 14.sp)
      OutlinedTextField(
        d.shCmd,
        { d.shCmd = it },
        Modifier.weight(1f),
        textStyle = deckFieldStyle(),
        colors = deckFieldColors(),
        placeholder = { Text("команда или /smoke /check /restart", fontSize = 9.sp) }
      )
      DeckKey("ПУСК", border = DkCyn, textCol = DkCyn) { runSh(d.shCmd) }
    }
  }
}
