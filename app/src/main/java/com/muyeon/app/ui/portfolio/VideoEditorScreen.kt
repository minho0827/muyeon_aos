package com.muyeon.app.ui.portfolio

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import com.muyeon.app.ui.common.fadeAlpha
import com.muyeon.domain.model.video.PortfolioVideo
import com.muyeon.domain.model.video.PortfolioVideoLimits
import com.muyeon.domain.model.video.ThumbFit
import com.muyeon.domain.model.video.TrimRange
import com.muyeon.domain.model.video.VideoBox
import com.muyeon.domain.model.video.VideoGeometry
import com.muyeon.domain.model.video.VideoRatios
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

/** 편집기에 넣을 영상 — 새로 고른 것([edit] null) 또는 이미 올린 것. */
data class EditorInput(val source: String, val info: SourceVideoInfo, val edit: PortfolioVideo? = null)

private enum class EditTab(val label: String) { CUT("구간"), RATIO("비율"), THUMB("썸네일") }

private val Night = Color(0xFF0D0B0A)
private val NightCard = Color(0xFF2B2522)
private val NightText = Color(0xFFA79D96)

/** 편집 중인 값 — 시제품 openTrim 의 a·b·ct·ar·cx·cy·f 와 같다. */
private class EditorState(val input: EditorInput) {
    private val e = input.edit
    var trim by mutableStateOf(e?.let { TrimRange(0.0, it.duration, it.start, it.end) } ?: TrimRange.initial(input.info.seconds))
    /** 표지를 직접 골랐나 — 아니면 시작 장면을 따라간다. */
    var coverPicked by mutableStateOf(e != null && abs(e.coverAt - e.start) > 0.001)
    var cover by mutableDoubleStateOf(e?.coverAt ?: 0.0)
    var ratio by mutableStateOf(e?.ratio)
    var cropX by mutableDoubleStateOf(e?.cropX ?: 0.5)
    var cropY by mutableDoubleStateOf(e?.cropY ?: 0.5)
    var thumbX by mutableDoubleStateOf(e?.thumbX ?: 0.5)
    var thumbY by mutableDoubleStateOf(e?.thumbY ?: 0.3)
    var zoom by mutableDoubleStateOf(e?.thumbZoom ?: 1.0)
    var fit by mutableStateOf(e?.thumbFit ?: ThumbFit.FILL)
    var title by mutableStateOf(e?.title.orEmpty())

    val aspect: Double get() = input.info.aspect
    val frameAspect: Double get() = VideoRatios.aspect(ratio) ?: aspect

    fun changeTrim(t: TrimRange) {
        trim = t
        if (!coverPicked || cover < t.start || cover > t.end) { cover = t.start; coverPicked = false }
    }

    fun pickCover(at: Double) { cover = at.coerceIn(trim.start, trim.end - 0.05); coverPicked = true }

    /** 비율을 바꾸면 자리·썸네일은 처음 값으로. */
    fun pickRatio(r: String?) {
        ratio = r; cropX = 0.5; cropY = 0.5
        thumbX = 0.5; thumbY = 0.3; zoom = 1.0; fit = ThumbFit.FILL
    }

    fun result(): PortfolioVideo {
        val base = e ?: PortfolioVideo(
            id = UUID.randomUUID().toString(), url = input.source, posterUrl = "", duration = input.info.seconds,
            width = input.info.width, height = input.info.height,
            createdAt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US)
                .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.format(java.util.Date()),
        )
        val v = base.copy(
            title = PortfolioVideo.cleanTitle(title), start = trim.start, end = trim.end, coverAt = if (coverPicked) cover else trim.start,
            ratio = ratio, cropX = cropX, cropY = cropY, thumbX = thumbX, thumbY = thumbY, thumbZoom = zoom, thumbFit = fit,
        )
        // 새 영상의 초 값은 원본 기준(길 수 있음)이라 60초 상한으로 자르지 않는다.
        return if (e != null) v.normalized() else v
    }
}

/**
 * ★ 2026-12-23 영상 편집기(확정 시제품 openTrim) — 탭 [구간][비율][썸네일] + 제목 → [다음] → 미리보기.
 *  [oldPoster] 고치는 영상의 지금 표지. [preview] 는 다음 화면(미리보기)을 그린다.
 */
