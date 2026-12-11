package com.iptv.player
import android.app.PictureInPictureParams
import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.util.Rational

private val SPEEDS = floatArrayOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

fun showSpeed(a: PlayerActivity) {
    val p = a.player ?: return
    val cur = p.playbackParameters.speed
    val items = SPEEDS.map { sp ->
        PanelItem(if (sp == 1f) a.getString(R.string.speed_normal) else "\u00D7" + sp.toString().removeSuffix(".0"), Math.abs(sp - cur) < 0.01f) { p.setPlaybackSpeed(sp) }
    }
    showPanel(a, a.getString(R.string.speed_title), listOf(PanelSection(null, items)))
}

fun isTv(a: PlayerActivity): Boolean =
    a.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
        (a.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager)?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION

fun pipSupported(a: PlayerActivity): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !isTv(a) && a.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

fun enterPip(a: PlayerActivity) {
    if (!pipSupported(a) || a.isFinishing) return
    try {
        val size = a.player?.videoSize
        val ratio = if (size != null && size.width > 0 && size.height > 0) Rational(size.width, size.height) else Rational(16, 9)
        val ok = ratio.toFloat() in 0.42f..2.39f
        a.enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(if (ok) ratio else Rational(16, 9)).build())
    } catch (e: Exception) { }
}
