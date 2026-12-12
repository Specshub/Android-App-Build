package com.iptv.player
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val key = i.getStringExtra("key") ?: return
        val r = Reminders.all(c).firstOrNull { it.key == key } ?: return
        Reminders.remove(c, key)
        val p = c.getSharedPreferences("IPTV_PREFS", Context.MODE_PRIVATE)
        val host = p.getString("HOST", null) ?: return
        val user = p.getString("USER", null) ?: return
        val pass = p.getString("PASS", null) ?: return
        val open = Intent(c, LiveActivity::class.java).putExtra(EXTRA_HOST, host).putExtra(EXTRA_USERNAME, user).putExtra(EXTRA_PASSWORD, pass)
            .putExtra("GO_STREAM", r.streamId).putExtra("GO_CAT", r.cat).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(c, key.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("reminders", c.getString(R.string.x_rem_channel), NotificationManager.IMPORTANCE_HIGH))
        val n = NotificationCompat.Builder(c, "reminders")
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(r.title).setContentText(r.ch + " · " + c.getString(R.string.x_rem_soon))
            .setContentIntent(pi).setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_HIGH).setCategory(NotificationCompat.CATEGORY_REMINDER)
            .addAction(0, c.getString(R.string.x_rem_watch), pi).build()
        try { nm.notify(key.hashCode(), n) } catch (e: SecurityException) { }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { if (i.action == Intent.ACTION_BOOT_COMPLETED) Reminders.rescheduleAll(c) }
}