@Composable
fun VideoEditorScreen(
    input: EditorInput, processor: PortfolioVideoProcessor, onClose: () -> Unit,
    preview: @Composable (draft: VideoDraft, onBack: () -> Unit) -> Unit,
) {
    var draft by remember { mutableStateOf<VideoDraft?>(null) }
    // ★ 2026-12-24 X·뒤로가기로 바로 닫혀 편집한 것이 사라지던 것 → 먼저 묻는다(iOS 같음).
    var askLeave by remember { mutableStateOf(false) }
    FullScreenDialog(dark = true, onDismiss = { askLeave = true }) {
        // 표지를 만드는 사이 닫기를 눌렀으면 미리보기로 넘어가지 않는다(팝업을 덮지 않게).
        EditorContent(input, processor, active = draft == null && !askLeave, onClose = { askLeave = true }, onNext = { if (askLeave) it.poster?.delete() else draft = it })
        if (askLeave) MuyeonDialog(
            "편집을 그만할까요?", "바꾼 내용은 저장되지 않아요.",
            listOf(MuyeonDialogAction("계속 편집"), MuyeonDialogAction("나가기", MuyeonDialogKind.DESTRUCTIVE, onClose)),
            onDismiss = { askLeave = false },
        )
    }
    draft?.let { d -> preview(d) { d.poster?.delete(); draft = null } }
}

@Composable
private fun EditorContent(input: EditorInput, processor: PortfolioVideoProcessor, active: Boolean, onClose: () -> Unit, onNext: (VideoDraft) -> Unit) {
    val s = remember(input) { EditorState(input) }
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val player = rememberVideoPlayer()
    val seeker = remember(player) { Seeker(player) }
    var tab by remember { mutableStateOf(EditTab.CUT) }
    var dragging by remember { mutableStateOf(false) }
    var head by remember { mutableDoubleStateOf(s.trim.start) }
    var making by remember { mutableStateOf(false) }
    val strip = remember { mutableStateMapOf<Int, Bitmap>() }
    val foreground = rememberInForeground()

    LaunchedEffect(input) {
        player.setMediaItem(MediaItem.fromUri(input.source))
        player.prepare()
        player.seekTo((s.trim.start * 1000).toLong())
    }
    LaunchedEffect(input) { processor.strip(input.source, input.info.seconds, STRIP_COUNT) { i, b -> strip[i] = b } }
    PlayerEvents(player, onEnded = { if (tab != EditTab.THUMB) { player.seekTo((s.trim.start * 1000).toLong()); player.play() } }, onBuffering = { if (!it) seeker.flush() },
        onError = { Toast.makeText(context, "재생할 수 없는 영상이에요.", Toast.LENGTH_SHORT).show() })
    LaunchedEffect(tab, dragging, foreground, active, making) {
        val play = tab != EditTab.THUMB && !dragging && foreground && active && !making
        if (tab == EditTab.THUMB && !dragging) seeker.seek(s.cover)
        player.playWhenReady = play
    }
    // 고른 구간만 되풀이
    LaunchedEffect(player) {
        while (true) withFrameNanos {
            val t = player.currentPosition / 1000.0
            if (player.isPlaying && (t >= s.trim.end - 0.03 || t < s.trim.start - 0.3)) player.seekTo((s.trim.start * 1000).toLong())
            head = t.coerceIn(s.trim.start, s.trim.end)
        }
    }

    fun next() {
        if (making) return
        focus.clearFocus()
        making = true
        scope.launch {
            val v = s.result()
            val old = input.edit
            if (old != null && !v.coverDiffers(old)) { making = false; onNext(VideoDraft(v, null, null)); return@launch }
            val poster: File? = processor.cover(input.source, v.coverAt, s.frameAspect, s.cropX, s.cropY)
            making = false
            if (poster == null && old != null) { Toast.makeText(context, "표지를 만들지 못했어요. 다시 시도해 주세요.", Toast.LENGTH_SHORT).show(); return@launch }
            onNext(VideoDraft(v, if (old == null) input.source else null, poster))
        }
    }

    Column(Modifier.fillMaxSize().background(Night).statusBarsPadding().navigationBarsPadding().imePadding().testTag("video.editor")) {
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(60.dp)) { IconSpot(R.drawable.ic_pv_close, "닫기", 22, onClose) }
            Text("영상 편집", style = label(17, FontWeight.Bold, Color.White), textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f))
            Box(Modifier.size(width = 60.dp, height = 44.dp).clickable(enabled = !making) { next() }.testTag("video.editor.next"), contentAlignment = Alignment.Center) {
                if (making) CircularProgressIndicator(color = Color(0xFFFDB27C), strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                else Text("다음", style = label(16, FontWeight.Bold, Color(0xFFFDB27C)), maxLines = 1, softWrap = false)
            }
        }
        Stage(s, tab, player, nearestFrame(strip, (s.cover / input.info.seconds * STRIP_COUNT).toInt().coerceIn(0, STRIP_COUNT - 1)), Modifier.weight(1f).fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 4.dp))
        Box(Modifier.fillMaxWidth().height(132.dp)) {
            when (tab) {
                EditTab.CUT -> CutPanel(s, strip, head, onDrag = { dragging = it }, onSeek = seeker::seek)
                EditTab.RATIO -> RatioPanel(s)
                EditTab.THUMB -> ThumbPanel(s, strip, onDrag = { dragging = it }, onSeek = seeker::seek)
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EditTab.entries.forEach { t ->
                Box(
                    Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(10.dp)).background(if (t == tab) NightCard else Color.Transparent)
                        .clickable { if (t != tab) { val from = tab; tab = t; if (from == EditTab.THUMB) seeker.seek(s.trim.start) } }.testTag("video.editor.tab.${t.name}"),
                    contentAlignment = Alignment.Center,
                ) { Text(t.label, style = label(14, FontWeight.Bold, if (t == tab) Color.White else NightText), maxLines = 1, softWrap = false) }
            }
        }
        BasicTextField(
            s.title, { s.title = PortfolioVideo.limitTitle(it.replace("\n", " ")) }, singleLine = true,
            textStyle = label(16, FontWeight.Medium, Color.White), cursorBrush = SolidColor(MuyeonColors.primary),
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp).testTag("video.editor.title"),
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF1F1A17)).border(1.dp, Color(0xFF3B332E), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                ) {
                    if (s.title.isEmpty()) Text("영상 제목 (선택)", style = label(16, FontWeight.Medium, NightText), maxLines = 1)
                    inner()
                }
            },
        )
    }
}

