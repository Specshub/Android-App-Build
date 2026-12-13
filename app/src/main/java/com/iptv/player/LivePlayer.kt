package com.iptv.player
import android.view.View
import android.widget.Toast
import androidx.media3.common.*
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.iptv.player.data.model.LiveStream

fun initPlayer(a: LiveActivity) {
    val ds = mediaDataSource(15000, 15000)
    val lc = Zap.loadControl(a)
    val ext = androidx.media3.extractor.DefaultExtractorsFactory().setTsExtractorFlags(androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS)
    val rf = Decoders.factory(a)
    val exo = ExoPlayer.Builder(a, rf).setLoadControl(lc).setMediaSourceFactory(DefaultMediaSourceFactory(ds, ext)).build()
    // Stall watchdog: if a live channel stays in "buffering" for 7 s, silently re-prepare it (up to 2 times), then fall back to the normal error path.
    var stall = 0
    val watchdog = object : Runnable {
        override fun run() {
            if (a.player !== exo || exo.playbackState != Player.STATE_BUFFERING) return
            stall++
            if (stall <= 2) { exo.seekToDefaultPosition(); exo.prepare(); exo.playWhenReady = true; a.handler.postDelayed(this, 7000L) } else { stall = 0; onPlayError(a) }
        }
    }
    exo.addListener(object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) { stall = 0 }
        override fun onRenderedFirstFrame() { Zap.firstFrame(a) }
        override fun onPlaybackStateChanged(state: Int) {
            a.b.progress.visibility = if (state == Player.STATE_BUFFERING) View.VISIBLE else View.GONE
            a.handler.removeCallbacks(watchdog)
            if (state == Player.STATE_BUFFERING) a.handler.postDelayed(watchdog, 7000L)
            if (state == Player.STATE_READY) { a.retries = 0; stall = 0 }
        }
        override fun onPlayerError(error: PlaybackException) {
            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) { exo.seekToDefaultPosition(); exo.prepare(); exo.playWhenReady = true } else onPlayError(a)
        }
        override fun onVideoSizeChanged(v: VideoSize) { a.videoRatio = if (v.height > 0) v.width * v.pixelWidthHeightRatio / v.height else 0f; applyVideoMode(a) }
    })
    applyVideoMode(a)
    a.player = exo; a.b.playerView.player = exo; attachPlayerPrefs(exo, a.b.playerView); Boost.attach(a, exo)
    if (Zap.tunnel(a)) (exo.trackSelector as? androidx.media3.exoplayer.trackselection.DefaultTrackSelector)?.let { it.parameters = it.buildUponParameters().setTunnelingEnabled(true).build() }
}
fun releasePlayer(a: LiveActivity) { a.handler.removeCallbacksAndMessages(null); a.b.playerView.player = null; a.player?.release(); a.player = null }
fun startUrl(a: LiveActivity, u: String) { Zap.start(); a.url = u; a.b.progress.visibility = View.VISIBLE; a.player?.let { it.setMediaItem(MediaItem.fromUri(u)); it.prepare(); it.playWhenReady = true } }
fun playStream(a: LiveActivity, s: LiveStream) {
    if (a.current != null && a.current?.streamId != s.streamId) a.prev = a.current
    a.current = s; a.altTried = false; a.retries = 0; a.prefs.edit().putInt("LAST_LIVE_ID", s.streamId).apply(); a.chAdapter.select(s.streamId.toString()); loadEpg(a, s)
    startUrl(a, a.vm.buildStreamUrl(s.streamId, liveExt(a.vm.getCredentials()?.host ?: "")))
}
fun onPlayError(a: LiveActivity) {
    val s = a.current ?: return; val c = a.vm.getCredentials() ?: return
    if (!a.altTried) { a.altTried = true; startUrl(a, "${c.host.trimEnd('/')}/${c.username}/${c.password}/${s.streamId}.${liveExt(c.host)}"); return }
    if (a.retries < 3) {
        a.retries++
        // alternate between the main format and the other one (ts <-> m3u8) on retries 1 and 3; never for the built-in demo server
        val main = liveExt(c.host); val other = if (main == "ts") "m3u8" else "ts"; val ext = if (a.retries % 2 == 1 && !c.host.startsWith(DEMO_HOST)) other else main
        a.handler.postDelayed({ if (a.current?.streamId == s.streamId) startUrl(a, a.vm.buildStreamUrl(s.streamId, ext)) }, 2000L * a.retries); return
    }
    a.b.progress.visibility = View.GONE; Toast.makeText(a, a.getString(R.string.play_channel_fail), Toast.LENGTH_SHORT).show()
}
