package com.muyeon.app.ui.chat

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * ★ 2026-12-05 길게 누르기 새 모양(ChatMessageFocusOverlay) — 영상 5번 수치(27.8·30.8·33.3·35.7·39.0초).
 *   0.4초 누름(시스템 길게 누르기) → 햅틱 · 뒤가 0.15초에 흐려지고 어두워짐(Android 12+ RenderEffect 흐림, 그 아래는 어둡게만) ·
 *   말풍선이 정해진 자리로 떠오름(카드는 위쪽, 글은 가운데) · 반응 줄 이모지가 왼쪽부터 30ms 간격으로 튀어나옴 ·
 *   메뉴가 말풍선 모서리에서 커짐(+0.3초에 다 커짐) · 바깥을 누르면 0.15초에 거꾸로 닫힘.
 *   메뉴는 기존 동작을 하나도 빼지 않는다: 답장 · 수정 · 복사 · 전달 · 나만 삭제 · 전송 취소 · 더 보기(신고 · 차단). 반응은 6개 + [+].
 */
object ChatFocusTimings {
    const val BACKDROP_MS = 150
    const val LIFT_MS = 200
    const val MENU_START_MS = 0
    const val MENU_GROW_MS = 200
    const val REACTION_START_MS = 100
    const val EMOJI_STAGGER_MS = 30
    const val EMOJI_POP_MS = 120
    const val CLOSE_MS = 150

    /** 여는 흐름 전체 길이 — 마지막 [+] 가 다 나올 때까지. */
    val OPEN_TOTAL_MS: Int get() = maxOf(MENU_START_MS + MENU_GROW_MS, REACTION_START_MS + EMOJI_STAGGER_MS * ChatReactionKeys.ALL.size + EMOJI_POP_MS)

    /** 반응 줄 [i] 번째(0 부터, 마지막은 [+])가 튀어나오기 시작하는 시각. */
    fun emojiStart(i: Int): Int = REACTION_START_MS + EMOJI_STAGGER_MS * i

    /** [t]ms 에서 [start]부터 [dur] 동안의 진행(0~1). */
    fun segment(t: Float, start: Int, dur: Int): Float = ((t - start) / dur).coerceIn(0f, 1f)
}

/** 떠오른 말풍선·반응 줄·메뉴 자리(px). */
data class FocusPlacement(val bubbleTop: Float, val reactionTop: Float, val reactionLeft: Float, val menuTop: Float, val menuLeft: Float)

/** 자리 계산 — 순수 함수(단위 시험 ChatMessageFocusLayoutTest). */
object ChatFocusLayout {
    /**
     * @param bubble 원래 말풍선 자리(이 판 기준 px)
     * @param bubbleRight 말풍선 실제 오른쪽 끝(내 메시지면 메뉴를 여기에 맞춘다)
     * @param bubbleLeft 말풍선 실제 왼쪽 끝(상대 메시지)
     */
    fun place(
        bubble: Rect, bubbleLeft: Float, bubbleRight: Float,
        width: Float, height: Float, topLimit: Float, bottomLimit: Float,
        reactionW: Float, reactionH: Float, menuW: Float, menuH: Float,
        gap: Float, margin: Float, isMine: Boolean, isCard: Boolean,
    ): FocusPlacement {
        val h = bubble.height
        // 카드는 위쪽(화면 22%), 글은 가운데(42%)에 말풍선 가운데를 둔다.
        val anchor = if (isCard) height * 0.22f + h / 2f else height * 0.42f
        var top = anchor - h / 2f
        val minTop = topLimit + margin + reactionH + gap
        val maxTop = bottomLimit - margin - menuH - gap - h
        if (top > maxTop) top = maxTop
        if (top < minTop) top = minTop // 너무 길면 위를 지키고 메뉴가 말풍선과 겹친다
        val menuTop = minOf(top + h + gap, bottomLimit - margin - menuH)
        val menuLeft = (if (isMine) bubbleRight - menuW else bubbleLeft).coerceIn(margin, maxOf(margin, width - menuW - margin))
        val reactionLeft = (if (isMine) bubbleRight - reactionW else bubbleLeft).coerceIn(margin, maxOf(margin, width - reactionW - margin))
        return FocusPlacement(top, top - gap - reactionH, reactionLeft, menuTop, menuLeft)
    }
}

