package com.iptv.player
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.iptv.player.data.api.NetDns
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/114.0.0.0 Safari/537.36"

// Normal playback keeps the exact same data source as before. Only when secure DNS is switched on, streams go through OkHttp so the DNS setting applies to them too.
fun mediaDataSource(connectMs: Int, readMs: Int): DataSource.Factory {
    if (AppCfg.dohMode == 0) return DefaultHttpDataSource.Factory().setUserAgent(UA).setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(connectMs).setReadTimeoutMs(readMs)
    val c = OkHttpClient.Builder().dns(NetDns).connectTimeout(connectMs.toLong(), TimeUnit.MILLISECONDS).readTimeout(readMs.toLong(), TimeUnit.MILLISECONDS).followRedirects(true).followSslRedirects(true).build()
    return OkHttpDataSource.Factory(c).setUserAgent(UA)
}
