package com.muyeon.app.ui.portfolio

import android.content.Context
import android.net.Uri
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import coil3.compose.AsyncImage
import com.muyeon.app.ui.common.fadeAlpha
import com.muyeon.domain.model.video.PortfolioVideo
import com.muyeon.domain.model.video.VideoBox
import com.muyeon.domain.model.video.VideoGeometry
import kotlin.math.roundToInt

/** 부모 안 [b](dp) 자리에 정확히 그 크기로 놓는다(부모보다 커도 된다 — 넘친 곳은 부모가 자른다). */
internal fun Modifier.placeAt(b: VideoBox): Modifier = layout { m, c ->
    val p = m.measure(Constraints.fixed((b.width * density).roundToInt().coerceAtLeast(1), (b.height * density).roundToInt().coerceAtLeast(1)))
    layout(c.maxWidth, c.maxHeight) { p.place((b.left * density).roundToInt(), (b.top * density).roundToInt()) }
}

/** 화면에 붙은 동안만 사는 재생기 — 화면이 사라지면 반드시 놓는다(소리가 계속 나지 않게). */
@Composable
internal fun rememberVideoPlayer(): ExoPlayer {
    val context = LocalContext.current
    val player = remember { newVideoPlayer(context) }
    DisposableEffect(player) { onDispose { player.release() } }
    return player
}

private fun newVideoPlayer(context: Context): ExoPlayer = ExoPlayer.Builder(context.applicationContext).build().apply { volume = 0f }

/** 소리를 켤 때만 다른 앱 소리(음악)를 멈춘다. */
@OptIn(UnstableApi::class)
internal fun ExoPlayer.applySound(muted: Boolean) {
    setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), !muted)
    volume = if (muted) 0f else 1f
}

/** 구간만 재생하도록 넣는다 — 재생기의 위치·길이가 구간 기준이 된다. */
internal fun ExoPlayer.load(source: String, startSec: Double, endSec: Double) {
    setMediaItem(
        MediaItem.Builder().setUri(Uri.parse(source)).setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs((startSec * 1000).toLong()).setEndPositionMs((endSec * 1000).toLong()).build(),
        ).build(),
    )
    prepare()
}

@Composable
internal fun PlayerTexture(player: ExoPlayer, modifier: Modifier) = AndroidView(
    factory = { TextureView(it).also { v -> player.setVideoTextureView(v) } },
    modifier = modifier,
    onRelease = { player.clearVideoTextureView(it) },
)

/**
 * 재생 화면의 영상 틀 — 고른 비율만큼만 보이고, 나머지는 자리(cropX·cropY)대로 잘린다.
 *  표지는 이미 같은 비율로 잘린 그림이라 틀에 그대로 깐다. 첫 장면이 나오면([ready]) 표지가 사라진다.
 */
@Composable
internal fun VideoFrame(video: PortfolioVideo, poster: String?, player: ExoPlayer?, ready: Boolean, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val f = VideoGeometry.fit(video.frameAspect, maxWidth.value.toDouble(), maxHeight.value.toDouble())
        Box(Modifier.placeAt(f).clipToBounds()) {
            if (player != null) {
                val c = VideoGeometry.cover(video.sourceAspect, f.width, f.height, video.cropX, video.cropY)
                PlayerTexture(player, Modifier.placeAt(c))
            }
            // 넘길 때 앞 영상의 표지가 남아 비치지 않게 영상마다 따로 센다.
            key(video.id) {
                val a by animateFloatAsState(if (ready) 0f else 1f, tween(if (ready) 180 else 0), label = "poster")
                AsyncImage(posterUrl(poster), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().fadeAlpha(a))
            }
        }
    }
}

/** 화면이 앞에 있나 — 다른 화면(문의 등)에 다녀오면 다시 true. */
@Composable
internal fun rememberInForeground(): Boolean {
    val owner = LocalLifecycleOwner.current
    var on by remember { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) on = true
            if (e == Lifecycle.Event.ON_PAUSE) on = false
        }
        owner.lifecycle.addObserver(o)
        onDispose { owner.lifecycle.removeObserver(o) }
    }
    return on
}

/** 재생기 상태를 화면 값으로 — 끝남·첫 장면·불러오는 중·실패. */
@Composable
internal fun PlayerEvents(player: Player, onEnded: () -> Unit = {}, onFirstFrame: () -> Unit = {}, onBuffering: (Boolean) -> Unit = {}, onError: () -> Unit = {}) {
    val ended by androidx.compose.runtime.rememberUpdatedState(onEnded)
    val first by androidx.compose.runtime.rememberUpdatedState(onFirstFrame)
    val buf by androidx.compose.runtime.rememberUpdatedState(onBuffering)
    val err by androidx.compose.runtime.rememberUpdatedState(onError)
    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                buf(playbackState == Player.STATE_BUFFERING)
                if (playbackState == Player.STATE_ENDED) ended()
            }
            override fun onRenderedFirstFrame() = first()
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) = err()
        }
        player.addListener(l)
        onDispose { player.removeListener(l) }
    }
}
