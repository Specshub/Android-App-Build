package com.iptv.player
import android.content.Context
import android.media.audiofx.LoudnessEnhancer
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import java.util.WeakHashMap

// Volume boost for quiet content: a LoudnessEnhancer on the player's audio session (off / +4 / +8 / +12 dB).
object Boost {
    private val GAINS = intArrayOf(0, 400, 800, 1200)
    private val map = WeakHashMap<ExoPlayer, LoudnessEnhancer>()
    private fun prefs(c: Context) = c.getSharedPreferences("IPTV_PREFS", Context.MODE_PRIVATE)
    fun level(c: Context): Int = prefs(c).getInt("BOOST", 0).coerceIn(0, 3)

    fun attach(c: Context, exo: ExoPlayer) {
        val app = c.applicationContext
        exo.addListener(object : Player.Listener { override fun onAudioSessionIdChanged(audioSessionId: Int) { make(app, exo, audioSessionId) } })
        if (exo.audioSessionId != C.AUDIO_SESSION_ID_UNSET) make(app, exo, exo.audioSessionId)
    }

    private fun make(c: Context, exo: ExoPlayer, id: Int) {
        synchronized(map) {
            try { map.remove(exo)?.release() } catch (x: Exception) { }
            if (id == C.AUDIO_SESSION_ID_UNSET) return
            try { val le = LoudnessEnhancer(id); map[exo] = le; applyGain(le, level(c)) } catch (x: Throwable) { }
        }
    }

    private fun applyGain(le: LoudnessEnhancer, lvl: Int) {
        try { if (lvl == 0) le.enabled = false else { le.setTargetGain(GAINS[lvl]); le.enabled = true } } catch (x: Exception) { }
    }

    fun setLevel(c: Context, lvl: Int) {
        prefs(c).edit().putInt("BOOST", lvl).apply()
        synchronized(map) { map.values.forEach { applyGain(it, lvl) } }
    }
}
