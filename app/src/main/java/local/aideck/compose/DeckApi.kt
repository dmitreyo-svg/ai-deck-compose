package local.aideck.compose
import android.util.Base64
import org.json.JSONObject
import java.net.*
object DeckApi {
 val BASE: String = String(Base64.decode("aHR0cDovLzEyNy4wLjAuMTo4MDkw", Base64.DEFAULT))
 fun enc(v: String): String = URLEncoder.encode(v, "UTF-8")
 fun getRaw(path: String, t: Int = 4000): String? = runCatching {
  val c = (URL(BASE + path).openConnection() as HttpURLConnection).apply { connectTimeout = t; readTimeout = t }
  try { (if (c.responseCode < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } } finally { c.disconnect() }
 }.getOrNull()
 fun getJson(path: String, t: Int = 4000): JSONObject? = getRaw(path, t)?.let { runCatching { JSONObject(it) }.getOrNull() }
 fun postJson(path: String, b: JSONObject = JSONObject(), t: Int = 60000): JSONObject {
  val c = (URL(BASE + path).openConnection() as HttpURLConnection).apply { requestMethod = "POST"; doOutput = true; connectTimeout = 5000; readTimeout = t; setRequestProperty("Content-Type", "application/json") }
  return try { c.outputStream.use { it.write(b.toString().toByteArray(Charsets.UTF_8)) }; val s = if (c.responseCode < 400) c.inputStream else c.errorStream; val x = s?.bufferedReader()?.use { it.readText() }.orEmpty(); runCatching { JSONObject(x) }.getOrElse { JSONObject().put("raw", x) } } catch (e: Exception) { JSONObject().put("error", e.message ?: "err") } finally { c.disconnect() }
 }
}
