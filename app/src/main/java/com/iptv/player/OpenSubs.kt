package com.iptv.player
import android.content.Context
import com.iptv.player.data.api.NetDns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

class SubHit(val fileId: Long, val lang: String, val release: String, val downloads: Long, val hi: Boolean)

// The subtitle that is currently loaded from the online service (one at a time), kept so its delay can be changed.
object OsState {
    var url = ""
    var base: File? = null
    var label = ""
    var lang: String? = null
    var offMs = 0L
}

object OpenSubs {
    private const val KEY = "NBjn2iFnGpye7JihqkxCk9cCvhwLxsU9"
    private const val BASE = "https://api.opensubtitles.com/api/v1"
    private const val UA = "TajPlayer v1.0.1"
    private val client = OkHttpClient.Builder().dns(NetDns).connectTimeout(10, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()

    // returns (results, error) where error is null, "quota", "fail" or "net"
    suspend fun search(query: String, langs: String): Pair<List<SubHit>, String?> = withContext(Dispatchers.IO) {
        try {
            val url = "$BASE/subtitles".toHttpUrl().newBuilder()
                .addQueryParameter("languages", langs).addQueryParameter("order_by", "download_count")
                .addQueryParameter("order_direction", "desc").addQueryParameter("query", query.lowercase(Locale.ROOT)).build()
            val req = Request.Builder().url(url).header("Api-Key", KEY).header("User-Agent", UA).header("Accept", "application/json").build()
            client.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@withContext Pair(emptyList<SubHit>(), if (r.code == 429) "quota" else "fail")
                val arr = JSONObject(r.body?.string() ?: "{}").optJSONArray("data") ?: return@withContext Pair(emptyList<SubHit>(), null)
                val out = mutableListOf<SubHit>()
                for (i in 0 until arr.length()) {
                    val at = arr.getJSONObject(i).optJSONObject("attributes") ?: continue
                    val f = at.optJSONArray("files")?.optJSONObject(0) ?: continue
                    val id = f.optLong("file_id"); if (id <= 0) continue
                    out.add(SubHit(id, at.optString("language"), at.optString("release").ifBlank { f.optString("file_name") }, at.optLong("download_count"), at.optBoolean("hearing_impaired")))
                }
                Pair(out.take(40), null)
            }
        } catch (x: Exception) { Pair(emptyList<SubHit>(), "net") }
    }

    // returns (file, error) where error is null, "quota", "fail" or "net"
    suspend fun download(c: Context, h: SubHit): Pair<File?, String?> = withContext(Dispatchers.IO) {
        try {
            val dir = File(c.cacheDir, "subs"); dir.mkdirs()
            val old = System.currentTimeMillis() - 7L * 24 * 3600 * 1000
            dir.listFiles()?.forEach { if (it.lastModified() < old) it.delete() }
            val f = File(dir, h.fileId.toString() + ".srt")
            if (f.exists() && f.length() > 0) return@withContext Pair(f, null)
            val body = JSONObject().put("file_id", h.fileId).put("sub_format", "srt").toString().toRequestBody("application/json".toMediaType())
            val req = Request.Builder().url("$BASE/download").post(body).header("Api-Key", KEY).header("User-Agent", UA).header("Accept", "application/json").build()
            val link = client.newCall(req).execute().use { r ->
                if (r.code == 406 || r.code == 429) return@withContext Pair(null, "quota")
                if (!r.isSuccessful) return@withContext Pair(null, "fail")
                JSONObject(r.body?.string() ?: "{}").optString("link")
            }
            if (link.isEmpty()) return@withContext Pair(null, "fail")
            val bytes = client.newCall(Request.Builder().url(link).header("User-Agent", UA).build()).execute().use { r -> if (r.isSuccessful) r.body?.bytes() else null }
            if (bytes == null || bytes.isEmpty()) return@withContext Pair(null, "fail")
            f.writeBytes(bytes)
            Pair(f, null)
        } catch (x: Exception) { Pair(null, "net") }
    }

    private val TS = Regex("(\\d{1,2}):(\\d{2}):(\\d{2})[,.](\\d{3})")
    private fun fmt(t0: Long): String {
        val t = if (t0 < 0) 0L else t0
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", t / 3600000, (t / 60000) % 60, (t / 1000) % 60, t % 1000)
    }

    // A copy of the subtitle file with every time shifted by offMs (SRT).
    fun shifted(base: File, offMs: Long): File {
        if (offMs == 0L) return base
        val out = File(base.parentFile, base.nameWithoutExtension + "_" + offMs + ".srt")
        if (out.exists() && out.length() > 0) return out
        val sb = StringBuilder()
        for (line in base.readText().lines()) {
            if (line.contains("-->")) sb.append(TS.replace(line) { m -> fmt(m.groupValues[1].toLong() * 3600000 + m.groupValues[2].toLong() * 60000 + m.groupValues[3].toLong() * 1000 + m.groupValues[4].toLong() + offMs) })
            else sb.append(line)
            sb.append('\n')
        }
        out.writeText(sb.toString())
        return out
    }
}
