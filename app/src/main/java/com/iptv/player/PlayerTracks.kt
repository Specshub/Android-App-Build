package com.iptv.player
import android.widget.Toast
import androidx.media3.common.C
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import java.util.Locale

fun showTracks(a: PlayerActivity) {
    val p = a.player ?: return
    val groups = p.currentTracks.groups
    val audio = groups.filter { it.type == C.TRACK_TYPE_AUDIO }
    val text = groups.filter { it.type == C.TRACK_TYPE_TEXT }
    fun label(g: Tracks.Group, i: Int): String {
        val f = g.getTrackFormat(i)
        val lang = f.language?.takeIf { it != "und" }?.let { Locale(it).displayLanguage }
        return f.label ?: lang ?: a.getString(R.string.track_n, i + 1)
    }
    fun pick(g: Tracks.Group, i: Int) {
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setTrackTypeDisabled(g.type, false).setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, i)).build()
    }
    val sections = mutableListOf<PanelSection>()
    if (audio.isNotEmpty()) {
        val items = mutableListOf<PanelItem>()
        for (g in audio) for (i in 0 until g.length) items.add(PanelItem(label(g, i), g.isTrackSelected(i)) { pick(g, i) })
        sections.add(PanelSection(a.getString(R.string.sec_audio), items))
    }
    val sndNames = listOf(R.string.x_snd_off, R.string.x_snd_movie, R.string.x_snd_voice, R.string.x_snd_music, R.string.x_snd_bass).map { a.getString(it) }
    sections.add(PanelSection(a.getString(R.string.x_sec_sound), sndNames.mapIndexed { i, s -> PanelItem(s, Boost.profile(a) == i) { Boost.setProfile(a, i); Toast.makeText(a, s, Toast.LENGTH_SHORT).show() } }))
    val boostNames = listOf(R.string.x_boost_off, R.string.x_boost_low, R.string.x_boost_mid, R.string.x_boost_high).map { a.getString(it) }
    sections.add(PanelSection(a.getString(R.string.x_sec_boost), boostNames.mapIndexed { i, s -> PanelItem(s, Boost.level(a) == i) { Boost.setLevel(a, i); Toast.makeText(a, s, Toast.LENGTH_SHORT).show() } }))
    val subs = mutableListOf<PanelItem>()
    for (g in text) for (i in 0 until g.length) subs.add(PanelItem(label(g, i), g.isTrackSelected(i)) { pick(g, i) })
    if (text.isNotEmpty()) {
        val off = text.none { it.isSelected }
        subs.add(PanelItem(a.getString(R.string.sub_off), off) { p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build() })
    }
    subs.add(PanelItem("🌐  " + a.getString(R.string.x_os_search), false) { showOnlineSubs(a) })
    sections.add(PanelSection(a.getString(R.string.sec_subs), subs))
    if (osActive(a)) {
        sections.add(PanelSection(a.getString(R.string.x_os_delay_title, delayText(OsState.offMs)), listOf(
            PanelItem(a.getString(R.string.x_os_earlier), false) { shiftOnlineSub(a, -500L) },
            PanelItem(a.getString(R.string.x_os_later), false) { shiftOnlineSub(a, 500L) },
            PanelItem(a.getString(R.string.x_os_reset), false) { shiftOnlineSub(a, null) })))
    }
    showPanel(a, a.getString(R.string.tracks_title), sections)
}
