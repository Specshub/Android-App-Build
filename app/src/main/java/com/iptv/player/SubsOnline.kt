package com.iptv.player
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import kotlinx.coroutines.launch
import java.util.Locale

private val LANGS = listOf("العربية" to "ar", "English" to "en", "Français" to "fr", "Español" to "es", "Türkçe" to "tr", "فارسی" to "fa", "Deutsch" to "de", "Português" to "pt-br,pt-pt", "Русский" to "ru", "Italiano" to "it")

fun cleanTitle(t: String): String {
    var s = t.replace(Regex("\\[[^\\]]*\\]|\\([^)]*\\)"), " ")
    s = s.replace(Regex("^[A-Za-z]{2,4}\\s*[|:]\\s*"), "")
    s = s.replace(Regex("(?i)\\b(2160p|1080p|720p|480p|4k|uhd|fhd|hd|web-?dl|bluray|x264|x265|hevc)\\b"), " ")
    return s.replace(Regex("[._]+"), " ").replace(Regex("\\s+"), " ").trim()
}

private fun toast(a: PlayerActivity, id: Int) { Toast.makeText(a, a.getString(id), Toast.LENGTH_SHORT).show() }
private fun errToast(a: PlayerActivity, e: String) = toast(a, when (e) { "quota" -> R.string.x_os_quota; "net" -> R.string.x_os_error; else -> R.string.x_os_fail })

fun showOnlineSubs(a: PlayerActivity) {
    askText(a, a.getString(R.string.x_os_query), cleanTitle(a.streamTitle)) { q -> if (q.isNotBlank()) pickLang(a, q.trim()) }
}

private fun pickLang(a: PlayerActivity, q: String) {
    val saved = a.prefs.getString("OS_LANG", if (Locale.getDefault().language == "ar") "ar" else "en")
    val items = LANGS.map { (name, code) -> PanelItem(name, code == saved) { a.prefs.edit().putString("OS_LANG", code).apply(); search(a, q, code, name) } }
    showPanel(a, a.getString(R.string.x_os_lang), listOf(PanelSection(null, items)))
}

private fun search(a: PlayerActivity, q: String, code: String, langName: String) {
    toast(a, R.string.x_os_searching)
    a.lifecycleScope.launch {
        val (hits, err) = OpenSubs.search(q, code)
        if (err != null) { errToast(a, err); return@launch }
        if (hits.isEmpty()) { toast(a, R.string.x_os_none); return@launch }
        val items = hits.map { h -> PanelItem((if (h.hi) "♿ " else "") + h.release + "   ·   ↓" + h.downloads, false) { fetch(a, h, langName) } }
        showPanel(a, a.getString(R.string.x_os_results), listOf(PanelSection(null, items)))
    }
}

private fun fetch(a: PlayerActivity, h: SubHit, langName: String) {
    toast(a, R.string.x_os_downloading)
    a.lifecycleScope.launch {
        val (f, err) = OpenSubs.download(a, h)
        if (f == null) { errToast(a, err ?: "fail"); return@launch }
        OsState.url = a.streamUrl; OsState.base = f; OsState.label = langName + " · online"; OsState.lang = h.lang.ifBlank { null }; OsState.offMs = 0L
        loadOnlineSub(a)
        toast(a, R.string.x_os_loaded)
    }
}

// (Re)loads the online subtitle (with its current delay) into the player, keeping the position and play state.
fun loadOnlineSub(a: PlayerActivity) {
    val p = a.player ?: return
    val base = OsState.base ?: return
    val f = OpenSubs.shifted(base, OsState.offMs)
    val pos = p.currentPosition; val play = p.playWhenReady
    val label = OsState.label
    val cfg = MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(f)).setMimeType(MimeTypes.APPLICATION_SUBRIP)
        .setLanguage(OsState.lang).setLabel(label).setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()
    p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).build()
    p.setMediaItem(MediaItem.Builder().setUri(a.streamUrl).setSubtitleConfigurations(listOf(cfg)).build(), pos)
    p.prepare(); p.playWhenReady = play
    p.addListener(object : Player.Listener {
        override fun onTracksChanged(tracks: Tracks) {
            for (g in tracks.groups) {
                if (g.type != C.TRACK_TYPE_TEXT) continue
                for (i in 0 until g.length) {
                    if (g.getTrackFormat(i).label == label) {
                        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, i)).build()
                        p.removeListener(this)
                        return
                    }
                }
            }
        }
    })
}

fun osActive(a: PlayerActivity): Boolean = OsState.base != null && OsState.url == a.streamUrl

fun shiftOnlineSub(a: PlayerActivity, deltaMs: Long?) {
    OsState.offMs = if (deltaMs == null) 0L else OsState.offMs + deltaMs
    loadOnlineSub(a)
    Toast.makeText(a, a.getString(R.string.x_os_delay, delayText(OsState.offMs)), Toast.LENGTH_SHORT).show()
}

fun delayText(ms: Long): String = (if (ms > 0) "+" else "") + String.format(Locale.US, "%.1f", ms / 1000.0)
