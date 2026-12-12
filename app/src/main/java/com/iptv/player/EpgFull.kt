package com.iptv.player
import android.util.Base64
import com.iptv.player.data.model.LoginCredentials
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private val fullClient = OkHttpClient.Builder().dns(com.iptv.player.data.api.NetDns).connectTimeout(8, TimeUnit.SECONDS).readTimeout(12, TimeUnit.SECONDS).build()
private fun decFull(s: String): String = try { if (s.length % 4 == 0 && s.matches(Regex("[A-Za-z0-9+/=]+"))) String(Base64.decode(s, Base64.DEFAULT), Charsets.UTF_8).ifBlank { s } else s } catch (e: Exception) { s }

suspend fun fetchEpgFull(c: LoginCredentials, id: Int): List<EpgItem> = withContext(Dispatchers.IO) {
    try {
        val u = "${c.host.trimEnd('/')}/player_api.php?username=${URLEncoder.encode(c.username, "UTF-8")}&password=${URLEncoder.encode(c.password, "UTF-8")}&action=get_simple_data_table&stream_id=$id"
        val body = fullClient.newCall(Request.Builder().url(u).build()).execute().use { it.body?.string() } ?: return@withContext emptyList()
        val arr = JSONObject(body).optJSONArray("epg_listings") ?: return@withContext emptyList()
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            val e = o.optString("stop_timestamp").toLongOrNull() ?: 0L
            val s = o.optString("start_timestamp").toLongOrNull() ?: 0L
            if (e > 0 && s > 0) EpgItem(decFull(o.optString("title")), s + AppCfg.epgOffsetH * 3600L, e + AppCfg.epgOffsetH * 3600L, o.optString("start"), o.optInt("has_archive", 0) == 1) else null
        }.sortedBy { it.start }
    } catch (e: Exception) { emptyList() }
}