/** 끄는 동안 이동 요청이 몰리지 않게 — 앞 이동이 끝난 뒤 마지막 자리로만 옮긴다. */
private class Seeker(private val player: androidx.media3.common.Player) {
    private var wait: Double? = null
    fun seek(sec: Double) {
        if (player.playbackState == androidx.media3.common.Player.STATE_BUFFERING) wait = sec else player.seekTo((sec * 1000).toLong())
    }
    fun flush() { wait?.let { wait = null; player.seekTo((it * 1000).toLong()) } }
}

private const val STRIP_COUNT = 10

private fun label(size: Int, weight: FontWeight, color: Color) =
    TextStyle(fontFamily = customFontFamily, fontWeight = weight, fontSize = size.sp, lineHeight = (size * 1.35f).sp, color = color)

/** 가운데 화면 — 구간: 재생될 비율 그대로 / 비율: 원본 위에 남길 자리 / 썸네일: 3:4 칸. */
@Composable
private fun Stage(s: EditorState, tab: EditTab, player: androidx.media3.exoplayer.ExoPlayer, still: Bitmap?, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val w = maxWidth.value.toDouble()
        val h = maxHeight.value.toDouble()
        val box = VideoGeometry.fit(when (tab) { EditTab.THUMB -> 0.75; EditTab.RATIO -> s.aspect; EditTab.CUT -> s.frameAspect }, w, h)
        val whole = VideoBox(0.0, 0.0, box.width, box.height)
        val inner = when {
            tab != EditTab.THUMB -> whole
            s.fit == ThumbFit.FIT -> VideoGeometry.fit(s.frameAspect, box.width, box.height)
            else -> VideoGeometry.cover(s.frameAspect, box.width, box.height, s.thumbX, s.thumbY, s.zoom)
        }
        val keep = VideoGeometry.fit(s.frameAspect, box.width, box.height)
        val drag = Modifier.pointerInput(tab, w, h, s.ratio, s.fit) {
            if (tab == EditTab.CUT || (tab == EditTab.THUMB && s.fit == ThumbFit.FIT)) return@pointerInput
            detectTransformGestures { _, pan, pinch, _ ->
                val dx = pan.x / density.toDouble()
                val dy = pan.y / density.toDouble()
                if (tab == EditTab.RATIO) {
                    s.cropX = VideoGeometry.drag(s.cropX, dx, box.width - keep.width)
                    s.cropY = VideoGeometry.drag(s.cropY, dy, box.height - keep.height)
                } else {
                    s.zoom = (s.zoom * pinch).coerceIn(1.0, PortfolioVideoLimits.MAX_ZOOM)
                    val c = VideoGeometry.cover(s.frameAspect, box.width, box.height, 0.0, 0.0, s.zoom)
                    s.thumbX = VideoGeometry.drag(s.thumbX, -dx, c.width - box.width)
                    s.thumbY = VideoGeometry.drag(s.thumbY, -dy, c.height - box.height)
                }
            }
        }
        Box(Modifier.fillMaxSize().clipToBounds().then(drag).testTag("video.editor.stage")) {
            Box(Modifier.placeAt(box).clip(RoundedCornerShape(if (tab == EditTab.THUMB) 16.dp else 0.dp)).background(Color.Black)) {
                if (tab == EditTab.THUMB && s.fit == ThumbFit.FIT && still != null) {
                    Image(still.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().scale(1.3f).blur(14.dp))
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)))
                }
                Box(Modifier.placeAt(inner).clipToBounds()) {
                    val crop = tab != EditTab.RATIO
                    PlayerTexture(player, Modifier.placeAt(VideoGeometry.cover(s.aspect, inner.width, inner.height, if (crop) s.cropX else 0.5, if (crop) s.cropY else 0.5)))
                }
                if (tab == EditTab.THUMB) ThumbMarks(s.trim.length, playSize = 24)
            }
            if (tab == EditTab.RATIO) Box(
                Modifier.fillMaxSize().drawBehind {
                    val d = density
                    val l = ((box.left + (box.width - keep.width) * s.cropX) * d).toFloat()
                    val t = ((box.top + (box.height - keep.height) * s.cropY) * d).toFloat()
                    val cw = (keep.width * d).toFloat(); val ch = (keep.height * d).toFloat()
                    val dim = Night.copy(alpha = 0.66f)
                    drawRect(dim, size = Size(size.width, t))
                    drawRect(dim, Offset(0f, t + ch), Size(size.width, size.height - t - ch))
                    drawRect(dim, Offset(0f, t), Size(l, ch))
                    drawRect(dim, Offset(l + cw, t), Size(size.width - l - cw, ch))
                    drawRect(Color.White, Offset(l, t), Size(cw, ch), style = Stroke(2 * d))
                    for (i in 1..2) {
                        drawLine(Color.White.copy(alpha = 0.4f), Offset(l + cw * i / 3, t), Offset(l + cw * i / 3, t + ch), d)
                        drawLine(Color.White.copy(alpha = 0.4f), Offset(l, t + ch * i / 3), Offset(l + cw, t + ch * i / 3), d)
                    }
                },
            )
        }
    }
}

