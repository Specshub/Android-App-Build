package com.iptv.player
import android.content.Intent
import android.view.KeyEvent
import android.view.View
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object GuideData {
    @Volatile var channels: List<com.iptv.player.data.model.LiveStream> = emptyList()
    @Volatile var currentId: Int = -1
}

private fun fmtT(t: Long): String {
    val d = Date(t * 1000); val same = SimpleDateFormat("yyyyMMdd", Locale.US).format(d) == SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
    return SimpleDateFormat(if (same) "HH:mm" else "dd/MM HH:mm", Locale.US).format(d)
}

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

fun openGrid(a: LiveActivity) {
    val c = a.vm.getCredentials() ?: return
    GuideData.channels = a.shown.ifEmpty { a.streams }
    GuideData.currentId = a.current?.streamId ?: -1
    a.startActivity(Intent(a, EpgGridActivity::class.java).putExtra(EXTRA_HOST, c.host).putExtra(EXTRA_USERNAME, c.username).putExtra(EXTRA_PASSWORD, c.password))
}

// Per-channel guide: catch-up for past programs, reminders for future ones, and a shortcut to the full grid.
fun showGuide(a: LiveActivity) {
    val s = a.current ?: return
    val c = a.vm.getCredentials() ?: return
    a.lifecycleScope.launch {
        val now = System.currentTimeMillis() / 1000
        val all = fetchEpgFull(c, s.streamId)
        val past = all.filter { it.end <= now && canCatchUp(s, it) }.takeLast(12)
        val up = all.filter { it.end > now }.take(24)
        if (past.isEmpty() && up.isEmpty()) { Toast.makeText(a, a.getString(R.string.epg_none), Toast.LENGTH_SHORT).show(); return@launch }
        val sections = mutableListOf<PanelSection>()
        sections.add(PanelSection(null, listOf(PanelItem("📅 " + a.getString(R.string.x_guide_full), false) { openGrid(a) })))
        if (past.isNotEmpty()) sections.add(PanelSection(a.getString(R.string.x_catchup), past.map { p -> PanelItem("↺  " + fmtT(p.start) + "   " + p.title, false) { playCatchUp(a, c, s, p) } }))
        if (up.isNotEmpty()) sections.add(PanelSection(a.getString(R.string.x_upcoming), up.map { p ->
            val live = now >= p.start
            val rem = Reminders.has(a, s.streamId, p.start)
            PanelItem((if (rem) "⏰ " else "") + fmtT(p.start) + "   " + p.title, live) {
                if (!live) { val on = Reminders.toggle(a, s, p); Toast.makeText(a, a.getString(if (on) R.string.x_rem_on else R.string.x_rem_off), Toast.LENGTH_SHORT).show() }
            }
        }))
        showPanel(a, nm(s.name), sections)
    }
}
