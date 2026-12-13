package com.iptv.player
import android.content.Context
import android.os.SystemClock
import android.widget.Toast
import androidx.media3.exoplayer.DefaultLoadControl

// Channel switching speed: how much video is buffered before playback starts. Also an optional "ready in X s" readout for testing.
object Zap {
    @Volatile var t0 = 0L
    private fun prefs(c: Context) = c.getSharedPreferences("IPTV_PREFS", Context.MODE_PRIVATE)
    fun mode(c: Context): Int = prefs(c).getInt("ZAP_MODE", 1).coerceIn(0, 2)      // 0 fast, 1 balanced, 2 stable
    fun setMode(c: Context, m: Int) { prefs(c).edit().putInt("ZAP_MODE", m).apply() }
    fun show(c: Context): Boolean = prefs(c).getBoolean("ZAP_SHOW", false)
    fun setShow(c: Context, b: Boolean) { prefs(c).edit().putBoolean("ZAP_SHOW", b).apply() }
    fun tunnel(c: Context): Boolean = prefs(c).getBoolean("TUNNEL", false)
    fun setTunnel(c: Context, b: Boolean) { prefs(c).edit().putBoolean("TUNNEL", b).apply() }

    fun loadControl(c: Context): DefaultLoadControl {
        val b = DefaultLoadControl.Builder().setPrioritizeTimeOverSizeThresholds(true)
        when (mode(c)) {
            0 -> b.setBufferDurationsMs(8000, 30000, 300, 1500)
            1 -> b.setBufferDurationsMs(12000, 40000, 600, 2000)
            else -> b.setBufferDurationsMs(15000, 50000, 1000, 2500)
        }
        return b.build()
    }

    fun start() { t0 = SystemClock.elapsedRealtime() }
    fun firstFrame(c: Context) {
        val t = t0; if (t <= 0L) return
        t0 = 0L
        if (!show(c)) return
        val s = String.format(java.util.Locale.US, "%.1f", (SystemClock.elapsedRealtime() - t) / 1000.0)
        Toast.makeText(c, c.getString(R.string.x_zap_time, s), Toast.LENGTH_SHORT).show()
    }
}