/** 화면이 들고 있는 길게 누르기 상태 — 대상 메시지와 원래 자리, 뒤 흐림 정도(화면이 읽어 루트에 흐림을 건다). */
class ChatFocusState {
    var target by mutableStateOf<ChatMessage?>(null)
        private set
    var bounds by mutableStateOf(Rect.Zero)
        private set
    /** 0~1 — 뒤 흐림·어둡게. */
    var backdrop by mutableFloatStateOf(0f)

    fun open(m: ChatMessage, rect: Rect) { bounds = rect; target = m }
    fun clear() { target = null; backdrop = 0f }
}

/** 반응 [+] 시트에 더 보이는 이모지(서버는 글리프 그대로 저장한다). */
object ChatMoreReactions {
    val ALL: List<String> = listOf(
        "😂", "😮", "😢", "😡", "🙏", "👏", "🔥", "💯", "🥰", "😍", "🤩", "😎",
        "🤔", "😅", "😊", "🙌", "💪", "✨", "🌸", "🩰", "💃", "🎶", "👀", "💖",
    )
}

private val GlassMenu = Color(0xF22C2C2E)
private val GlassLine = Color(0x33FFFFFF)
private val MenuText = Color(0xFFF2F2F7)
private val MenuSub = Color(0xFF9A9AA0)
private val Danger = Color(0xFFFF5A6A)

/**
 * @param bubble 떠오른 말풍선(원래 것과 같은 모양, 동작 없음)
 * @param bubbleInset 말풍선 줄 안에서 실제 말풍선이 시작하는 왼쪽 여백(상대 사진 자리) — 메뉴를 말풍선에 맞춘다.
 */
