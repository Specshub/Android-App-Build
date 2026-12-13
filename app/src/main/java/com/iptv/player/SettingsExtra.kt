package com.iptv.player
import android.app.Activity
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

private fun look(src: TextView, dst: TextView) {
    src.background?.constantState?.newDrawable()?.let { dst.background = it }
    dst.setPadding(src.paddingLeft, src.paddingTop, src.paddingRight, src.paddingBottom)
    dst.gravity = src.gravity; dst.setTextColor(src.currentTextColor); dst.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, src.textSize)
    dst.isClickable = true; dst.isFocusable = true
}

private fun newPin(a: Activity, done: () -> Unit) {
    askPin(a, a.getString(R.string.x_pin_new)) { p1 ->
        askPin(a, a.getString(R.string.x_pin_confirm)) { p2 ->
            if (p1 == p2) { Guard.setPin(a, p1); Toast.makeText(a, a.getString(R.string.x_pin_saved), Toast.LENGTH_SHORT).show(); done(); true }
            else { Toast.makeText(a, a.getString(R.string.x_pin_mismatch), Toast.LENGTH_SHORT).show(); false }
        }
        true
    }
}

// A 4th settings tab ("Advanced") built in code, so the existing layout file is not touched.
fun buildAdvancedTab(a: SettingsActivity) {
    val dp = a.resources.displayMetrics.density
    val prefs = a.getSharedPreferences("IPTV_PREFS", Context.MODE_PRIVATE)
    val side = a.b.tabPlayer.parent as ViewGroup
    val tab = TextView(a); look(a.b.tabPlayer, tab); tab.text = a.getString(R.string.x_set_advanced)
    side.addView(tab, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    val col = LinearLayout(a); col.orientation = LinearLayout.VERTICAL
    val sc = ScrollView(a); sc.addView(col); sc.visibility = View.GONE
    (a.b.panePlayer.parent as ViewGroup).addView(sc, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    a.extraTab = tab; a.extraPane = sc; tab.setOnClickListener { showPane(a, 3) }

    fun head(res: Int) {
        val h = TextView(a); h.text = a.getString(res); h.setTextColor(0xFFE0A81E.toInt()); h.textSize = 15f
        h.setPadding((8 * dp).toInt(), (14 * dp).toInt(), (8 * dp).toInt(), (6 * dp).toInt()); col.addView(h)
    }
    fun row(label: Int, value: () -> String, click: (() -> Unit) -> Unit) {
        val t = TextView(a); look(a.b.btnTheme, t)
        fun upd() { val v = value(); t.text = a.getString(label) + (if (v.isEmpty()) "" else "   ›   " + v) }
        upd(); t.setOnClickListener { click { upd() } }
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); lp.bottomMargin = (6 * dp).toInt()
        col.addView(t, lp)
    }
    fun choose(title: Int, labels: List<String>, cur: Int, set: (Int) -> Unit, refresh: () -> Unit) {
        showPanel(a, a.getString(title), listOf(PanelSection(null, labels.mapIndexed { i, s -> PanelItem(s, i == cur) { set(i); refresh() } })))
    }
    fun strs(vararg ids: Int): List<String> = ids.map { a.getString(it) }
    fun onOff(b: Boolean) = a.getString(if (b) R.string.x_on else R.string.x_off)

    head(R.string.x_sec_parental)
    row(R.string.x_pin_label, { onOff(Guard.hasPin(a)) }) { refresh ->
        if (!Guard.hasPin(a)) newPin(a) { refresh() }
        else showPanel(a, a.getString(R.string.x_pin_label), listOf(PanelSection(null, listOf(
            PanelItem(a.getString(R.string.x_pin_change), false) { Guard.require(a) { newPin(a) { refresh() } } },
            PanelItem(a.getString(R.string.x_pin_disable), false) { Guard.require(a) { Guard.clearPin(a); Toast.makeText(a, a.getString(R.string.x_pin_removed), Toast.LENGTH_SHORT).show(); refresh() } }))))
    }
    row(R.string.x_lock_adult, { onOff(CatStore.adultAuto(a)) }) { refresh ->
        if (CatStore.adultAuto(a)) Guard.require(a) { CatStore.setAdultAuto(a, false); refresh() } else { CatStore.setAdultAuto(a, true); refresh() }
    }
    row(R.string.x_unprotect_all, { "" }) { _ ->
        Guard.require(a) { CatStore.clearHidden(a); Toast.makeText(a, a.getString(R.string.x_done), Toast.LENGTH_SHORT).show() }
    }

    head(R.string.x_sec_network)
    val dohNames = strs(R.string.x_doh_off, R.string.x_doh_cf, R.string.x_doh_gg)
    row(R.string.x_doh_label, { dohNames[AppCfg.dohMode.coerceIn(0, 2)] }) { refresh ->
        choose(R.string.x_doh_label, dohNames, AppCfg.dohMode, { i -> AppCfg.dohMode = i; prefs.edit().putInt("DOH", i).apply() }, refresh)
    }

    head(R.string.x_sec_video)
    val afrNames = strs(R.string.x_afr_off, R.string.x_afr_auto, R.string.x_afr_full)
    row(R.string.x_afr_label, { afrNames[AppCfg.afrMode.coerceIn(0, 2)] }) { refresh ->
        choose(R.string.x_afr_label, afrNames, AppCfg.afrMode, { i -> AppCfg.afrMode = i; prefs.edit().putInt("AFR", i).apply() }, refresh)
    }
    fun hoursText(h: Int) = if (h == 0) "0" else (if (h > 0) "+" else "") + h + " " + a.getString(R.string.x_h)
    row(R.string.x_epg_off_label, { hoursText(AppCfg.epgOffsetH) }) { refresh ->
        val labels = (-12..12).map { hoursText(it) }
        choose(R.string.x_epg_off_label, labels, AppCfg.epgOffsetH + 12, { i -> AppCfg.epgOffsetH = i - 12; prefs.edit().putInt("EPG_OFF", i - 12).apply() }, refresh)
    }

    head(R.string.x_sec_speed)
    val zapNames = strs(R.string.x_zap_fast, R.string.x_zap_bal, R.string.x_zap_stable)
    row(R.string.x_zap_label, { zapNames[Zap.mode(a)] }) { refresh ->
        choose(R.string.x_zap_label, zapNames, Zap.mode(a), { i -> Zap.setMode(a, i) }, refresh)
    }
    row(R.string.x_zap_show, { onOff(Zap.show(a)) }) { refresh -> Zap.setShow(a, !Zap.show(a)); refresh() }
    row(R.string.x_tun_label, { onOff(Zap.tunnel(a)) }) { refresh -> Zap.setTunnel(a, !Zap.tunnel(a)); refresh() }

    head(R.string.x_sec_audio)
    val sndNames = strs(R.string.x_snd_off, R.string.x_snd_movie, R.string.x_snd_voice, R.string.x_snd_music, R.string.x_snd_bass)
    row(R.string.x_sec_sound, { sndNames[Boost.profile(a)] }) { refresh ->
        choose(R.string.x_sec_sound, sndNames, Boost.profile(a), { i -> Boost.setProfile(a, i) }, refresh)
    }
    val boostNames = strs(R.string.x_boost_off, R.string.x_boost_low, R.string.x_boost_mid, R.string.x_boost_high)
    row(R.string.x_boost_label, { boostNames[Boost.level(a)] }) { refresh ->
        choose(R.string.x_boost_label, boostNames, Boost.level(a), { i -> Boost.setLevel(a, i) }, refresh)
    }
    val decNames = strs(R.string.x_dec_auto, R.string.x_dec_off)
    row(R.string.x_dec_label, { decNames[Decoders.mode(a)] + (if (Decoders.available()) "" else "  (" + a.getString(R.string.x_dec_na) + ")") }) { refresh ->
        choose(R.string.x_dec_label, decNames, Decoders.mode(a), { i -> Decoders.setMode(a, i) }, refresh)
    }

    head(R.string.x_sec_subs)
    fun subRow(label: Int, key: String, names: List<String>) {
        row(label, { names[prefs.getInt(key, if (key == "SUB_SIZE") 1 else 0).coerceIn(0, names.size - 1)] }) { refresh ->
            choose(label, names, prefs.getInt(key, if (key == "SUB_SIZE") 1 else 0), { i -> prefs.edit().putInt(key, i).apply() }, refresh)
        }
    }
    subRow(R.string.x_sub_size, "SUB_SIZE", strs(R.string.x_sz_small, R.string.x_sz_medium, R.string.x_sz_large, R.string.x_sz_xlarge))
    subRow(R.string.x_sub_color, "SUB_COLOR", strs(R.string.x_col_white, R.string.x_col_yellow, R.string.x_col_cyan, R.string.x_col_green))
    subRow(R.string.x_sub_bg, "SUB_BG", strs(R.string.x_bg_none, R.string.x_bg_semi, R.string.x_bg_black))
}