/** i 번째 칸 그림 — 아직 없거나 못 뽑았으면 가장 가까운 칸 것으로 채워 빈칸을 남기지 않는다. */
internal fun <T> nearestFrame(frames: Map<Int, T>, i: Int): T? = frames[i] ?: frames.minByOrNull { abs(it.key - i) }?.value

@Composable
private fun Strip(strip: Map<Int, Bitmap>, modifier: Modifier) = Row(modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF2A2421))) {
    repeat(STRIP_COUNT) { i ->
        Box(Modifier.weight(1f).fillMaxHeight()) {
            nearestFrame(strip, i)?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        }
    }
}

/** [구간] — 양쪽 손잡이로 길이, 가운데를 끌어 자리 옮기기. */
@Composable
private fun CutPanel(s: EditorState, strip: Map<Int, Bitmap>, head: Double, onDrag: (Boolean) -> Unit, onSeek: (Double) -> Unit) {
    val len = s.trim.hi - s.trim.lo
    Column(Modifier.fillMaxSize().padding(top = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
            val gray = label(13, FontWeight.Medium, Color(0xFFCFC7C1))
            Text(videoTime(s.trim.start), style = gray, modifier = Modifier.weight(1f))
            Text(
                "${s.trim.length.roundToInt()}초" + if (len > PortfolioVideoLimits.MAX_SECONDS + 1) " / 최대 60초" else "",
                style = label(13, FontWeight.Bold, Color.White), maxLines = 1, modifier = Modifier.testTag("video.editor.length"),
            )
            Text(videoTime(s.trim.end), style = gray, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        }
        BoxWithConstraints(
            Modifier.fillMaxWidth().padding(top = 4.dp).height(62.dp).testTag("video.editor.trim").pointerInput(len) {
                val pad = 26.dp.toPx()
                val span = size.width - pad * 2
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val from = s.trim
                    val l = pad + (from.start / len * span).toFloat() - 7.dp.toPx()
                    val r = pad + (from.end / len * span).toFloat() + 7.dp.toPx()
                    val reach = 22.dp.toPx()
                    val x = down.position.x
                    val kind = when {
                        abs(x - l) < reach && abs(x - l) <= abs(x - r) -> 'l'
                        abs(x - r) < reach -> 'r'
                        else -> 'w'
                    }
                    onDrag(true)
                    var dx = 0f
                    while (true) {
                        val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) break
                        dx += c.positionChange().x
                        c.consume()
                        val d = dx / span * len
                        s.changeTrim(when (kind) { 'l' -> from.moveStart(from.start + d); 'r' -> from.moveEnd(from.end + d); else -> from.slide(from.start + d) })
                        onSeek(if (kind == 'r') s.trim.end - 0.05 else s.trim.start)
                    }
                    onSeek(s.trim.start)
                    onDrag(false)
                }
            },
        ) {
            val span = maxWidth - 52.dp
            fun at(t: Double) = 26.dp + span * (t / len).toFloat()
            Strip(strip, Modifier.padding(horizontal = 26.dp, vertical = 3.dp).fillMaxSize())
            Box(Modifier.padding(start = 26.dp, top = 3.dp, bottom = 3.dp).width(at(s.trim.start) - 26.dp).fillMaxHeight().background(Color.Black.copy(alpha = 0.67f)))
            Box(Modifier.offset(x = at(s.trim.end)).padding(vertical = 3.dp).width((26.dp + span - at(s.trim.end)).coerceAtLeast(0.dp)).fillMaxHeight().background(Color.Black.copy(alpha = 0.67f)))
            Box(Modifier.offset(x = at(s.trim.start)).width(at(s.trim.end) - at(s.trim.start)).fillMaxHeight().drawBehind {
                val b = 3.dp.toPx()
                drawRect(MuyeonColors.primary, size = Size(size.width, b))
                drawRect(MuyeonColors.primary, Offset(0f, size.height - b), Size(size.width, b))
            })
            Handle("시작", Modifier.offset(x = at(s.trim.start) - 14.dp), left = true)
            Handle("끝", Modifier.offset(x = at(s.trim.end)), left = false)
            Box(Modifier.offset(x = at(head) - 1.dp).width(3.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(Color.White))
        }
    }
}

