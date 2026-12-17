package com.muyeon.app.ui.blocks

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.height
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import coil3.compose.AsyncImage
import com.muyeon.app.R
import com.muyeon.app.ui.ailesson.components.AiInk
import com.muyeon.app.ui.ailesson.components.aiClick
import com.muyeon.app.ui.ailesson.components.aiText
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 아래 알림 한 건 — [undo] 가 있으면 [되돌리기](4초) → 그 목록으로 되돌린다. */
data class BlockToast(val message: String, val undo: List<ContentBlock>? = null)

/** 디버그 빌드 시험용 가짜 앨범 — null 이면 시스템 사진 고르기. 운영 코드는 건드리지 않는다(디버그 화면만 넣는다). */
object BlockPhotoSource {
    @Volatile var debugFake: ((Context, Int) -> List<String>)? = null
}

/** 문구(리소스) — 컨트롤러가 화면 밖 동작(사진 넣기 · 지우기)에서 쓴다. */
internal class BlockTexts(val limit: String, val removed: String, private val addedFmt: String) {
    fun added(n: Int) = addedFmt.format(n)
}

/**
 * 블록 글쓰기 화면 값(UI 쪽) — 마지막 커서 칸 · 길게 누른 사진 · 순서 편집 열림 · 커서 옮길 칸 · 지우는 중인 사진.
 *   글 · 사진 목록 자체는 화면 주인(ViewModel 또는 위저드)이 들고, [onBlocks] 로 바뀐 목록을 받는다.
 */
@Stable
class BlockEditorController internal constructor(last: String?, menuFor: String?, reorder: Boolean) {
    internal var blocks: List<ContentBlock> = emptyList()
    internal var onBlocks: (List<ContentBlock>) -> Unit = {}
    internal var onToast: (BlockToast) -> Unit = {}
    internal var locked: Boolean = false
    /** ★ 12-17 비트 기본 이미지 누름(AI 레슨 개설만 넘긴다 — 다른 글쓰기는 null 이라 누름 없음). */
    internal var onBeetTap: ((String) -> Unit)? = null
    internal var texts = BlockTexts("", "", "%d")

    /** 커서가 마지막으로 있던 글 칸(사진을 그 뒤에 넣는다). */
    var last by mutableStateOf(last)
    var menuFor by mutableStateOf(menuFor)
    var reorder by mutableStateOf(reorder)
    var pendingFocus by mutableStateOf<String?>(null)
    /** 커서 옮기기 전 기다림 — 사진 넣기는 넣는 움직임 뒤(0.45초), 아래 빈 곳 누르기는 바로. */
    internal var focusDelayMs = FOCUS_AFTER_MS
    internal val leaving = mutableStateListOf<String>()

    private fun commit(next: List<ContentBlock>) {
        blocks = next
        onBlocks(next)
    }

    /** 사진 넣기 — 커서 칸 뒤(없으면 맨 끝), 그 뒤 글 칸으로 커서. */
    fun addPhotos(sources: List<String>) {
        if (locked || sources.isEmpty()) return
        val r = ContentBlocks.insertImages(blocks, last, sources)
        if (r.added.isEmpty()) { onToast(BlockToast(texts.limit)); return }
        commit(r.blocks)
        last = r.focusId
        focusDelayMs = FOCUS_AFTER_MS
        pendingFocus = r.focusId
        onToast(BlockToast(if (r.clipped) texts.limit else texts.added(r.added.size)))
    }

    fun setText(id: String, value: String) {
        if (locked) return
        commit(blocks.map { if (it.id == id && it is ContentBlock.Text) it.copy(value = value.take(ContentBlocks.TEXT_MAX)) else it })
    }

    fun openMenu(id: String) { if (!locked) menuFor = id }

    /** 아래 빈 곳 누르기(PACERA focusTailTextBlock) — 마지막 글 칸에 커서, 끝이 사진이면 빈 글 칸을 만든다. */
    fun focusTail() {
        if (locked) return
        val tail = blocks.lastOrNull()
        val id = if (tail is ContentBlock.Text) tail.id else ContentBlocks.text().also { commit(blocks + it) }.id
        last = id
        focusDelayMs = 0L
        pendingFocus = id
    }

