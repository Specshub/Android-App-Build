package com.iptv.player
import android.content.Context
import androidx.media3.exoplayer.DefaultRenderersFactory

// Software (FFmpeg) decoders as a fallback after the device's own hardware decoders (AC3 / E-AC3 / DTS / TrueHD audio and some video).
// The FFmpeg library is optional: when it is not part of the build, this returns the normal renderers factory and nothing changes.
object Decoders {
    private const val CLS = "io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory"
    private fun prefs(c: Context) = c.getSharedPreferences("IPTV_PREFS", Context.MODE_PRIVATE)
    fun mode(c: Context): Int = prefs(c).getInt("SWDEC", 0).coerceIn(0, 1)
    fun setMode(c: Context, m: Int) { prefs(c).edit().putInt("SWDEC", m).apply() }
    fun available(): Boolean = try { Class.forName(CLS); true } catch (x: Throwable) { false }

    fun factory(c: Context): DefaultRenderersFactory {
        if (mode(c) == 0) {
            try {
                val f = Class.forName(CLS).getConstructor(Context::class.java).newInstance(c) as DefaultRenderersFactory
                f.setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
                f.setEnableDecoderFallback(true)
                return f
            } catch (x: Throwable) { }
        }
        return DefaultRenderersFactory(c).setEnableDecoderFallback(true)
    }
}
