package com.muyeon.app.ui.portfolio

import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.fadeAlpha
import com.muyeon.app.ui.quote.QuoteUi
import com.muyeon.app.utils.TokenManager
import com.muyeon.domain.model.video.PortfolioVideo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

/** 재생 목록 한 줄 — 영상 + 올린 사람. */
data class PlayItem(val ownerId: Long, val ownerName: String, val ownerImage: String?, val ownerSub: String, val video: PortfolioVideo, val poster: String = video.posterUrl)

/** 소리 켬·끔 — 처음은 꺼짐, 한 번 켜면 앱을 쓰는 동안 이어진다. */
object VideoSound { var muted by mutableStateOf(true) }

/** 화면마다 다른 동작 — null 이면 그 버튼을 그리지 않는다. */
class VideoPlayerActions(
    val onReport: ((PlayItem) -> Unit)? = null,
    val onShare: (PlayItem) -> Unit = {},
    val onOwner: (PlayItem) -> Unit = {},
    /** 이 사람에게 레슨 문의를 할 수 있을 때만 동작을 돌려준다. */
    val inquiry: (PlayItem) -> (() -> Unit)? = { null },
    val onLogin: (PlayItem) -> Unit = {},
    val onScrapChanged: (PlayItem, Boolean) -> Unit = { _, _ -> },
)

/**
 * ★ 2026-12-23 포트폴리오 영상 재생(확정 B안) — PACERA StoryViewerScreen 의 틀(나뉜 진행 막대 · 아래로 끌어 닫기 · 음소거 기본)을 가져왔다.
 *   가운데 누르기 멈춤/재생, 양쪽 끝 누르기·옆으로 밀기 이전/다음, 막대 끌기 이동, 끝나면 다음 영상.
 *  [own] 본인이 보는 화면 — 찜·공유·문의·신고 없음. [covered] 위에 시트·안내가 떠 있으면 잠시 멈춘다.
 */
@Composable
fun VideoPlayerScreen(
    items: List<PlayItem>, startIndex: Int, onClose: () -> Unit,
    own: Boolean = false, covered: Boolean = false, scraps: VideoScrapSource? = null, actions: VideoPlayerActions = VideoPlayerActions(),
    onIndex: (Int) -> Unit = {},
) {
    if (items.isEmpty()) return
    FullScreenDialog(dark = true, onDismiss = onClose) { PlayerContent(items, startIndex.coerceIn(items.indices), onClose, own, covered, scraps, actions, onIndex) }
}