@Composable
fun ChatMessageFocusOverlay(
    state: ChatFocusState,
    message: ChatMessage,
    isMine: Boolean,
    actions: ChatMessageActions,
    timeLabel: String?,
    bubble: @Composable () -> Unit,
    onReact: (String) -> Unit,
    onMoreReactions: () -> Unit,
    onReply: () -> Unit,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onForward: () -> Unit,
    onHide: () -> Unit,
    onUnsend: () -> Unit,
    onReport: () -> Unit,
    onBlock: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val t = remember { Animatable(0f) }      // 여는 흐름(ms)
    val close = remember { Animatable(1f) }  // 닫기 1→0
    var closing by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    var origin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val isCard = message.type == ChatLinkCardContent_TYPE
    // ★ 2026-12-15 복사만 되는 카드(견적 · 설문 · 일정 · 약속 · 예약금)도 키가 커서 링크 카드처럼 위쪽에 띄운다(메뉴 줄은 [복사] 하나).
    val liftAsCard = isCard || ChatCardCopyText.isCopyOnlyCard(message.type)

    LaunchedEffect(Unit) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        t.animateTo(ChatFocusTimings.OPEN_TOTAL_MS.toFloat(), tween(ChatFocusTimings.OPEN_TOTAL_MS, easing = LinearEasing))
    }
    fun finish(then: () -> Unit) {
        if (closing) return
        closing = true
        scope.launch {
            close.animateTo(0f, tween(ChatFocusTimings.CLOSE_MS, easing = FastOutSlowInEasing))
            state.clear()
            then()
        }
    }
    BackHandler { finish {} }

    val c = close.value
    val tv = t.value
    val backdrop = ChatFocusTimings.segment(tv, 0, ChatFocusTimings.BACKDROP_MS) * c
    state.backdrop = backdrop
    val lift = FastOutSlowInEasing.transform(ChatFocusTimings.segment(tv, 0, ChatFocusTimings.LIFT_MS)) * c
    val menuP = FastOutSlowInEasing.transform(ChatFocusTimings.segment(tv, ChatFocusTimings.MENU_START_MS, ChatFocusTimings.MENU_GROW_MS)) * c
    val reactionP = ChatFocusTimings.segment(tv, ChatFocusTimings.REACTION_START_MS, ChatFocusTimings.EMOJI_POP_MS) * c

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() }
            .testTag("chatFocusOverlay"),
    ) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val px = { d: Float -> with(density) { d.dp.toPx() } }
        // 아래 줄 수 — 메뉴 높이(시각 30 + 줄 42씩 + 위아래 8).
        val rows = menuRows(actions, isMine, isCard)
        val shownRows = if (moreOpen) moreRows(actions).size else rows.size
        val menuW = maxOf(px(200f), w * 0.45f)
        val menuH = px(30f + 42f * rows.size + 16f)
        val reactionW = minOf(w - px(16f), px(48f * (ChatReactionKeys.ALL.size + 1) + 16f))
        val reactionH = px(52f)
        val b = state.bounds.translate(-origin.x, -origin.y)
        val inset = if (isMine) 0f else px(40f)
        val bubbleLeft = b.left + inset
        val bubbleRight = b.right
        val place = ChatFocusLayout.place(
            bubble = b, bubbleLeft = bubbleLeft, bubbleRight = bubbleRight, width = w, height = h,
            topLimit = px(24f), bottomLimit = h - px(16f),
            reactionW = reactionW, reactionH = reactionH, menuW = menuW, menuH = menuH,
            gap = px(8f), margin = px(8f), isMine = isMine, isCard = liftAsCard,
        )

        // 뒤 — 어둡게(흐림은 화면 루트가 backdrop 으로 건다). 바깥을 누르면 닫힌다.
        val dim = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.25f else 0.45f
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim * backdrop))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { finish {} },
        )

        // 떠오른 말풍선 — 원래 자리에서 정해진 자리로.
        val dy = (place.bubbleTop - b.top) * lift
        Box(
            Modifier.offset { IntOffset(b.left.roundToInt(), (b.top + dy).roundToInt()) }
                .width(with(density) { b.width.toDp() })
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        ) { bubble() }

        // 반응 줄 — 어두운 캡슐, 이모지 6개 + [+], 왼쪽부터 30ms 간격으로 튀어나온다.
        if (actions.canReact) {
            Row(
                Modifier.offset { IntOffset(place.reactionLeft.roundToInt(), (place.reactionTop + (1f - lift) * (b.top - place.bubbleTop)).roundToInt()) }
                    .graphicsLayer {
                        alpha = reactionP
                        scaleX = 0.8f + 0.2f * reactionP; scaleY = scaleX
                        transformOrigin = TransformOrigin(if (isMine) 1f else 0f, 1f)
                    }
                    .clip(RoundedCornerShape(26.dp)).background(GlassMenu).padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("chatFocus.reactions"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChatReactionKeys.ALL.forEachIndexed { i, glyph ->
                    val p = popScale(ChatFocusTimings.segment(tv, ChatFocusTimings.emojiStart(i), ChatFocusTimings.EMOJI_POP_MS)) * c
                    val mine = actions.myReaction == glyph
                    Box(
                        Modifier.size(44.dp).graphicsLayer { scaleX = p; scaleY = p }.clip(CircleShape)
                            .background(if (mine) Color.White.copy(alpha = 0.18f) else Color.Transparent)
                            .clickable { finish { onReact(glyph) } }
                            .semantics { contentDescription = "reaction_$glyph"; selected = mine },
                        contentAlignment = Alignment.Center,
                    ) { Text(glyph, fontSize = 26.sp) }
                }
                val pp = popScale(ChatFocusTimings.segment(tv, ChatFocusTimings.emojiStart(ChatReactionKeys.ALL.size), ChatFocusTimings.EMOJI_POP_MS)) * c
                val moreLabel = stringResource(R.string.shopdm_reaction_more)
                Box(
                    Modifier.size(44.dp).graphicsLayer { scaleX = pp; scaleY = pp }.clip(CircleShape)
                        .clickable { finish { onMoreReactions() } }
                        .semantics { contentDescription = moreLabel },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Add, null, tint = MenuText, modifier = Modifier.size(24.dp)) }
            }
        }

        // 메뉴 — 어두운 유리, 모서리 16, 폭 화면의 45%. 말풍선 모서리(내 것 오른쪽 위, 상대 왼쪽 위)에서 커진다.
        Column(
            Modifier.offset { IntOffset(place.menuLeft.roundToInt(), (place.menuTop + (1f - lift) * (b.top - place.bubbleTop)).roundToInt()) }
                .width(with(density) { menuW.toDp() })
                .graphicsLayer {
                    alpha = menuP
                    scaleX = 0.3f + 0.7f * menuP; scaleY = scaleX
                    transformOrigin = TransformOrigin(if (isMine) 1f else 0f, 0f)
                }
                .clip(RoundedCornerShape(16.dp)).background(GlassMenu).padding(vertical = 8.dp)
                .testTag("chatFocus.menu"),
        ) {
            Text(
                timeLabel.orEmpty().ifEmpty { " " }, fontFamily = customFontFamily, fontSize = 12.sp, color = MenuSub,
                modifier = Modifier.height(22.dp).padding(horizontal = 16.dp),
            )
            if (!moreOpen) {
                rows.forEach { r ->
                    MenuRow(r, onClick = {
                        when (r) {
                            FocusRow.REPLY -> finish(onReply)
                            FocusRow.EDIT -> finish(onEdit)
                            FocusRow.COPY -> finish(onCopy)
                            FocusRow.FORWARD -> finish(onForward)
                            FocusRow.HIDE -> finish(onHide)
                            FocusRow.UNSEND -> finish(onUnsend)
                            FocusRow.MORE -> moreOpen = true
                            FocusRow.REPORT -> finish(onReport)
                            FocusRow.BLOCK -> finish(onBlock)
                        }
                    })
                }
            } else {
                moreRows(actions).forEach { r -> MenuRow(r, onClick = { finish(if (r == FocusRow.REPORT) onReport else onBlock) }) }
            }
            // 더 보기를 열어 줄이 줄어도 메뉴 높이는 그대로(자리 고정).
            if (shownRows < rows.size) Spacer(Modifier.height((42 * (rows.size - shownRows)).dp))
        }
    }
}

