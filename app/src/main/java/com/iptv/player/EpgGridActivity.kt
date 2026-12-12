package com.iptv.player
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.iptv.player.data.model.LiveStream
import com.iptv.player.data.model.LoginCredentials
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Time-grid TV guide: channels down the side, programs laid out by time (4 dp per minute). Works with the remote: OK on a program plays it / sets a reminder.
class EpgGridActivity : AppCompatActivity() {
    private lateinit var creds: LoginCredentials
    private lateinit var namesCol: LinearLayout
    private lateinit var cellsCol: LinearLayout
    private val rows = HashMap<Int, FrameLayout>()
    private val data = HashMap<Int, List<EpgItem>>()
    private val chans = HashMap<Int, LiveStream>()
    private var winStart = 0L
    private val winSecs = 4 * 3600L
    private var focusDone = false
    private var ppSec = 0f
    private var d = 1f
    private fun px(v: Int) = (v * d).toInt()
    private fun hm(t: Long) = SimpleDateFormat("HH:mm", Locale.US).format(Date(t * 1000))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        d = resources.displayMetrics.density; ppSec = 4f * d / 60f
        creds = LoginCredentials(intent.getStringExtra(EXTRA_HOST) ?: "", intent.getStringExtra(EXTRA_USERNAME) ?: "", intent.getStringExtra(EXTRA_PASSWORD) ?: "")
        winStart = (System.currentTimeMillis() / 1000 - 1800) / 1800 * 1800
        val root = LinearLayout(this); root.orientation = LinearLayout.VERTICAL; root.setBackgroundColor(Color.parseColor("#0B0B0E"))
        val title = TextView(this); title.text = "📅 " + getString(R.string.x_guide_row); title.setTextColor(Color.parseColor("#F5C842")); title.textSize = 18f; title.setPadding(px(16), px(10), px(16), px(6))
        val hint = TextView(this); hint.text = getString(R.string.x_guide_hint); hint.setTextColor(0x99FFFFFF.toInt()); hint.textSize = 11f; hint.setPadding(px(16), 0, px(16), px(6))
        val body = LinearLayout(this); body.orientation = LinearLayout.HORIZONTAL
        namesCol = LinearLayout(this); namesCol.orientation = LinearLayout.VERTICAL
        cellsCol = LinearLayout(this); cellsCol.orientation = LinearLayout.VERTICAL
        val hs = HorizontalScrollView(this); hs.isHorizontalScrollBarEnabled = false; hs.addView(cellsCol)
        body.addView(namesCol, LinearLayout.LayoutParams(px(150), ViewGroup.LayoutParams.WRAP_CONTENT))
        body.addView(hs, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val vs = ScrollView(this); vs.addView(body)
        root.addView(title); root.addView(hint); root.addView(vs, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
        buildRuler()
        load()
    }

    private fun buildRuler() {
        namesCol.addView(View(this), LinearLayout.LayoutParams(px(150), px(28)))
        val ruler = FrameLayout(this)
        var t = 0L
        while (t < winSecs) {
            val tv = TextView(this); tv.text = hm(winStart + t); tv.setTextColor(0xB3FFFFFF.toInt()); tv.textSize = 12f; tv.setPadding(px(6), px(4), 0, 0)
            val lp = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, px(28)); lp.leftMargin = (t * ppSec).toInt(); ruler.addView(tv, lp)
            t += 1800L
        }
        cellsCol.addView(ruler, LinearLayout.LayoutParams((winSecs * ppSec).toInt(), px(28)))
    }

    private fun bg(fill: Int): StateListDrawable {
        val r = px(8).toFloat()
        val hi = GradientDrawable(); hi.cornerRadius = r; hi.setColor(Color.parseColor("#44F5C842")); hi.setStroke(px(2), Color.parseColor("#F5C842"))
        val n = GradientDrawable(); n.cornerRadius = r; n.setColor(fill)
        val s = StateListDrawable(); s.addState(intArrayOf(android.R.attr.state_focused), hi); s.addState(intArrayOf(android.R.attr.state_pressed), hi); s.addState(intArrayOf(), n); return s
    }

    private fun load() {
        val all = GuideData.channels
        if (all.isEmpty()) { Toast.makeText(this, getString(R.string.epg_none), Toast.LENGTH_SHORT).show(); return }
        val idx = all.indexOfFirst { it.streamId == GuideData.currentId }.coerceAtLeast(0)
        val list = all.drop((idx - 3).coerceAtLeast(0)).take(60)
        list.forEachIndexed { i, ch -> chans[ch.streamId] = ch; addRow(ch, all.indexOf(ch) + 1) }
        val sem = Semaphore(5)
        lifecycleScope.launch {
            list.map { ch -> async { sem.withPermit { fillRow(ch, fetchEpgFull(creds, ch.streamId)) } } }.awaitAll()
        }
    }

