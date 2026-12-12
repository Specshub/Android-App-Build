package com.iptv.player
import android.content.Context
import androidx.media3.exoplayer.DefaultRenderersFactory

// Software (FFmpeg) audio decoders, used only when the device's own decoder cannot play a format (AC3 / E-AC3 / DTS / TrueHD ...).
// The official Media3 FFmpeg extension is optional: if its AAR is not part of the build, nothing changes.
object Decoders {
    private const val CLS = "androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer"
    private fun prefs(c: Context) = c.getSharedPreferences("IPTV_PREFS", Context.MODE_PRIVATE)
    fun mode(c: Context): Int = prefs(c).getInt("SWDEC", 0).coerceIn(0, 1)
    fun setMode(c: Context, m: Int) { prefs(c).edit().putInt("SWDEC", m).apply() }
    fun available(): Boolean = try { Class.forName(CLS); true } catch (x: Throwable) { false }

    fun factory(c: Context): DefaultRenderersFactory {
        val f = DefaultRenderersFactory(c).setEnableDecoderFallback(true)
        if (mode(c) == 0) f.setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
        return f
    }
}