    /** ✕ 또는 시트 [삭제] — 0.18초 사라지는 움직임 뒤 [remove]. */
    fun requestRemove(id: String) { if (!locked && id !in leaving) leaving += id }

    fun remove(id: String) {
        leaving -= id
        val snapshot = blocks
        if (snapshot.none { it.id == id }) return
        val next = ContentBlocks.remove(snapshot, id)
        commit(next)
        if (next.none { it.id == last }) last = null
        onToast(BlockToast(texts.removed, undo = snapshot))
    }

    /** [되돌리기] — 지우기 전 목록 그대로(제자리). */
    fun restore(snapshot: List<ContentBlock>) = commit(snapshot)

    /** 순서 편집 [확인]. */
    fun applyReorder(list: List<ContentBlock>) {
        reorder = false
        // PACERA applyBlockOrder — 순서만 바꾼다(글 칸 합치지 않음). 같은 순서면 바뀐 것 없음.
        if (list.map { it.id } == blocks.map { it.id }) return
        commit(list)
    }

    companion object {
        val Saver: Saver<BlockEditorController, Any> = listSaver(
            save = { listOf(it.last.orEmpty(), it.menuFor.orEmpty(), it.reorder) },
            restore = { BlockEditorController((it[0] as String).ifEmpty { null }, (it[1] as String).ifEmpty { null }, it[2] as Boolean) },
        )
    }
}

@Composable
fun rememberBlockEditor(
    blocks: List<ContentBlock>,
    locked: Boolean = false,
    onBlocks: (List<ContentBlock>) -> Unit,
    onToast: (BlockToast) -> Unit,
    onBeetTap: ((String) -> Unit)? = null,
): BlockEditorController {
    val c = rememberSaveable(saver = BlockEditorController.Saver) { BlockEditorController(null, null, false) }
    val limit = stringResource(R.string.block_photos_limit)
    val removed = stringResource(R.string.block_photo_removed)
    val added = stringResource(R.string.block_photos_added, 0).replace("0", "%d")
    c.blocks = blocks
    c.onBlocks = onBlocks
    c.onToast = onToast
    c.locked = locked
    c.onBeetTap = onBeetTap
    c.texts = BlockTexts(limit, removed, added)
    return c
}

/** 앨범 사진 읽기 권한을 남긴다(앱을 껐다 켜도 임시 저장 글의 사진이 보이게). */
fun persistPhoto(context: Context, uri: Uri) {
    runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
}

/** 사진 버튼 동작 — 10장이면 알림, 아니면 앨범(디버그 시험은 가짜 앨범). */
@Composable
fun rememberBlockPhotoPicker(c: BlockEditorController): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(ContentBlocks.MAX_PHOTOS)) { uris ->
        uris.forEach { persistPhoto(context, it) }
        c.addPhotos(uris.map { it.toString() })
    }
    return remember(c, launcher) {
        {
            val room = ContentBlocks.room(c.blocks)
            when {
                c.locked -> Unit
                room <= 0 -> c.onToast(BlockToast(c.texts.limit))
                else -> BlockPhotoSource.debugFake?.let { fake -> c.addPhotos(fake(context, room)) }
                    ?: launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        }
    }
}

// ───────────────────────── 움직임 ─────────────────────────

private val EASE = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private const val MOVE_MS = 340
private const val ENTER_MS = 360
private const val LEAVE_MS = 180
/** 넣기 움직임이 끝난 뒤 커서를 옮긴다(시안 0.45초). */
private const val FOCUS_AFTER_MS = 450L
/** 커서 아래 여유 — 커서 줄이 아래 줄(사진 · n/10)에 딱 붙지 않게. */
private val CURSOR_PAD = 32.dp

/** 블록 순서가 바뀐 직후(0.6초)만 자리 이동을 움직임으로 — 글을 쓰며 높이가 바뀔 때는 바로. */
internal class PlacementClock {
    var sig: String? = null
    private var until = 0L
    fun mark(s: String) {
        val first = sig == null
        sig = s
        if (!first) until = SystemClock.uptimeMillis() + 600
    }
    fun active() = SystemClock.uptimeMillis() < until
}

