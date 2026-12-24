package local.aideck.compose
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
object NativeApi {
  const val BASE = "http://127.0.0.1:8090"
  @Volatile var chatConn: HttpURLConnection? = null
  fun get(path: String, ms: Int = 2500): JSONObject? =
    runCatching {
      val c = URL(BASE + path).openConnection()
      (c as HttpURLConnection).apply {
        connectTimeout = ms; readTimeout = ms
      }.inputStream.bufferedReader().use {
        JSONObject(it.readText())
      }
    }.getOrNull()
  fun post(
    path: String,
    body: JSONObject,
    ms: Int = 60000,
    trackChat: Boolean = false
  ): JSONObject? = runCatching {
    val h = URL(BASE + path).openConnection()
      as HttpURLConnection
    h.requestMethod = "POST"
    h.doOutput = true
    h.connectTimeout = 4000
    h.readTimeout = ms
    h.setRequestProperty(
      "Content-Type", "application/json"
    )
    if (trackChat) chatConn = h
    h.outputStream.use {
      it.write(body.toString().toByteArray())
    }
    val st = if (h.responseCode < 400) {
      h.inputStream
    } else {
      h.errorStream
    }
    JSONObject(st.bufferedReader().readText())
  }.getOrNull().also {
    if (trackChat) chatConn = null
  }
  fun cancelChat() {
    runCatching { chatConn?.disconnect() }
    chatConn = null
  }
}