    private fun addRow(ch: LiveStream, num: Int) {
        val name = TextView(this); name.text = num.toString() + "  " + CatStore.chName(this, ch.streamId, nm(ch.name))
        name.setTextColor(Color.WHITE); name.textSize = 13f; name.maxLines = 2; name.ellipsize = TextUtils.TruncateAt.END; name.gravity = Gravity.CENTER_VERTICAL
        name.setPadding(px(8), 0, px(8), 0); name.isFocusable = true; name.isClickable = true; name.background = bg(Color.parseColor("#22FFFFFF"))
        name.setOnClickListener { playLive(ch) }
        val nlp = LinearLayout.LayoutParams(px(148), px(56)); nlp.bottomMargin = px(4); nlp.rightMargin = px(2); namesCol.addView(name, nlp)
        val row = FrameLayout(this)
        val lp = LinearLayout.LayoutParams((winSecs * ppSec).toInt(), px(56)); lp.bottomMargin = px(4); cellsCol.addView(row, lp)
        rows[ch.streamId] = row
        row.addView(cell(ch, null, 0f, winSecs * ppSec, true))
    }

    private fun fillRow(ch: LiveStream, items: List<EpgItem>) {
        data[ch.streamId] = items
        val row = rows[ch.streamId] ?: return
        val hadFocus = row.focusedChild != null
        val focusKey = (row.findFocus()?.tag as? Long)
        row.removeAllViews()
        val winEnd = winStart + winSecs
        val vis = items.filter { it.end > winStart && it.start < winEnd }.sortedBy { it.start }
        if (vis.isEmpty()) row.addView(cell(ch, null, 0f, winSecs * ppSec, false))
        else for (p in vis) {
            val s0 = maxOf(p.start, winStart); val e0 = minOf(p.end, winEnd)
            row.addView(cell(ch, p, (s0 - winStart) * ppSec, (e0 - s0) * ppSec, false))
        }
        val now = System.currentTimeMillis() / 1000
        if (hadFocus) { for (i in 0 until row.childCount) { val v = row.getChildAt(i); if (v.tag == focusKey) { v.requestFocus(); break } } }
        else if (!focusDone && ch.streamId == GuideData.currentId) {
            for (i in 0 until row.childCount) { val v = row.getChildAt(i); val p = vis.firstOrNull { it.start == v.tag }; if (p != null && now >= p.start && now < p.end) { v.requestFocus(); focusDone = true; break } }
        }
    }

    private fun cell(ch: LiveStream, p: EpgItem?, left: Float, width: Float, loading: Boolean): TextView {
        val now = System.currentTimeMillis() / 1000
        val isNow = p != null && now >= p.start && now < p.end
        val past = p != null && p.end <= now
        val t = TextView(this); t.isFocusable = true; t.isClickable = true; t.maxLines = 3; t.ellipsize = TextUtils.TruncateAt.END; t.textSize = 12f
        t.setPadding(px(8), px(4), px(8), px(4)); t.gravity = Gravity.CENTER_VERTICAL
        if (p == null) { t.text = if (loading) "…" else getString(R.string.epg_none); t.setTextColor(0x66FFFFFF) }
        else {
            val rem = Reminders.has(this, ch.streamId, p.start)
            t.text = (if (rem) "⏰ " else "") + (if (past && canCatchUp(ch, p)) "↺ " else "") + hm(p.start) + "  " + p.title
            t.setTextColor(if (past) 0x99FFFFFF.toInt() else Color.WHITE); t.tag = p.start
        }
        t.background = bg(if (isNow) Color.parseColor("#33F5C842") else if (past) Color.parseColor("#11FFFFFF") else Color.parseColor("#22FFFFFF"))
        val lp = FrameLayout.LayoutParams(maxOf(px(24), width.toInt() - px(2)), px(56)); lp.leftMargin = left.toInt(); t.layoutParams = lp
        t.setOnClickListener { onCell(ch, p) }
        return t
    }

    private fun onCell(ch: LiveStream, p: EpgItem?) {
        val now = System.currentTimeMillis() / 1000
        if (p == null || (now >= p.start && now < p.end)) { playLive(ch); return }
        if (p.end <= now) {
            if (canCatchUp(ch, p)) playCatchUp(this, creds, ch, p) else Toast.makeText(this, getString(R.string.x_no_archive), Toast.LENGTH_SHORT).show()
            return
        }
        val on = Reminders.toggle(this, ch, p)
        Toast.makeText(this, getString(if (on) R.string.x_rem_on else R.string.x_rem_off), Toast.LENGTH_SHORT).show()
        fillRow(ch, data[ch.streamId] ?: emptyList())
    }

    private fun playLive(ch: LiveStream) {
        startActivity(Intent(this, LiveActivity::class.java).putExtra(EXTRA_HOST, creds.host).putExtra(EXTRA_USERNAME, creds.username).putExtra(EXTRA_PASSWORD, creds.password)
            .putExtra("GO_STREAM", ch.streamId).putExtra("GO_CAT", ch.categoryId).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
        finish()
    }
}