private class OffsetHolder { var anim: Animatable<IntOffset, AnimationVector2D>? = null }

/** 바뀌기 전 자리 → 바뀐 자리로 미끄러지기(시안 FLIP). */
internal fun Modifier.animatePlacement(clock: PlacementClock): Modifier = composed {
    val scope = rememberCoroutineScope()
    var target by remember { mutableStateOf<IntOffset?>(null) }
    val holder = remember { OffsetHolder() }
    this
        .onPlaced { target = it.positionInParent().round() }
        .offset {
            val t = target ?: return@offset IntOffset.Zero
            val a = holder.anim
            when {
                a == null -> { holder.anim = Animatable(t, IntOffset.VectorConverter); IntOffset.Zero }
                a.targetValue == t -> a.value - t
                clock.active() -> {
                    scope.launch { a.animateTo(t, tween(MOVE_MS, easing = EASE)) }
                    a.value - t
                }
                else -> { holder.anim = Animatable(t, IntOffset.VectorConverter); IntOffset.Zero }
            }
        }
}

// ───────────────────────── 블록 목록 ─────────────────────────

/**
 * 글 · 사진 블록 — 바깥 세로 스크롤 안에 그대로 넣는다(레슨 · 채용 위저드는 다른 칸과 한 화면).
 *   넣기 = 아래에서 떠오름, 지우기 = 줄어들며 사라짐, 순서 바뀜 = 제자리로 미끄러짐. 길게 누르기 시트 · 순서 편집 화면도 여기서.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BlockEditorColumn(
    c: BlockEditorController,
    blocks: List<ContentBlock>,
    firstHint: String,
    locked: Boolean,
    modifier: Modifier = Modifier,
    tag: String = "blocks",
    /** 왼쪽 · 오른쪽 여백 — 글쓰기 전체 화면 16, 위저드(바깥 여백 있음) 12. */
    inset: androidx.compose.ui.unit.Dp = 16.dp,
) {
    val clock = remember { PlacementClock() }
    val sig = blocks.joinToString("|") { it.id }
    if (clock.sig != sig) clock.mark(sig)
    val seen = remember { HashSet<String>() }
    val initial = remember { booleanArrayOf(true) }
    val moreHint = stringResource(R.string.block_text_more)
    Column(modifier.fillMaxWidth().testTag(tag), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        var imageNo = 0
        blocks.forEachIndexed { i, b ->
            val entering = !initial[0] && b.id !in seen
            seen += b.id
            val no = if (b is ContentBlock.Image) imageNo++ else -1
            key(b.id) {
                val enter = remember { Animatable(if (entering) 0f else 1f) }
                LaunchedEffect(Unit) { if (enter.value < 1f) enter.animateTo(1f, tween(ENTER_MS, easing = EASE)) }
                val density = LocalDensity.current
                val item = Modifier.animatePlacement(clock).graphicsLayer {
                    val p = enter.value
                    alpha = p
                    translationY = (1f - p) * with(density) { 14.dp.toPx() }
                    scaleX = 0.96f + 0.04f * p
                    scaleY = scaleX
                }
                when (b) {
                    is ContentBlock.Text -> TextBlockField(c, b, if (i == 0) firstHint else moreHint, locked, item, if (i == 0) "$tag.body" else "$tag.text.$i", inset)
                    is ContentBlock.Image -> ImageBlockView(c, b, no, locked, item, "$tag.image.$no", inset)
                }
            }
        }
        // 아래 빈 곳(PACERA 60) — 누르면 마지막 글 칸에 커서. 블록이 늘면(사진 넣기 아닐 때) 여기까지 내려 보인다.
        val tailBring = remember { BringIntoViewRequester() }
        val count = blocks.size
        val prev = remember { intArrayOf(count) }
        LaunchedEffect(count) {
            val grew = count > prev[0]
            prev[0] = count
            if (!grew || c.pendingFocus != null) return@LaunchedEffect // 줄면 보던 자리 그대로
            delay(150)
            runCatching { tailBring.bringIntoView() }
        }
        Box(
            Modifier.fillMaxWidth().height(60.dp).bringIntoViewRequester(tailBring)
                .pointerInput(locked) { if (!locked) detectTapGestures { c.focusTail() } }
                .testTag("$tag.tail"),
        )
    }
    SideEffect { initial[0] = false }

    c.menuFor?.let { id ->
        if (blocks.none { it.id == id }) { SideEffect { c.menuFor = null }; return@let }
        BlockMenuSheet(
            onDismiss = { c.menuFor = null },
            onReorder = { c.menuFor = null; c.reorder = true },
            onDelete = { c.menuFor = null; c.requestRemove(id) },
        )
    }
    if (c.reorder) BlockReorderScreen(blocks, onConfirm = c::applyReorder, onCancel = { c.reorder = false })
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TextBlockField(c: BlockEditorController, b: ContentBlock.Text, hint: String, locked: Boolean, modifier: Modifier, tag: String, inset: androidx.compose.ui.unit.Dp) {
    val requester = remember { FocusRequester() }
    val bring = remember { BringIntoViewRequester() }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    var tfv by remember { mutableStateOf(TextFieldValue(b.value, TextRange(b.value.length))) }
    var focused by remember { mutableStateOf(false) }
    var layout by remember { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
    val followPad = with(LocalDensity.current) { CURSOR_PAD.toPx() }
    // 밖에서 글이 바뀌면(붙여넣기 · 칸 합치기 · 되돌리기) 그 글로, 커서는 끝.
    val shown = if (tfv.text == b.value) tfv else TextFieldValue(b.value, TextRange(b.value.length))
    // PACERA 커서 따라가기 — 엔터 · 입력 때마다 커서 자리(+아래 여유)만 보이게. 칸 전체를 보이게 하면
    //   칸이 화면보다 길 때 '이미 보임'이라 안 움직인다.
    LaunchedEffect(shown.text, shown.selection) {
        if (!focused) return@LaunchedEffect
        delay(50)
        val lr = layout
        val rect = lr?.let { l ->
            val at = shown.selection.end.coerceIn(0, l.layoutInput.text.length)
            runCatching { l.getCursorRect(at) }.getOrNull()?.let { androidx.compose.ui.geometry.Rect(it.left, it.top, it.right, it.bottom + followPad) }
        }
        runCatching { if (rect != null) bring.bringIntoView(rect) else bring.bringIntoView() }
    }
    // 커서 옮기기(사진 넣은 뒤 · 아래 빈 곳) — 앨범에서 막 돌아오면 창이 포커스를 못 받아 몇 번 다시 건다(PACERA).
    LaunchedEffect(c.pendingFocus) {
        if (c.pendingFocus != b.id) return@LaunchedEffect
        delay(c.focusDelayMs)
        tfv = TextFieldValue(b.value, TextRange(b.value.length))
        runCatching { bring.bringIntoView() }
        repeat(40) {
            if (runCatching { requester.requestFocus() }.isSuccess) {
                keyboard?.show(); delay(150); keyboard?.show()
                runCatching { bring.bringIntoView() }
                if (c.pendingFocus == b.id) c.pendingFocus = null
                return@LaunchedEffect
            }
            delay(30)
        }
        if (c.pendingFocus == b.id) c.pendingFocus = null
    }
    val style = aiText(15, line = 1.6f)
    BasicTextField(
        value = shown,
        onValueChange = { v -> tfv = v; if (v.text != b.value) c.setText(b.id, v.text) },
        readOnly = locked,
        textStyle = style.copy(color = AiInk.head),
        cursorBrush = SolidColor(AiInk.or500),
        onTextLayout = { layout = it },
        decorationBox = { inner ->
            Box {
                if (shown.text.isEmpty()) Text(hint, style = style, color = AiInk.off)
                inner()
            }
        },
        modifier = modifier.fillMaxWidth().padding(horizontal = inset, vertical = 8.dp)
            .bringIntoViewRequester(bring).focusRequester(requester)
            .onFocusChanged { focused = it.isFocused; if (it.isFocused) c.last = b.id }
            .testTag(tag),
    )
}

@Composable
private fun ImageBlockView(c: BlockEditorController, b: ContentBlock.Image, no: Int, locked: Boolean, modifier: Modifier, tag: String, inset: androidx.compose.ui.unit.Dp) {
    val haptic = LocalHapticFeedback.current
    val leaving = b.id in c.leaving
    val out = remember { Animatable(1f) }
    LaunchedEffect(leaving) {
        if (!leaving) return@LaunchedEffect
        out.animateTo(0f, tween(LEAVE_MS))
        c.remove(b.id)
        out.snapTo(1f)
    }
    var pressed by remember { mutableStateOf(false) }
    val press by animateFloatAsState(if (pressed) 0.97f else 1f, tween(180), label = "press")
    val selected = c.menuFor == b.id
    val shape = RoundedCornerShape(8.dp)
    val desc = stringResource(R.string.block_photo_desc, no + 1)
    Box(
        modifier.fillMaxWidth().padding(horizontal = inset, vertical = 4.dp)
            .graphicsLayer { alpha = out.value; scaleX = 0.94f + 0.06f * out.value; scaleY = scaleX },
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(4f / 5f).graphicsLayer { scaleX = press; scaleY = press }
                .clip(shape).background(AiInk.or50)
                .pointerInput(b.id, locked, b.beetId) {
                    if (locked) return@pointerInput
                    val beet = b.beetId != null
                    detectTapGestures(
                        onTap = { if (beet) c.onBeetTap?.invoke(b.id) },
                        onPress = { pressed = true; tryAwaitRelease(); pressed = false },
                        onLongPress = {
                            pressed = false
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            c.openMenu(b.id)
                        },
                    )
                }
                .semantics {
                    contentDescription = desc
                    // ★ 12-17 시험 · 접근성 — 비트 기본 이미지면 번호(beet:N), 직접 고른 사진이면 photo.
                    stateDescription = b.beetId?.let { "beet:$it" } ?: "photo"
                }
                .testTag(tag),
        ) {
            BlockImage(b.source, Modifier.fillMaxSize())
            // ★ 12-17 시험 표시 — 지금 든 비트 이미지 번호(화면에는 안 보임).
            b.beetId?.let { Box(Modifier.matchParentSize().testTag("beet.$it")) }
            if (selected) Box(Modifier.fillMaxSize().border(2.dp, AiInk.or500, shape).testTag("$tag.selected"))
        }
        if (!locked) {
            val del = stringResource(R.string.block_photo_delete_desc)
            Box(
                Modifier.align(Alignment.TopEnd).offset(x = 20.dp, y = (-16).dp).size(40.dp)
                    .aiClick { c.requestRemove(b.id) }
                    .semantics { contentDescription = del }.testTag("$tag.remove"),
                Alignment.Center,
            ) {
                Box(Modifier.size(22.dp).clip(CircleShape).background(Color.White).padding(2.dp).clip(CircleShape).background(AiInk.head), Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_web_close), null, tint = Color.White, modifier = Modifier.size(9.dp))
                }
            }
        }
    }
}

