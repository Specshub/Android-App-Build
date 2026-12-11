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
    if (audio.isEmpty() && text.isEmpty()) { Toast.makeText(a, a.getString(R.string.no_tracks), Toast.LENGTH_SHORT).show(); return }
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
    if (text.isNotEmpty()) {
        val items = mutableListOf<PanelItem>()
        for (g in text) for (i in 0 until g.length) items.add(PanelItem(label(g, i), g.isTrackSelected(i)) { pick(g, i) })
        val off = text.none { it.isSelected }
        items.add(PanelItem(a.getString(R.string.sub_off), off) { p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build() })
        sections.add(PanelSection(a.getString(R.string.sec_subs), items))
    }
    showPanel(a, a.getString(R.string.tracks_title), sections)
}
