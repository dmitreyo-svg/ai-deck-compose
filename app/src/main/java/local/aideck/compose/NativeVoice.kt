package local.aideck.compose

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.concurrent.thread
import kotlin.math.sqrt
import org.json.JSONObject

interface SttBackend {
  fun decode(pcm16kMono: ShortArray): Pair<String, String>
}

class HubSttBackend : SttBackend {
  override fun decode(pcm16kMono: ShortArray): Pair<String, String> {
    if (pcm16kMono.size < 3200) return "" to "СЛИШКОМ КОРОТКО"
    val wav = pcmToWav(pcm16kMono, 16000)
    val b64 = Base64.encodeToString(wav, Base64.NO_WRAP)
    val res = NativeApi.post("/api/stt", JSONObject().put("data", b64), 45000)
      ?: return "" to "STT: HUB OFFLINE"
    val err = res.optString("error")
    if (err.isNotEmpty()) return "" to "STT: $err"
    return res.optString("text").trim() to ""
  }
}

private fun pcmToWav(samples: ShortArray, sampleRate: Int): ByteArray {
  val dataLen = samples.size * 2
  val out = ByteBuffer.allocate(44 + dataLen).order(ByteOrder.LITTLE_ENDIAN)
  out.put("RIFF".toByteArray(Charsets.US_ASCII))
  out.putInt(36 + dataLen)
  out.put("WAVEfmt ".toByteArray(Charsets.US_ASCII))
  out.putInt(16)
  out.putShort(1)
  out.putShort(1)
  out.putInt(sampleRate)
  out.putInt(sampleRate * 2)
  out.putShort(2)
  out.putShort(16)
  out.put("data".toByteArray(Charsets.US_ASCII))
  out.putInt(dataLen)
  for (s in samples) out.putShort(s)
  return out.array()
}

class NativeVoice(
  private val ctx: Context,
  private val onRms: (Float) -> Unit,
  private val onPart: (String) -> Unit,
  private val onDone: (String) -> Unit,
  private val backend: SttBackend = HubSttBackend()
) {
  private val h = Handler(Looper.getMainLooper())
  @Volatile private var recording = false
  @Volatile private var cancelled = false
  @Volatile private var sid = 0

  fun start() = h.post {
    cancel()
    val id = ++sid
    val pm = Manifest.permission.RECORD_AUDIO
    val ok = ctx.checkSelfPermission(pm) == PackageManager.PERMISSION_GRANTED
    if (!ok) {
      (ctx as? Activity)?.requestPermissions(arrayOf(pm), 71)
      onPart("НЕТ ДОСТУПА К МИКРОФОНУ")
      onDone("")
      return@post
    }
    val sr = 16000
    val ch = AudioFormat.CHANNEL_IN_MONO
    val enc = AudioFormat.ENCODING_PCM_16BIT
    val minBuf = AudioRecord.getMinBufferSize(sr, ch, enc).coerceAtLeast(3200)
    val rec = runCatching {
      AudioRecord(MediaRecorder.AudioSource.MIC, sr, ch, enc, minBuf * 2)
    }.getOrNull()
    if (rec == null || rec.state != AudioRecord.STATE_INITIALIZED) {
      rec?.release()
      onPart("МИКРОФОН ЗАНЯТ")
      onDone("")
      return@post
    }
    recording = true
    cancelled = false
    onPart("СЛУШАЮ")
    thread(start = true, isDaemon = true, name = "aideck-stt") {
      val pcmBytes = ByteArrayOutputStream(sr * 2 * 6)
      val buf = ShortArray(minBuf / 2)
      val le = ByteArray(2)
      var lastRmsAt = 0L
      runCatching {
        rec.startRecording()
        while (recording && !cancelled && id == sid) {
          val n = rec.read(buf, 0, buf.size)
          if (n > 0) {
            var sumSq = 0.0
            for (i in 0 until n) {
              val v = buf[i].toInt()
              sumSq += (v * v).toDouble()
              le[0] = (v and 0xFF).toByte()
              le[1] = ((v ushr 8) and 0xFF).toByte()
              pcmBytes.write(le)
            }
            val now = System.currentTimeMillis()
            if (now - lastRmsAt >= 50L) {
              lastRmsAt = now
              val rms = (sqrt(sumSq / n) / 32768.0).toFloat()
                .coerceIn(0f, 1f)
              h.post { if (id == sid) onRms(rms) }
            }
          }
        }
      }
      runCatching { rec.stop() }
      runCatching { rec.release() }
      h.post { if (id == sid) onRms(0f) }
      if (cancelled || id != sid) return@thread
      val raw = pcmBytes.toByteArray()
      val count = raw.size / 2
      val shorts = ShortArray(count)
      ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        .asShortBuffer().get(shorts)
      val (txt, err) = backend.decode(shorts)
      h.post {
        if (id != sid) return@post
        if (err.isNotEmpty()) onPart(err)
        onDone(txt)
      }
    }
  }

  fun stop() {
    recording = false
  }

  fun cancel() {
    cancelled = true
    recording = false
    sid++
    h.post { onRms(0f) }
  }
}
