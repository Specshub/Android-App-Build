package com.iptv.player
import android.view.KeyEvent
import android.view.View
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun hhmm(t: Long) = SimpleDateFormat("HH:mm", Locale.US).format(Date(t * 1000))

fun digitOf(k: Int): Int = when (k) {
    in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> k - KeyEvent.KEYCODE_0
    in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> k - KeyEvent.KEYCODE_NUMPAD_0
    else -> -1
}

fun typeDigit(a: LiveActivity, d: Int) {
    if (a.digits.length >= 4) a.digits.setLength(0)
    a.digits.append(d)
    val n = a.digits.toString().toInt()
    val ch = a.shown.getOrNull(n - 1)
    a.b.tvNow.text = a.digits.toString() + (if (ch != null) "   " + nm(ch.name) else "")
    a.b.tvNow.visibility = View.VISIBLE
    a.handler.removeCallbacks(a.hideNow); a.handler.removeCallbacks(a.digitsRun)
    a.handler.postDelayed(a.digitsRun, 1800L)
}

fun commitDigits(a: LiveActivity) {
    a.handler.removeCallbacks(a.digitsRun)
    val s = a.digits.toString(); a.digits.setLength(0)
    val n = s.toIntOrNull()
    val ch = if (n != null) a.shown.getOrNull(n - 1) else null
    if (ch == null) { a.b.tvNow.text = a.getString(R.string.ch_not_found, s) } else playStream(a, ch)
    a.handler.removeCallbacks(a.hideNow); a.handler.postDelayed(a.hideNow, 1200L)
    if (ch == null) a.b.tvNow.visibility = View.VISIBLE else a.b.tvNow.visibility = View.GONE
}

fun recallLast(a: LiveActivity) {
    val p = a.prev ?: return
    playStream(a, p)
}

fun showGuide(a: LiveActivity) {
    val s = a.current ?: return
    val c = a.vm.getCredentials() ?: return
    a.lifecycleScope.launch {
        val now = System.currentTimeMillis() / 1000
        val up = fetchEpgFull(c, s.streamId).filter { it.end > now }.take(30)
        if (up.isEmpty()) { Toast.makeText(a, a.getString(R.string.epg_none), Toast.LENGTH_SHORT).show(); return@launch }
        val items = up.map { PanelItem(hhmm(it.start) + "   " + it.title, now >= it.start && now < it.end) { } }
        showPanel(a, nm(s.name), listOf(PanelSection(null, items)))
    }
}
