package com.iptv.player
import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import java.util.WeakHashMap

// Sound enhancement on the player's audio session: volume boost (off / +4 / +8 / +12 dB) and a sound profile
// (original / cinema / clear voice / music / deep bass) built from the system equalizer and bass boost.
// Effects do not apply while the sound is sent untouched to an AV receiver (passthrough).
object Boost {
    private val GAINS = intArrayOf(0, 400, 800, 1200)
    private class Fx(var le: LoudnessEnhancer?, var eq: Equalizer?, var bb: BassBoost?)
    private val map = WeakHashMap<ExoPlayer, Fx>()
    private fun prefs(c: Context) = c.getSharedPreferences("IPTV_PREFS", Context.MODE_PRIVATE)
    fun level(c: Context): Int = prefs(c).getInt("BOOST", 0).coerceIn(0, 3)
    fun profile(c: Context): Int = prefs(c).getInt("SOUND", 0).coerceIn(0, 4)

    fun attach(c: Context, exo: ExoPlayer) {
        val app = c.applicationContext
        exo.addListener(object : Player.Listener { override fun onAudioSessionIdChanged(audioSessionId: Int) { make(app, exo, audioSessionId) } })
        if (exo.audioSessionId != C.AUDIO_SESSION_ID_UNSET) make(app, exo, exo.audioSessionId)
    }

    private fun release(f: Fx?) {
        if (f == null) return
        try { f.le?.release() } catch (x: Exception) { }
        try { f.eq?.release() } catch (x: Exception) { }
        try { f.bb?.release() } catch (x: Exception) { }
    }

    private fun make(c: Context, exo: ExoPlayer, id: Int) {
        synchronized(map) {
            release(map.remove(exo))
            if (id == C.AUDIO_SESSION_ID_UNSET) return
            var le: LoudnessEnhancer? = null; var eq: Equalizer? = null; var bb: BassBoost? = null
            try { le = LoudnessEnhancer(id) } catch (x: Throwable) { }
            try { eq = Equalizer(0, id) } catch (x: Throwable) { }
            try { bb = BassBoost(0, id) } catch (x: Throwable) { }
            val f = Fx(le, eq, bb)
            map[exo] = f
            apply(f, level(c), profile(c))
        }
    }

    // gain in dB for a profile at a band centre frequency
    private fun gainDb(p: Int, hz: Float): Float = when (p) {
        1 -> if (hz < 150) 4f else if (hz < 500) 1.5f else if (hz < 3000) 0f else if (hz < 8000) 1.5f else 3f
        2 -> if (hz < 150) -3f else if (hz < 500) -1f else if (hz < 4000) 3.5f else if (hz < 8000) 1f else -1f
        3 -> if (hz < 150) 3f else if (hz < 500) 1f else if (hz < 3000) -0.5f else if (hz < 8000) 1.5f else 2.5f
        4 -> if (hz < 150) 6f else if (hz < 500) 3f else 0f
        else -> 0f
    }

    private fun apply(f: Fx, lvl: Int, prof: Int) {
        try { f.le?.let { if (lvl == 0) it.enabled = false else { it.setTargetGain(GAINS[lvl]); it.enabled = true } } } catch (x: Exception) { }
        try {
            f.eq?.let { e ->
                if (prof == 0) e.enabled = false
                else {
                    val range = e.bandLevelRange
                    for (b in 0 until e.numberOfBands.toInt()) {
                        val hz = e.getCenterFreq(b.toShort()) / 1000f
                        val mb = (gainDb(prof, hz) * 100).toInt().coerceIn(range[0].toInt(), range[1].toInt())
                        e.setBandLevel(b.toShort(), mb.toShort())
                    }
                    e.enabled = true
                }
            }
        } catch (x: Exception) { }
        try {
            f.bb?.let { b ->
                val s = if (prof == 1) 300 else if (prof == 4) 700 else 0
                if (s > 0 && b.strengthSupported) { b.setStrength(s.toShort()); b.enabled = true } else b.enabled = false
            }
        } catch (x: Exception) { }
    }

    private fun applyAll(c: Context) {
        val l = level(c); val p = profile(c)
        synchronized(map) { map.values.forEach { apply(it, l, p) } }
    }
    fun setLevel(c: Context, lvl: Int) { prefs(c).edit().putInt("BOOST", lvl).apply(); applyAll(c) }
    fun setProfile(c: Context, p: Int) { prefs(c).edit().putInt("SOUND", p).apply(); applyAll(c) }
}