/** 이모지 튀어나오기 — 0→1.15→1. */
private fun popScale(p: Float): Float {
    if (p <= 0f) return 0f
    if (p >= 1f) return 1f
    return CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f).transform(p)
}

/** 메뉴 줄 — 영상 순서(시각 / 답장 / 수정 / 복사 / 전달 / 나만 삭제 / 전송 취소 / 더 보기). */
enum class FocusRow { REPLY, EDIT, COPY, FORWARD, HIDE, UNSEND, MORE, REPORT, BLOCK }

/** 메뉴 줄 고르기 — 순수 함수(단위 시험). 글: 답장·수정·복사·나만 삭제·전송 취소·더 보기 / 카드: 답장·전달·나만 삭제·전송 취소·더 보기. */
fun menuRows(a: ChatMessageActions, isMine: Boolean, isCard: Boolean): List<FocusRow> = buildList {
    if (a.canReply) add(FocusRow.REPLY)
    if (a.canEdit && !isCard) add(FocusRow.EDIT)
    if (a.canCopy && !isCard) add(FocusRow.COPY)
    if (a.canForward) add(FocusRow.FORWARD)
    if (a.canHide) add(FocusRow.HIDE)
    if (a.canDelete && isMine) add(FocusRow.UNSEND)
    if (moreRows(a).isNotEmpty()) add(FocusRow.MORE)
}

