package com.iptv.player
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.os.Build
import android.util.Rational
import androidx.appcompat.app.AlertDialog

private val SPEEDS = floatArrayOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

fun showSpeed(a: PlayerActivity) {
    val p = a.player ?: return
    val cur = p.playbackParameters.speed
    val names = SPEEDS.map { if (it == 1f) a.getString(R.string.speed_normal) else "\u00D7" + it.toString().removeSuffix(".0") }.toTypedArray()
    val checked = SPEEDS.indexOfFirst { it == cur }.let { if (it < 0) 2 else it }
    AlertDialog.Builder(a).setTitle(a.getString(R.string.speed_title)).setSingleChoiceItems(names, checked) { d, w -> p.setPlaybackSpeed(SPEEDS[w]); d.dismiss() }.show()
}

fun pipSupported(a: PlayerActivity): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && a.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

fun enterPip(a: PlayerActivity) {
    if (!pipSupported(a) || a.isFinishing) return
    try {
        val size = a.player?.videoSize
        val ratio = if (size != null && size.width > 0 && size.height > 0) Rational(size.width, size.height) else Rational(16, 9)
        val ok = ratio.toFloat() in 0.42f..2.39f
        a.enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(if (ok) ratio else Rational(16, 9)).build())
    } catch (e: Exception) { }
}