@Composable
private fun Handle(name: String, modifier: Modifier, left: Boolean) = Box(
    modifier.width(14.dp).fillMaxHeight().clip(if (left) RoundedCornerShape(topStart = 7.dp, bottomStart = 7.dp) else RoundedCornerShape(topEnd = 7.dp, bottomEnd = 7.dp))
        .background(MuyeonColors.primary).semantics { contentDescription = name },
    contentAlignment = Alignment.Center,
) { Box(Modifier.size(width = 2.dp, height = 18.dp).background(Color.White)) }

/** [비율] — 재생 화면 비율. 화면을 끌어 남길 자리를 맞춘다. */
@Composable
private fun RatioPanel(s: EditorState) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        VideoRatios.OPTIONS.forEach { r ->
            val on = s.ratio == r
            Column(
                Modifier.weight(1f).height(90.dp).clip(RoundedCornerShape(10.dp)).background(if (on) NightCard else Color.Transparent)
                    .clickable { s.pickRatio(r) }.testTag("video.editor.ratio.${r ?: "original"}"),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            ) {
                Box(Modifier.size(width = 46.dp, height = 36.dp), contentAlignment = Alignment.Center) {
                    val a = VideoRatios.aspect(r) ?: s.aspect
                    val m = if (a > 46f / 36f) Modifier.fillMaxWidth() else Modifier.fillMaxHeight()
                    Box(m.aspectRatio(a.toFloat(), matchHeightConstraintsFirst = a <= 46f / 36f).border(2.dp, if (on) MuyeonColors.primary else NightText, RoundedCornerShape(4.dp)))
                }
                Text(r ?: "원본", style = label(13, FontWeight.SemiBold, if (on) Color.White else NightText), maxLines = 1, softWrap = false)
            }
        }
    }
}

