package com.iptv.player
import android.view.View
import android.widget.Toast
import androidx.media3.common.*
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory

@Suppress("DEPRECATION")
fun hidePlayerBars(a: PlayerActivity) { a.window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY }
fun initializePlayer(a: PlayerActivity) {
    if (a.streamUrl.isEmpty()) { showError(a, a.getString(R.string.link_missing)); return }
    val ds = mediaDataSource(15000, 20000)
    val lc = DefaultLoadControl.Builder().setBufferDurationsMs(30000, 120000, 1500, 3000).build()
    val rf = Decoders.factory(a)
    val exo = ExoPlayer.Builder(a, rf).setLoadControl(lc).setMediaSourceFactory(DefaultMediaSourceFactory(androidx.media3.datasource.DefaultDataSource.Factory(a, ds))).build()
    a.player = exo; a.binding.playerView.player = exo; attachPlayerPrefs(exo, a.binding.playerView); Boost.attach(a, exo)
    if (Zap.tunnel(a)) (exo.trackSelector as? androidx.media3.exoplayer.trackselection.DefaultTrackSelector)?.let { it.parameters = it.buildUponParameters().setTunnelingEnabled(true).build() }
    exo.setMediaItem(MediaItem.fromUri(a.streamUrl))
    val pos = a.intent.getLongExtra("START_POS", 0L).takeIf { it > 0 } ?: a.prefs.getLong(posKey(a), 0L); if (pos > 0) exo.seekTo(pos)
    exo.prepare(); exo.playWhenReady = true
    exo.addListener(object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
            val net = error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED || error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT || error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED
            if (net && a.retries < 3 && a.player === exo) {
                a.retries++
                val pos = exo.currentPosition
                a.binding.progressBar.visibility = View.VISIBLE
                Toast.makeText(a, a.getString(R.string.reconnecting), Toast.LENGTH_SHORT).show()
                a.binding.playerView.postDelayed({
                    if (a.player === exo && !a.isFinishing && !a.isDestroyed) { exo.setMediaItem(MediaItem.fromUri(a.streamUrl), pos); exo.prepare(); exo.playWhenReady = true }
                }, 2000L * a.retries)
                return
            }
            showError(a, a.getString(R.string.video_fail, error.errorCodeName))
        }
        override fun onPlaybackStateChanged(s: Int) {
            when (s) { Player.STATE_BUFFERING -> a.binding.progressBar.visibility = View.VISIBLE; Player.STATE_READY -> { a.binding.progressBar.visibility = View.GONE; a.retries = 0 }
                Player.STATE_ENDED -> { val d = exo.duration; a.watch?.let { if (d > 0) wsSave(a, it.copy(pos = d, dur = d, ts = System.currentTimeMillis())) }; a.prefs.edit().remove(posKey(a)).apply(); if (!playNextEpisode(a)) a.finish() } else -> {} }
        }
    })
}
