package com.iptv.player
import android.app.Activity
import android.content.Intent
import android.widget.Toast
import com.iptv.player.data.model.LiveStream
import com.iptv.player.data.model.LoginCredentials

// Xtream catch-up URL: /timeshift/user/pass/<minutes>/<YYYY-MM-DD:HH-MM>/<stream>.ts  (start time exactly as the provider reports it)
fun timeshiftUrl(c: LoginCredentials, streamId: Int, startRaw: String, minutes: Int): String? {
    val m = Regex("(\\d{4}-\\d{2}-\\d{2})[ T](\\d{2}):(\\d{2})").find(startRaw) ?: return null
    val (d, h, mi) = m.destructured
    return "${c.host.trimEnd('/')}/timeshift/${c.username}/${c.password}/${minutes.coerceAtLeast(1)}/$d:$h-$mi/$streamId.ts"
}
fun canCatchUp(ch: LiveStream?, p: EpgItem): Boolean = p.startRaw.isNotEmpty() && (p.archive || (ch?.tvArchive ?: 0) == 1)
fun playCatchUp(a: Activity, c: LoginCredentials, ch: LiveStream, p: EpgItem) {
    val u = timeshiftUrl(c, ch.streamId, p.startRaw, ((p.end - p.start) / 60).toInt() + 1)
    if (u == null) { Toast.makeText(a, a.getString(R.string.x_no_archive), Toast.LENGTH_SHORT).show(); return }
    a.startActivity(Intent(a, PlayerActivity::class.java)
        .putExtra(PlayerActivity.EXTRA_STREAM_TITLE, CatStore.chName(a, ch.streamId, nm(ch.name)) + " · " + p.title)
        .putExtra(PlayerActivity.EXTRA_STREAM_URL, u))
}