/** 사진 한 장 — 불러오는 동안 자리 색, 실패하면 사진 아이콘(깨진 칸 없음), Coil 캐시. */
@Composable
fun BlockImage(src: String, modifier: Modifier, contentScale: ContentScale = ContentScale.Crop) {
    var failed by remember(src) { mutableStateOf(false) }
    Box(modifier.background(AiInk.or50), contentAlignment = Alignment.Center) {
        AsyncImage(
            model = if (ContentBlocks.isLocal(src)) Uri.parse(src) else com.muyeon.app.ui.quote.QuoteUi.imageUrl(src),
            contentDescription = null,
            contentScale = contentScale,
            placeholder = com.muyeon.app.ui.components.imageLoadingPainter(),
            onSuccess = { failed = false },
            onError = { failed = true },
            modifier = Modifier.fillMaxSize(),
        )
        if (failed) Icon(painterResource(R.drawable.ic_chat_photos), null, tint = AiInk.or300, modifier = Modifier.fillMaxSize(0.28f))
    }
}

/** 아래 줄 — 사진 버튼 · n/10 · (화면에 따라) 오른쪽 칸. */
@Composable
fun BlockEditorToolbar(
    c: BlockEditorController,
    blocks: List<ContentBlock>,
    locked: Boolean,
    modifier: Modifier = Modifier,
    tag: String = "blocks",
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val pick = rememberBlockPhotoPicker(c)
    val attach = stringResource(R.string.block_attach)
    Row(modifier.fillMaxWidth().background(AiInk.fill).padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(48.dp).aiClick(enabled = !locked) { pick() }.semantics { contentDescription = attach }.testTag("$tag.photo"),
            Alignment.Center,
        ) { Icon(painterResource(R.drawable.ic_chat_photos), null, tint = AiInk.head.copy(alpha = if (locked) 0.3f else 0.7f), modifier = Modifier.size(22.dp)) }
        val n = ContentBlocks.imageCount(blocks)
        if (n > 0) Text(stringResource(R.string.block_count, n), style = aiText(12), color = AiInk.sub, modifier = Modifier.testTag("$tag.count"))
        Spacer(Modifier.weight(1f))
        trailing()
    }
}