/** [썸네일] — 표지 장면(띠 끌기) + 채우기/전체 보기 + 확대. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThumbPanel(s: EditorState, strip: Map<Int, Bitmap>, onDrag: (Boolean) -> Unit, onSeek: (Double) -> Unit) {
    val len = s.trim.hi - s.trim.lo
    Column(Modifier.fillMaxSize().padding(top = 12.dp)) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(58.dp).testTag("video.editor.cover").pointerInput(len) {
                val pad = 26.dp.toPx()
                val span = size.width - pad * 2
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    onDrag(true)
                    var x = down.position.x
                    while (true) {
                        s.pickCover((x - pad) / span * len)
                        onSeek(s.cover)
                        val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) break
                        c.consume()
                        x = c.position.x
                    }
                    onDrag(false)
                }
            }.semantics { contentDescription = "표지 장면" },
        ) {
            val span = maxWidth - 52.dp
            fun at(t: Double) = 26.dp + span * (t / len).toFloat()
            Strip(strip, Modifier.padding(horizontal = 26.dp, vertical = 6.dp).fillMaxSize())
            Box(Modifier.padding(start = 26.dp, top = 6.dp, bottom = 6.dp).width(at(s.trim.start) - 26.dp).fillMaxHeight().background(Color.Black.copy(alpha = 0.67f)))
            Box(Modifier.offset(x = at(s.trim.end)).padding(vertical = 6.dp).width((26.dp + span - at(s.trim.end)).coerceAtLeast(0.dp)).fillMaxHeight().background(Color.Black.copy(alpha = 0.67f)))
            Box(Modifier.offset(x = at(s.cover) - 21.dp).width(42.dp).fillMaxHeight().border(3.dp, Color.White, RoundedCornerShape(7.dp)))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(ThumbFit.FILL to "채우기", ThumbFit.FIT to "전체 보기").forEach { (f, name) ->
                val on = s.fit == f
                Box(
                    Modifier.size(width = 84.dp, height = 36.dp).clip(RoundedCornerShape(18.dp)).background(if (on) Color.White else Color.Transparent)
                        .clickable { s.fit = f }.testTag("video.editor.fit.${f.name}"),
                    contentAlignment = Alignment.Center,
                ) { Text(name, style = label(13, FontWeight.SemiBold, if (on) MuyeonColors.textHead else NightText), maxLines = 1, softWrap = false) }
            }
            Slider(
                s.zoom.toFloat(), { s.zoom = it.toDouble() }, valueRange = 1f..PortfolioVideoLimits.MAX_ZOOM.toFloat(), enabled = s.fit == ThumbFit.FILL,
                thumb = { Box(Modifier.size(20.dp).clip(CircleShape).background(MuyeonColors.primary)) },
                track = { st ->
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(NightCard)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth((st.value - 1f) / (PortfolioVideoLimits.MAX_ZOOM.toFloat() - 1f)).background(MuyeonColors.primary))
                    }
                },
                modifier = Modifier.weight(1f).height(36.dp).fadeAlpha(if (s.fit == ThumbFit.FILL) 1f else 0.3f).semantics { contentDescription = "확대" }.testTag("video.editor.zoom"),
            )
        }
    }
}
