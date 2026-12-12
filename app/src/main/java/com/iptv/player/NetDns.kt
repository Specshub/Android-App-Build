package com.iptv.player.data.api
import com.iptv.player.AppCfg
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.net.InetAddress
import java.util.concurrent.TimeUnit

// DNS that follows the user's setting at call time: 0 = system, 1 = Cloudflare DoH, 2 = Google DoH. Always falls back to the system DNS.
object NetDns : Dns {
    private val boot by lazy { OkHttpClient.Builder().connectTimeout(6, TimeUnit.SECONDS).readTimeout(6, TimeUnit.SECONDS).build() }
    private val cf by lazy {
        DnsOverHttps.Builder().client(boot).url("https://cloudflare-dns.com/dns-query".toHttpUrl())
            .bootstrapDnsHosts(listOf(InetAddress.getByName("1.1.1.1"), InetAddress.getByName("1.0.0.1"))).build()
    }
    private val gg by lazy {
        DnsOverHttps.Builder().client(boot).url("https://dns.google/dns-query".toHttpUrl())
            .bootstrapDnsHosts(listOf(InetAddress.getByName("8.8.8.8"), InetAddress.getByName("8.8.4.4"))).build()
    }
    override fun lookup(hostname: String): List<InetAddress> {
        val d = when (AppCfg.dohMode) { 1 -> cf; 2 -> gg; else -> null } ?: return Dns.SYSTEM.lookup(hostname)
        return try { d.lookup(hostname).ifEmpty { Dns.SYSTEM.lookup(hostname) } } catch (e: Exception) { Dns.SYSTEM.lookup(hostname) }
    }
}