/** 사진 길게 누르기 → [순서 편집] [삭제]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BlockMenuSheet(onDismiss: () -> Unit, onReorder: () -> Unit, onDelete: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true), containerColor = Color.White) {
        Column(Modifier.semantics { testTagsAsResourceId = true }.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp).testTag("blocks.menu")) {
            Text(
                stringResource(R.string.block_reorder), style = aiText(16), color = AiInk.head,
                modifier = Modifier.fillMaxWidth().aiClick(onClick = onReorder).padding(horizontal = 20.dp, vertical = 16.dp).testTag("blocks.menu.reorder"),
            )
            Text(
                stringResource(R.string.block_delete), style = aiText(16), color = AiInk.or700,
                modifier = Modifier.fillMaxWidth().aiClick(onClick = onDelete).padding(horizontal = 20.dp, vertical = 16.dp).testTag("blocks.menu.delete"),
            )
        }
    }
}

/** 위저드용 알림 상태 — 띄울 때마다 seq 가 늘어 같은 문구도 다시 센다. */
@Stable
class BlockToastState {
    var data by mutableStateOf<BlockToast?>(null)
        private set
    var seq by mutableStateOf(0L)
        private set
    fun show(t: BlockToast) { seq += 1; data = t }
}

/** 아래 알림 — 지우기면 [되돌리기] 4초, 누르면 제자리로. */
@Composable
fun BlockToastHost(state: BlockToastState, c: BlockEditorController, modifier: Modifier = Modifier, bottomPadding: androidx.compose.ui.unit.Dp = 84.dp) {
    val undo = stringResource(R.string.block_undo)
    val d = state.data
    val data = remember(state.seq) {
        d?.let { t ->
            com.muyeon.app.ui.components.MuyeonToastData(
                seq = state.seq, message = t.message,
                actionLabel = t.undo?.let { undo },
                onAction = t.undo?.let { snap -> { c.restore(snap) } },
                stayMs = if (t.undo != null) UNDO_MS else com.muyeon.app.ui.components.MuyeonToastTimings.STAY_MS,
            )
        }
    }
    com.muyeon.app.ui.components.MuyeonToastHost(data, modifier, bottomPadding = bottomPadding)
}

/** 되돌리기 알림 머무는 시간. */
const val UNDO_MS = 4_000

/**
 * 글 목록을 아래로 끌면 키보드를 내린다(PACERA imeHideOnDrag · iOS scrollDismissesKeyboard). 블록 편집기를 품은 세로 스크롤에 건다.
 */
fun Modifier.blockImeHideOnDrag(): Modifier = composed {
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val conn = remember(keyboard) {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput && available.y > 6f) keyboard?.hide()
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }
    this.then(Modifier.nestedScroll(conn))
}