@Composable
private fun PlayerContent(
    items: List<PlayItem>, startIndex: Int, onClose: () -> Unit, own: Boolean, covered: Boolean, scraps: VideoScrapSource?, actions: VideoPlayerActions,
    onIndex: (Int) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val player = rememberVideoPlayer()
    var index by remember { mutableIntStateOf(startIndex) }
    val item = items[index]
    var paused by remember { mutableStateOf(false) }
    var scrubbing by remember { mutableStateOf(false) }
    var ready by remember(index) { mutableStateOf(false) }
    var waiting by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var progress by remember(index) { mutableFloatStateOf(0f) }
    val foreground = rememberInForeground()
    val slide = remember { Animatable(0f) }
    var neighbor by remember { mutableStateOf<Pair<Int, Int>?>(null) }   // (방향 ±1, 몇 번째)
    val pull = remember { Animatable(0f) }

    fun load() {
        failed = false
        player.load(QuoteUi.imageUrl(item.video.url) ?: return, item.video.start, item.video.end)
    }
    LaunchedEffect(index) { onIndex(index); load() }
    LaunchedEffect(VideoSound.muted) { player.applySound(VideoSound.muted) }
    LaunchedEffect(paused, scrubbing, foreground, covered) { player.playWhenReady = !paused && !scrubbing && foreground && !covered }
    LaunchedEffect(index) {
        while (true) withFrameNanos {
            val d = player.duration
            if (!scrubbing && d > 0) progress = (player.currentPosition.toFloat() / d).coerceIn(0f, 1f)
        }
    }
    val view = LocalView.current
    DisposableEffect(paused) { view.keepScreenOn = !paused; onDispose { view.keepScreenOn = false } }

    /** 옆 영상으로 — 지금 화면과 다음 표지를 나란히 밀어 자연스럽게 잇는다. */
    fun goTo(n: Int, dir: Int, width: Float) {
        scope.launch {
            neighbor = dir to n
            slide.animateTo(-dir * width, tween(280))
            index = n; paused = false; neighbor = null
            slide.snapTo(0f)
        }
    }
    var width by remember { mutableFloatStateOf(1f) }
    fun step(dir: Int) {
        if (slide.isRunning) return
        val n = index + dir
        if (n < 0) { player.seekTo(0); return }
        goTo(if (n >= items.size) 0 else n, dir, width)
    }
    val nextNow by rememberUpdatedState({ if (items.size > 1) step(1) else { player.seekTo(0); player.play() } })
    PlayerEvents(player, onEnded = { nextNow() }, onFirstFrame = { ready = true }, onBuffering = { waiting = it }, onError = { failed = true })
    // 0.35초 넘게 기다릴 때만 도는 표시를 보인다.
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(waiting, scrubbing) { slow = false; if (waiting && !scrubbing) { delay(350); slow = true } }

    var liked by remember { mutableStateOf(setOf<String>()) }
    LaunchedEffect(item.ownerId) { if (!own) scraps?.ids(item.ownerId)?.let { liked = liked + it } }

    fun toggleLike() {
        if (TokenManager.getAccessToken(context).isNullOrBlank()) { actions.onLogin(item); return }
        val target = item
        val on = target.video.id !in liked
        liked = if (on) liked + target.video.id else liked - target.video.id
        scope.launch {
            scraps?.set(target.ownerId, target.video.id, on)
                ?.onSuccess {
                    actions.onScrapChanged(target, on)
                    Toast.makeText(context, if (on) "찜한 목록에 추가했어요." else "찜한 목록에서 삭제했어요.", Toast.LENGTH_SHORT).show()
                }
                ?.onFailure {
                    liked = if (on) liked - target.video.id else liked + target.video.id
                    Toast.makeText(context, it.message ?: "요청에 실패했습니다.", Toast.LENGTH_SHORT).show()
                }
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().graphicsLayer {
            val y = pull.value
            translationY = y
            val s = 1f - minOf(y / density / 1200f, 0.12f)
            scaleX = s; scaleY = s
        }.background(Color.Black).testTag("video.player"),
    ) {
        width = constraints.maxWidth.toFloat()
        // 영상 — 옆 표지는 넘기는 동안만
        neighbor?.let { (dir, n) ->
            VideoFrame(items[n].video, items[n].poster, null, false, Modifier.fillMaxSize().graphicsLayer { translationX = slide.value + dir * width })
        }
        VideoFrame(item.video, item.poster, player, ready, Modifier.fillMaxSize().graphicsLayer { translationX = slide.value })
        Shade(top = true, 130)
        Shade(top = false, 300)

        // 누르기 · 밀기
        val stepNow by rememberUpdatedState(::step)
        val closeNow by rememberUpdatedState(onClose)
        Box(
            Modifier.fillMaxSize().semantics {
                contentDescription = if (paused) "재생" else "멈춤"
                onClick { paused = !paused; true }
            }.testTag("video.player.tap").pointerInput(items.size) {
                val slop = 10.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var dx = 0f; var dy = 0f; var axis = 0   // 1 가로 · 2 세로
                    var up = false
                    while (true) {
                        val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) { up = true; break }
                        val d = c.positionChange()
                        dx += d.x; dy += d.y
                        if (axis == 0 && hypot(dx, dy) > slop) axis = if (abs(dx) > abs(dy)) 1 else 2
                        if (axis == 1 && !slide.isRunning) {
                            val dir = if (dx < 0) 1 else -1
                            neighbor = (index + dir).takeIf { it in items.indices }?.let { dir to it }
                            scope.launch { slide.snapTo(if (neighbor == null) dx * 0.3f else dx) }
                        }
                        if (axis == 2) scope.launch { pull.snapTo(maxOf(0f, dy)) }
                        if (axis != 0) c.consume()
                    }
                    when {
                        axis == 0 && up -> {
                            val x = down.position.x / size.width
                            if (items.size > 1 && x < 0.25f) stepNow(-1)
                            else if (items.size > 1 && x > 0.75f) stepNow(1)
                            else paused = !paused
                        }
                        axis == 1 -> {
                            val dir = if (dx < 0) 1 else -1
                            val n = index + dir
                            val far = abs(dx) > 70.dp.toPx()
                            if (up && far && n in items.indices) goTo(n, dir, size.width.toFloat())
                            else {
                                scope.launch { slide.animateTo(0f, tween(220)); neighbor = null }
                                if (up && far && dir == 1) Toast.makeText(context, "마지막 영상이에요.", Toast.LENGTH_SHORT).show()
                            }
                        }
                        axis == 2 -> if (up && dy > 120.dp.toPx()) closeNow() else scope.launch { pull.animateTo(0f, tween(220)) }
                    }
                }
            },
        )
        val bigPlay by animateFloatAsState(if (paused && !slow && !failed) 0.95f else 0f, tween(150), label = "play")
        PvIcon(R.drawable.ic_pv_play, null, 58, Color.White, Modifier.align(Alignment.Center).fadeAlpha(bigPlay))
        if (slow && !failed) CircularProgressIndicator(color = Color.White, trackColor = Color.White.copy(alpha = 0.3f), strokeWidth = 3.dp, modifier = Modifier.align(Alignment.Center).size(34.dp))
        if (failed) Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("영상을 불러오지 못했어요.", style = white(15, FontWeight.Medium))
            Box(
                Modifier.padding(top = 14.dp).size(width = 96.dp, height = 42.dp).clip(RoundedCornerShape(10.dp)).background(MuyeonColors.primary).clickable { load() },
                contentAlignment = Alignment.Center,
            ) { Text("다시 시도", style = white(15, FontWeight.Bold)) }
        }

        // 위 — 나뉜 진행 막대 + 뒤로 · 소리 · 더보기
        Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding()) {
            Segments(
                items.size, index, progress,
                onJump = { n -> if (!slide.isRunning) goTo(n, if (n > index) 1 else -1, width) },
                onScrub = { p -> scrubbing = true; progress = p; if (player.duration > 0) player.seekTo((p * (player.duration - 100)).toLong()) },
                onScrubEnd = { scrubbing = false },
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                IconSpot(R.drawable.ic_pv_back, "닫기", 26, onClose)
                Spacer(Modifier.weight(1f))
                IconSpot(if (VideoSound.muted) R.drawable.ic_pv_sound_off else R.drawable.ic_pv_sound_on, if (VideoSound.muted) "소리 켜기" else "소리 끄기", 25) { VideoSound.muted = !VideoSound.muted }
                if (!own) actions.onReport?.let { r -> IconSpot(R.drawable.ic_pv_more, "더보기", 22) { r(item) } }
            }
        }

        // 아래 — 제목 · 찜 · 공유 · 올린 사람 · 레슨 문의
        val chrome by animateFloatAsState(if (scrubbing) 0f else 1f, tween(150), label = "chrome")
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            val v = item.video
            Text(
                "${videoTime(progress * v.playSeconds)} / ${videoTime(v.playSeconds)}", style = white(24, FontWeight.Bold), maxLines = 1,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp).fadeAlpha(1f - chrome),
            )
            Row(Modifier.fillMaxWidth().fadeAlpha(chrome), verticalAlignment = Alignment.Bottom) {
                PlayerInfo(v.title, "${videoTime(v.playSeconds)}${if (items.size > 1) " · ${index + 1}/${items.size}" else ""}", Modifier.weight(1f).padding(end = 12.dp))
                if (!own) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val on = v.id in liked
                    SideButton(if (on) R.drawable.ic_pv_heart_fill else R.drawable.ic_pv_heart, "찜", if (on) MuyeonColors.primary else Color.White, Modifier.testTag("video.player.like")) { toggleLike() }
                    SideButton(R.drawable.ic_pv_share, "공유", Color.White) { actions.onShare(item) }
                }
            }
            if (!own) {
                val ask = actions.inquiry(item)
                PlayerOwnerRow(item.ownerName, item.ownerSub, item.ownerImage, ask != null, onOwner = { actions.onOwner(item) }, onAsk = { ask?.invoke() })
            }
        }
    }
}