/** 더 보기 안 — 신고 · 차단(상대 메시지). */
fun moreRows(a: ChatMessageActions): List<FocusRow> = buildList {
    if (a.canReport) add(FocusRow.REPORT)
    if (a.canBlock) add(FocusRow.BLOCK)
}

@Composable
private fun MenuRow(r: FocusRow, onClick: () -> Unit) {
    val (icon, label) = when (r) {
        FocusRow.REPLY -> Icons.AutoMirrored.Filled.Reply to R.string.shopdm_menu_reply
        FocusRow.EDIT -> Icons.Filled.Edit to R.string.shopdm_menu_edit
        FocusRow.COPY -> Icons.Filled.ContentCopy to R.string.shopdm_menu_copy
        FocusRow.FORWARD -> Icons.AutoMirrored.Outlined.Send to R.string.shopdm_menu_forward
        FocusRow.HIDE -> Icons.Outlined.Delete to R.string.shopdm_menu_hide
        FocusRow.UNSEND -> Icons.AutoMirrored.Filled.Undo to R.string.shopdm_menu_unsend
        FocusRow.MORE -> Icons.Filled.MoreHoriz to R.string.shopdm_menu_more
        FocusRow.REPORT -> Icons.Filled.Flag to R.string.shopdm_menu_report
        FocusRow.BLOCK -> Icons.Filled.Block to R.string.shopdm_menu_block
    }
    val tint = if (r == FocusRow.UNSEND || r == FocusRow.BLOCK) Danger else MenuText
    Row(
        Modifier.fillMaxWidth().height(42.dp).clickable(onClick = onClick).padding(horizontal = 16.dp).testTag("chatFocus.${r.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(stringResource(label), fontFamily = customFontFamily, fontSize = 15.sp, color = tint, modifier = Modifier.weight(1f))
        if (r == FocusRow.MORE) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MenuSub, modifier = Modifier.size(18.dp))
    }
    if (r == FocusRow.UNSEND) Box(Modifier.fillMaxWidth().height(0.5.dp).background(GlassLine))
}

private const val ChatLinkCardContent_TYPE = com.muyeon.app.ui.shopdm.ChatLinkCardContent.TYPE

/** 메뉴 맨 위 보낸 시각 — "오후 4:36"(오늘이 아니면 "12/4 오후 4:36"). */
fun focusTimeLabel(iso: String?, nowMillis: Long = System.currentTimeMillis()): String? {
    val t = com.muyeon.app.ui.quote.QuoteUi.parseDate(iso) ?: return null
    val zone = java.util.TimeZone.getTimeZone("Asia/Seoul")
    val day = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.KOREA).apply { timeZone = zone }
    val sameDay = day.format(java.util.Date(t)) == day.format(java.util.Date(nowMillis))
    val fmt = java.text.SimpleDateFormat(if (sameDay) "a h:mm" else "M/d a h:mm", java.util.Locale.KOREA).apply { timeZone = zone }
    return fmt.format(java.util.Date(t))
}

/** 반응 [+] — 더 많은 이모지 고르기(서버는 글리프 그대로 저장한다). */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ChatMoreReactionsSheet(onPick: (String) -> Unit, onDismiss: () -> Unit) {
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = com.muyeon.app.ui.common.rememberMuyeonSheetState(skipPartiallyExpanded = true),
        containerColor = com.muyeon.app.ui.common.MuyeonColors.surface,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 24.dp)) {
            Text(
                stringResource(R.string.shopdm_reaction_sheet_title), fontFamily = customFontFamily, fontSize = 16.sp,
                color = com.muyeon.app.ui.common.MuyeonColors.textHead, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
            )
            (ChatReactionKeys.ALL + ChatMoreReactions.ALL).distinct().chunked(6).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { g ->
                        Box(
                            Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(12.dp)).clickable { onPick(g) },
                            contentAlignment = Alignment.Center,
                        ) { Text(g, fontSize = 28.sp) }
                    }
                    repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
