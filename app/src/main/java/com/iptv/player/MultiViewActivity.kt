package com.iptv.player
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.iptv.player.data.model.LiveStream
import com.iptv.player.data.model.LoginCredentials
import com.iptv.player.data.model.Resource

class MvCell(val box: FrameLayout, val pv: PlayerView, val label: TextView, val hint: TextView) {
    var ch: LiveStream? = null
    var player: ExoPlayer? = null
}

// Several live channels at once (2 side by side, or 2x2). Sound follows focus; OK on a screen maximizes it; MENU opens the screen menu.
class MultiViewActivity : AppCompatActivity() {
    private val vm: MainViewModel by viewModels()
    private val cells = mutableListOf<MvCell>()
    private lateinit var host: LinearLayout
    private var mode = 2
    private var maxi: MvCell? = null
    private var waiting: MvCell? = null
    private var waitingTitle = ""
    private var started = false
    private var d = 1f
    private fun px(v: Int) = (v * d).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        d = resources.displayMetrics.density
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        vm.setCredentials(LoginCredentials(intent.getStringExtra(EXTRA_HOST) ?: "", intent.getStringExtra(EXTRA_USERNAME) ?: "", intent.getStringExtra(EXTRA_PASSWORD) ?: ""))
        host = LinearLayout(this); host.orientation = LinearLayout.VERTICAL; host.setBackgroundColor(Color.BLACK)
        setContentView(host)
        vm.liveStreams.observe(this) { r ->
            val c = waiting
            if (r is Resource.Success && c != null) { waiting = null; showChannels(c, r.data, waitingTitle) }
            else if (r is Resource.Error && c != null) { waiting = null; Toast.makeText(this, r.message, Toast.LENGTH_SHORT).show() }
        }
        vm.loadLiveCategories()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { val m = maxi; if (m != null) toggleMax(m) else finish() }
        })
        build(2)
    }

    override fun onStart() { super.onStart(); started = true; cells.forEach { if (it.ch != null) startCell(it) }; applyAudio(cells.firstOrNull { it.box.isFocused }) }
    override fun onStop() { super.onStop(); started = false; cells.forEach { releaseCell(it) } }

    private fun ring(): StateListDrawable {
        val hi = GradientDrawable(); hi.setColor(Color.TRANSPARENT); hi.setStroke(px(3), Color.parseColor("#F5C842"))
        val s = StateListDrawable(); s.addState(intArrayOf(android.R.attr.state_focused), hi); s.addState(intArrayOf(), android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)); return s
    }

    private fun makeCell(): MvCell {
        val box = FrameLayout(this); box.setBackgroundColor(Color.parseColor("#111114")); box.isFocusable = true; box.isClickable = true; box.foreground = ring()
        val pv = PlayerView(this); pv.useController = false; pv.isFocusable = false; pv.isFocusableInTouchMode = false
        box.addView(pv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val hint = TextView(this); hint.text = getString(R.string.x_mv_hint); hint.setTextColor(0x99FFFFFF.toInt()); hint.gravity = Gravity.CENTER; hint.textSize = 15f
        box.addView(hint, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val label = TextView(this); label.setTextColor(Color.WHITE); label.textSize = 13f; label.setBackgroundColor(0x99000000.toInt()); label.setPadding(px(8), px(3), px(8), px(3)); label.visibility = View.GONE
        val llp = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT); llp.gravity = Gravity.BOTTOM or Gravity.START; llp.setMargins(px(6), 0, 0, px(6))
        box.addView(label, llp)
        val c = MvCell(box, pv, label, hint)
        box.setOnClickListener { if (c.ch == null) pickChannel(c) else toggleMax(c) }
        box.setOnLongClickListener { cellMenu(c); true }
        box.setOnFocusChangeListener { _, f -> if (f) applyAudio(c) }
        return c
    }

    private fun build(n: Int) {
        val keep = cells.map { it.ch }
        cells.forEach { releaseCell(it) }
        cells.clear(); host.removeAllViews(); maxi = null; mode = n
        val rowCount = if (n <= 2) 1 else 2
        for (r in 0 until rowCount) {
            val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
            host.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            for (k in 0 until 2) {
                val c = makeCell(); cells.add(c)
                val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f); lp.setMargins(px(2), px(2), px(2), px(2))
                row.addView(c.box, lp)
            }
        }
        keep.forEachIndexed { i, ch -> if (i < cells.size && ch != null) { cells[i].ch = ch } }
        cells.forEach { if (it.ch != null && started) startCell(it) else if (it.ch != null) showLabel(it) }
        host.post { cells.firstOrNull()?.box?.requestFocus() }
    }

    private fun showLabel(c: MvCell) { val ch = c.ch ?: return; c.label.text = CatStore.chName(this, ch.streamId, nm(ch.name)); c.label.visibility = View.VISIBLE; c.hint.visibility = View.GONE }

    private fun startCell(c: MvCell) {
        val ch = c.ch ?: return
        releaseCell(c); showLabel(c)
        val lc = DefaultLoadControl.Builder().setBufferDurationsMs(4000, 15000, 1000, 2000).build()
        val exo = ExoPlayer.Builder(this, DefaultRenderersFactory(this).setEnableDecoderFallback(true)).setLoadControl(lc)
            .setMediaSourceFactory(DefaultMediaSourceFactory(mediaDataSource(15000, 15000))).build()
        if (mode >= 4) exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon().setMaxVideoSize(1280, 720).build()
        exo.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) { c.label.text = c.label.text.toString().removeSuffix(" ⚠") + " ⚠" }
        })
        c.player = exo; c.pv.player = exo
        exo.setMediaItem(MediaItem.fromUri(vm.buildStreamUrl(ch.streamId, liveExt(vm.getCredentials()?.host ?: ""))))
        exo.volume = if (c.box.isFocused) 1f else 0f
        exo.prepare(); exo.playWhenReady = true
    }

    private fun releaseCell(c: MvCell) { c.pv.player = null; c.player?.release(); c.player = null }
    private fun applyAudio(focus: MvCell?) { cells.forEach { it.player?.volume = if (it === focus) 1f else 0f } }

    private fun toggleMax(c: MvCell) {
        if (maxi === c) { maxi = null; cells.forEach { it.box.visibility = View.VISIBLE } }
        else { maxi = c; cells.forEach { it.box.visibility = if (it === c) View.VISIBLE else View.GONE } }
        for (i in 0 until host.childCount) { val row = host.getChildAt(i) as ViewGroup; row.visibility = if ((0 until row.childCount).any { row.getChildAt(it).visibility == View.VISIBLE }) View.VISIBLE else View.GONE }
        c.box.requestFocus()
    }

    private fun cellMenu(c: MvCell) {
        val items = mutableListOf<PanelItem>()
        items.add(PanelItem(getString(R.string.x_mv_change), false) { pickChannel(c) })
        if (c.ch != null) items.add(PanelItem(getString(R.string.x_mv_close), false) { releaseCell(c); c.ch = null; c.label.visibility = View.GONE; c.hint.visibility = View.VISIBLE })
        items.add(PanelItem(getString(R.string.x_mv_l2), mode == 2) { if (mode != 2) build(2) })
        items.add(PanelItem(getString(R.string.x_mv_l4), mode == 4) { if (mode != 4) build(4) })
        showPanel(this, getString(R.string.x_nav_multi), listOf(PanelSection(null, items)))
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU) { (cells.firstOrNull { it.box.isFocused } ?: cells.first()).let { cellMenu(it) }; return true }
        return super.onKeyDown(keyCode, event)
    }

    // ---- channel picking: favorites or a category, then a channel ----
    private fun pickChannel(c: MvCell) {
        val v = vm.liveCategories.value
        val cats = if (v is Resource.Success) v.data else null
        if (cats == null) { vm.loadLiveCategories(); Toast.makeText(this, getString(R.string.x_mv_loading), Toast.LENGTH_SHORT).show(); return }
        val rows = CatStore.apply(this, "live", cats.map { Row(nm(it.categoryId), nm(it.categoryName)) }, false).filter { it.id != PROT }
        val items = mutableListOf<PanelItem>()
        items.add(PanelItem("★ " + getString(R.string.cat_fav), false) { showChannels(c, FavoritesManager.getFavorites(this), getString(R.string.cat_fav)) })
        for (r in rows) items.add(PanelItem(r.title, false) {
            waiting = c; waitingTitle = r.title; vm.loadLiveStreams(r.id)
            Toast.makeText(this, getString(R.string.x_mv_loading), Toast.LENGTH_SHORT).show()
        })
        showPanel(this, getString(R.string.x_mv_pick), listOf(PanelSection(null, items)))
    }

    private fun showChannels(c: MvCell, list: List<LiveStream>, title: String) {
        if (list.isEmpty()) { Toast.makeText(this, getString(R.string.epg_none), Toast.LENGTH_SHORT).show(); return }
        val items = list.take(400).map { s -> PanelItem(CatStore.chName(this, s.streamId, nm(s.name)), c.ch?.streamId == s.streamId) { assign(c, s) } }
        showPanel(this, title, listOf(PanelSection(null, items)))
    }

    private fun assign(c: MvCell, s: LiveStream) {
        c.ch = s
        if (started) startCell(c) else showLabel(c)
        applyAudio(cells.firstOrNull { it.box.isFocused } ?: c)
    }
}
