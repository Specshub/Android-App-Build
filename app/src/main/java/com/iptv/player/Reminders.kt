package com.iptv.player
import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.iptv.player.data.model.LiveStream
import org.json.JSONArray
import org.json.JSONObject

class Rem(val streamId: Int, val cat: String, val ch: String, val title: String, val start: Long) {
    val key: String get() = "$streamId:$start"
}

// Program reminders: an inexact alarm 5 minutes before the start (no special alarm permission needed), re-armed after reboot.
object Reminders {
    private const val LEAD = 5 * 60L
    private fun p(c: Context) = c.getSharedPreferences("IPTV_PREFS", Context.MODE_PRIVATE)

    fun all(c: Context): MutableList<Rem> {
        val out = mutableListOf<Rem>()
        try {
            val a = JSONArray(p(c).getString("REMS", "[]"))
            for (i in 0 until a.length()) { val o = a.getJSONObject(i); out.add(Rem(o.optInt("id"), o.optString("cat"), o.optString("ch"), o.optString("title"), o.optLong("start"))) }
        } catch (e: Exception) { }
        return out
    }
    private fun save(c: Context, l: List<Rem>) {
        val a = JSONArray()
        for (r in l) { val o = JSONObject(); o.put("id", r.streamId); o.put("cat", r.cat); o.put("ch", r.ch); o.put("title", r.title); o.put("start", r.start); a.put(o) }
        p(c).edit().putString("REMS", a.toString()).apply()
    }
    fun has(c: Context, streamId: Int, start: Long) = all(c).any { it.streamId == streamId && it.start == start }
    fun remove(c: Context, key: String) { val l = all(c); l.removeAll { it.key == key }; save(c, l) }

    // returns true if a reminder exists after the call
    fun toggle(a: Activity, ch: LiveStream, e: EpgItem): Boolean {
        val l = all(a); val ex = l.firstOrNull { it.streamId == ch.streamId && it.start == e.start }
        if (ex != null) { l.remove(ex); save(a, l); cancel(a, ex); return false }
        val r = Rem(ch.streamId, ch.categoryId, CatStore.chName(a, ch.streamId, nm(ch.name)), e.title, e.start)
        l.add(r); save(a, l); schedule(a, r); askNotifPermission(a); return true
    }
    private fun pi(c: Context, r: Rem): PendingIntent =
        PendingIntent.getBroadcast(c, r.key.hashCode(), Intent(c, ReminderReceiver::class.java).putExtra("key", r.key), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun schedule(c: Context, r: Rem) {
        val now = System.currentTimeMillis()
        if (r.start * 1000 <= now) return
        var at = (r.start - LEAD) * 1000
        if (at < now) at = now + 3000
        try { (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(c, r)) } catch (e: Exception) { }
    }
    fun cancel(c: Context, r: Rem) { try { (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi(c, r)) } catch (e: Exception) { } }
    fun rescheduleAll(c: Context) {
        val now = System.currentTimeMillis()
        val l = all(c).filter { it.start * 1000 > now }
        save(c, l); l.forEach { schedule(c, it) }
    }
    fun askNotifPermission(a: Activity) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(a, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            ActivityCompat.requestPermissions(a, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 77)
    }
}
