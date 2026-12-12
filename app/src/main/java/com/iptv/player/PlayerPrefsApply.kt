package com.iptv.player
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.view.Surface
import android.view.SurfaceView
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView

// Called right after a player is created: frame-rate matching + subtitle look.
fun attachPlayerPrefs(exo: ExoPlayer, pv: PlayerView) {
    val full = AppCfg.afrMode == 2 && Build.VERSION.SDK_INT >= 31
    exo.setVideoChangeFrameRateStrategy(if (AppCfg.afrMode == 0 || full) C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF else C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS)
    if (full) exo.addListener(object : Player.Listener { override fun onRenderedFirstFrame() { matchFrameRate(exo, pv) } })
    applySubStyle(pv)
}

private fun matchFrameRate(exo: ExoPlayer, pv: PlayerView) {
    if (Build.VERSION.SDK_INT < 31) return
    val fr = exo.videoFormat?.frameRate ?: return
    if (fr <= 0f) return
    val sv = pv.videoSurfaceView as? SurfaceView ?: return
    val s = sv.holder.surface
    if (!s.isValid) return
    try { s.setFrameRate(fr, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE, Surface.CHANGE_FRAME_RATE_ALWAYS) } catch (e: Exception) { }
}

fun applySubStyle(pv: PlayerView) {
    val sv = pv.subtitleView ?: return
    val p = pv.context.getSharedPreferences("IPTV_PREFS", Context.MODE_PRIVATE)
    val size = floatArrayOf(0.8f, 1f, 1.3f, 1.7f)[p.getInt("SUB_SIZE", 1).coerceIn(0, 3)]
    val fg = intArrayOf(Color.WHITE, 0xFFFFEB3B.toInt(), 0xFF4DD0E1.toInt(), 0xFF69F0AE.toInt())[p.getInt("SUB_COLOR", 0).coerceIn(0, 3)]
    val bg = intArrayOf(Color.TRANSPARENT, 0x99000000.toInt(), Color.BLACK)[p.getInt("SUB_BG", 0).coerceIn(0, 2)]
    sv.setApplyEmbeddedStyles(false)
    sv.setApplyEmbeddedFontSizes(false)
    sv.setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * size)
    sv.setStyle(CaptionStyleCompat(fg, bg, Color.TRANSPARENT, CaptionStyleCompat.EDGE_TYPE_OUTLINE, Color.BLACK, null))
}