private fun white(size: Int, weight: FontWeight) = TextStyle(
    fontFamily = customFontFamily, fontWeight = weight, fontSize = size.sp, lineHeight = (size * 1.45f).sp, color = Color.White,
    shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 2f), 6f),
)

@Composable
internal fun BoxScope.Shade(top: Boolean, height: Int) = Box(
    Modifier.align(if (top) Alignment.TopCenter else Alignment.BottomCenter).fillMaxWidth().height(height.dp).background(
        Brush.verticalGradient(if (top) listOf(Color.Black.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.4f), Color.Transparent) else listOf(Color.Transparent, Color.Black.copy(alpha = 0.87f))),
    ),
)

@Composable
internal fun PlayerInfo(title: String, sub: String, modifier: Modifier) = Column(modifier) {
    if (title.isNotEmpty()) Text(title, style = white(15, FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
    Text(sub, style = white(13, FontWeight.Normal), maxLines = 1)
}

@Composable
internal fun PlayerOwnerRow(name: String, sub: String, image: String?, ask: Boolean, onOwner: (() -> Unit)?, onAsk: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).height(52.dp).then(if (onOwner != null) Modifier.clickable(onClick = onOwner) else Modifier),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF444444)), contentAlignment = Alignment.Center) {
                if (image.isNullOrBlank()) PvIcon(R.drawable.ic_req_person, null, 22, Color.White)
                else AsyncImage(QuoteUi.imageUrl(image), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            Column {
                Text(name, style = white(14, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (sub.isNotEmpty()) Text(sub, style = white(13, FontWeight.Normal), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (ask) Box(
            Modifier.size(width = 96.dp, height = 42.dp).clip(RoundedCornerShape(10.dp)).background(MuyeonColors.primary)
                .then(if (onAsk != null) Modifier.clickable(onClick = onAsk) else Modifier).testTag("video.player.ask"),
            contentAlignment = Alignment.Center,
        ) { Text("레슨 문의", fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White, maxLines = 1, softWrap = false) }
    }
}

@Composable
internal fun IconSpot(icon: Int, label: String, size: Int, onClick: (() -> Unit)?) = Box(
    Modifier.size(44.dp).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier), contentAlignment = Alignment.Center,
) { PvIcon(icon, label, size, Color.White) }

@Composable
internal fun SideButton(icon: Int, text: String, tint: Color, modifier: Modifier = Modifier, onClick: (() -> Unit)?) = Column(
    modifier.size(width = 56.dp, height = 60.dp).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
) {
    PvIcon(icon, null, 28, tint)
    Text(text, style = white(12, FontWeight.SemiBold), maxLines = 1, softWrap = false)
}

/** 나뉜 진행 막대 — 지금 칸을 끌면 이동, 다른 칸을 누르면 그 영상으로. */
@Composable
private fun Segments(count: Int, index: Int, progress: Float, onJump: (Int) -> Unit, onScrub: (Float) -> Unit, onScrubEnd: () -> Unit) {
    val idx by rememberUpdatedState(index)
    val jump by rememberUpdatedState(onJump)
    val scrub by rememberUpdatedState(onScrub)
    val end by rememberUpdatedState(onScrubEnd)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(26.dp).testTag("video.player.bar").pointerInput(count) {
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                val gap = 4.dp.toPx()
                val w = (size.width - gap * (count - 1)) / count
                val n = (down.position.x / (w + gap)).toInt().coerceIn(0, count - 1)
                if (n != idx) { jump(n); return@awaitEachGesture }
                val left = n * (w + gap)
                fun at(x: Float) = ((x - left) / w).coerceIn(0f, 1f)
                scrub(at(down.position.x))
                while (true) {
                    val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (!c.pressed) break
                    if (c.positionChange() != Offset.Zero) { c.consume(); scrub(at(c.position.x)) }
                }
                end()
            }
        },
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { i ->
            Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.33f))) {
                val p = if (i < index) 1f else if (i == index) progress else 0f
                Box(Modifier.fillMaxHeight().fillMaxWidth(p).background(Color.White))
            }
        }
    }
}
