package com.muyeon.app.ui.style.comments

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.common_components.dialog.ContentAlignment
import com.muyeon.app.common_components.dialog.CustomDialog
import com.muyeon.app.ui.components.ActionSheet
import com.muyeon.app.ui.components.Avatar
import com.muyeon.app.ui.components.CursorListFooter
import com.muyeon.app.ui.components.CursorLoadMoreEffect
import com.muyeon.app.ui.components.SheetAction
import com.muyeon.app.ui.format.timeAgo
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppFonts
import com.muyeon.domain.model.community.CommentMention
import com.muyeon.domain.model.community.CommentMentions
import com.muyeon.domain.model.community.CommunityAuthor
import com.muyeon.domain.model.community.CommunityComment
import com.muyeon.domain.usecase.style.StyleCommentUseCase
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first

/*
 * ★ 2026-12-05 스타일 댓글 시트 — 무용연 iOS Shell/Style/Comments/StyleCommentsSheet.swift(커밋 2ffbb4c)를 줄 단위로 옮겼다.
 *   (iOS 가 기준 화면. PACERA AOS 댓글은 보지 않았다.) 값은 아래 [StyleCommentsMetrics] 한 곳 — 이름도 iOS 와 같게 두었다.
 *
 *   ── iOS → AOS 대응 규칙 ─────────────────────────────────────────────────────────────
 *   길이 pt → dp 같은 수 · 글자 pt → sp 같은 수 · 굵기 Regular→Normal, Medium→Medium, SemiBold→SemiBold, Bold→Bold (Pretendard)
 *   색 MuyeonDesign AppColors → AOS AppColors 같은 이름: primary→Primary · textHead→TextHead · textSub→TextSub · textHint→TextHint
 *   · surface→Surface · surfaceMuted→SurfaceMuted · placeholder→Placeholder · divider→Divider · dividerStrong→DividerStrong
 *   · textOnPrimary→TextOnPrimary · scrim→Scrim · Color(white: 0.22)→0xFF383838
 *   문구 Shell.strings style_cmt_* 22개 → strings.xml 같은 키(%1$@ → %1$s)
 *   SF Symbol → Material: heart/heart.fill→FavoriteBorder/Favorite · arrow.up→ArrowUpward · xmark→Close · info → 글자 "i"(아래 다른 점)
 *   confirmationDialog(내 것 수정·삭제 / 남 것 신고·차단) → 기존 ActionSheet · alert → 기존 CustomDialog
 *   ScrollViewReader.scrollTo(anchor: .center) → animateScrollToItem 뒤 가운데로 animateScrollBy
 *   Haptics.lightImpact → HapticFeedbackType.TextHandleMove
 *
 *   ── 위에서 아래 순서(iOS 와 같다) ────────────────────────────────────────────────────
 *   1 손잡이        36×4 · 모서리 2 · DividerStrong · 위 8 · 아래 6
 *   2 머리(44)      가운데 "댓글" + 개수(16 SemiBold, 개수만 TextHint, 사이 4, 0 이면 개수 숨김)
 *                   오른쪽 (i) 36 동그라미(테두리 1 DividerStrong, 글자 15 SemiBold) · 오른쪽 여백 12 · 아래 줄 없음
 *   3 목록          ┌ 받기 전: 뼈대 4줄(사진 40 · 이름 72×12 · 글 전체×12 · 글 160/110×12, 줄 사이 20, 좌우 16 · 위 12)
 *                   ├ 빈 목록: 가운데 "첫 댓글을 남겨 보세요"(14 Normal, TextSub)
 *                   └ 본댓글 줄 · 답글 접힘/펼침 줄 · 답글 줄 · 다음 쪽 꼬리(목록 칸은 늘 남는 높이 전부)
 *   4 멘션 후보     "@" 뒤에 글을 칠 때만. 줄: 사진 32 · 사이 12 · 이름 14 · 좌우 16 · 위아래 10, 목록 최대 220, 위 1 선(Divider)
 *   5 답글/수정 표시 줄 좌우 12·위아래 6 · 칩(SurfaceMuted, 모서리 8, 안쪽 10/6) 12 Medium + ✕ 13(28 칸)
 *   6 입력줄        좌우 12·위아래 8 안에 알약(SurfaceMuted, 모서리 24, 최소 44, 안쪽 왼 8·오 6·위아래 6):
 *                   내 사진 28 · 사이 8 · 입력칸 15 Normal(위아래 6, 최대 5줄) · 보내기 32 동그라미(화살표 15)
 *                   보낼 수 있으면 Primary 바탕 흰 화살표, 아니면 Placeholder 바탕 TextHint 화살표, 보내는 중 흰 도는 표시
 *   ── 본댓글 줄 ─ 좌우 16 · 위아래 12 · [사진 40] 사이 10 [이름 14 SemiBold TextHead · 사이 6 · 시간 12 Medium TextHint]
 *   (사이 4) 글 15 Normal TextHead(@이름 Primary) (사이 4) "답글 달기" 12 Medium TextHint(최소 높이 28)
 *   오른쪽 하트 16(누름: Primary 채움 / 안 누름: TextHint 빈) · 아래 2 띄워 수 11 Medium TextHint(0 이면 숨김), 칸 최소 28×28 위 맞춤
 *   ── 답글 줄 ─ 왼 66(= 16 + 40 + 10) · 오 16 · 위아래 8 · [사진 28] 사이 8
 *   [이름 12 SemiBold · "·" · 시간 11 Medium TextSub, 사이 6] (사이 2) 글 14 Normal · "답글 달기" 11 Medium TextSub(28) · 하트 14
 *   ── 답글 접힘 줄 ─ 왼 66 · 아래 6 · 최소 높이 28 · 12 Normal TextHint: 선 24×1(TextHint 60%) 사이 6 [첫 답글 사람 사진 20] "·" "답글 N개"
 *   펼치면 답글들 + (다음 쪽 있으면 "—— 답글 더 보기") + "—— 접기"
 *
 *   ── 동작 ─ 작성자 사진·이름 → 상대 스타일 페이지(시트째로 덮고, 뒤로 오면 시트 그대로) · 글 누르기·"답글 달기" → 답글
 *   답글: 입력줄 위 "{이름}님에게 답글 남기는 중 ✕" + 입력칸 "@{이름} " + 커서 · 답글의 답글은 본댓글 아래로(서버 1단)
 *   길게 누르기: 내 댓글 수정·삭제("이 댓글을 지울까요?" → "삭제되었습니다.") / 남의 댓글 신고·차단 → 바로 숨김
 *   ★ 12-05 내 댓글 "답글 달기" 줄 오른쪽 끝: "수정"(답글 달기와 같은 글자) · 빨간 휴지통 16(칸 28, AppColors.Danger)
 *     — PACERA iOS CommentRow 기준. 길게 누르기만으론 못 찾아서 바로 보이게 했다. 밀어서 지우기는 iOS 만.
 *   하트: 바로 바꾸고 실패하면 되돌림 · 보내기: 연타 막기, 본댓글은 맨 위·답글은 그 본댓글 끝에 넣고 그 자리로
 *   알림 댓글: 시트를 열고 그 댓글로(접힌 답글이면 펴고) 내려가 1.5초 Primary 14% 칠하기, 못 찾으면 "삭제된 댓글이에요." 토스트
 *   (i): 말풍선(13 Normal 흰 글, 바탕 0xFF383838, 모서리 12, 안쪽 12/10, 최대 폭 230, 위 20 · 오른쪽 54) — 3초 뒤·아무 데나 누르면 닫힘
 *   비로그인: 입력줄·하트·답글 달기를 누르면 로그인. 쓰던 글은 시트를 닫았다 열어도 이 글 안에서 남는다.
 *
 *   ★ 12-05 태그: 글 안 @이름 중 그 댓글 mentions 에 있는 것만 눌림 → 상대 스타일 페이지. 후보 목록은 기존 후보 아래 서버 찾기 결과
 *     (받는 중이면 맨 아래 작은 도는 표시 + "찾는 중이에요"). 줄 모양은 기존 후보 줄과 같다.
 *
 *   ── iOS 와 다르게 한 곳 ─ (i) 아이콘: SF Symbol "info"(동그라미 없는 i)에 맞는 Material 아이콘이 없어 같은 크기·굵기의 글자 "i" 로 그렸다.
 *   보내는 중 도는 표시: iOS ProgressView(.small, 약 16) → CircularProgressIndicator 16dp·선 2dp.
 */
object StyleCommentsMetrics {
    // 손잡이
    val handleWidth = 36.dp; val handleHeight = 4.dp; val handleRadius = 2.dp; val handleTop = 8.dp; val handleBottom = 6.dp
    // 머리
    val headerHeight = 44.dp; val headerTitle = style(16.sp, FontWeight.SemiBold); val headerGap = 4.dp
    val infoButton = 36.dp; val infoIcon = style(15.sp, FontWeight.SemiBold); val infoTrailing = 12.dp
    // 안내 말풍선
    val infoText = style(13.sp, FontWeight.Normal); val infoPadH = 12.dp; val infoPadV = 10.dp; val infoMaxWidth = 230.dp
    val infoRadius = 12.dp; val infoTop = 20.dp; val infoBubbleTrailing = (12 + 36 + 6).dp; const val INFO_MILLIS = 3000L
    val infoBg = Color(0xFF383838) // iOS Color(white: 0.22)
    // 본댓글 줄
    val rowPadH = 16.dp; val rowPadV = 12.dp; val avatar = 40.dp; val avatarGap = 10.dp
    val nameText = style(14.sp, FontWeight.SemiBold); val timeText = style(12.sp, FontWeight.Medium); val nameTimeGap = 6.dp
    val lineGap = 4.dp; val bodyText = style(15.sp, FontWeight.Normal); val replyButtonText = style(12.sp, FontWeight.Medium)
    val touchMin = 28.dp; val trashIcon = 16.dp; val actionGap = 6.dp; val heart = 16.dp; val heartCount = style(11.sp, FontWeight.Medium); val heartCountGap = 2.dp
    // 답글 줄
    val replyIndent = (16 + 40 + 10).dp; val replyPadV = 8.dp; val replyAvatar = 28.dp; val replyAvatarGap = 8.dp
    val replyNameText = style(12.sp, FontWeight.SemiBold); val replyTimeText = style(11.sp, FontWeight.Medium); val replyLineGap = 2.dp
    val replyBodyText = style(14.sp, FontWeight.Normal); val replyButtonSmall = style(11.sp, FontWeight.Medium); val replyHeart = 14.dp
    // 답글 접힘 줄
    val toggleLineWidth = 24.dp; const val TOGGLE_LINE_OPACITY = 0.6f; val toggleGap = 6.dp; val toggleAvatar = 20.dp
    val toggleText = style(12.sp, FontWeight.Normal); val toggleBottom = 6.dp
    // 뼈대
    const val SKELETON_ROWS = 4; val skeletonRowGap = 20.dp; val skeletonLine = 12.dp; val skeletonLineGap = 6.dp
    val skeletonNameWidth = 72.dp; val skeletonShortWidths = listOf(160.dp, 110.dp); val skeletonTop = 12.dp
    // 빈 목록
    val emptyText = style(14.sp, FontWeight.Normal)
    // 멘션 후보
    val mentionAvatar = 32.dp; val mentionPadV = 10.dp; val mentionGap = 12.dp; val mentionText = style(14.sp, FontWeight.Normal)
    val mentionMaxHeight = 220.dp
    // 답글/수정 표시
    val chipRowPadH = 12.dp; val chipRowPadV = 6.dp; val chipPadH = 10.dp; val chipPadV = 6.dp; val chipRadius = 8.dp
    val chipText = style(12.sp, FontWeight.Medium); val chipClose = 13.dp
    // 입력줄
    val inputOuterH = 12.dp; val inputOuterV = 8.dp; val inputMinHeight = 44.dp; val inputRadius = 24.dp
    val inputPadLeading = 8.dp; val inputPadTrailing = 6.dp; val inputPadV = 6.dp; val inputAvatar = 28.dp; val inputGap = 8.dp
    val inputEditorPadV = 6.dp; const val INPUT_MAX_LINES = 5; val inputText = style(15.sp, FontWeight.Normal)
    val sendSize = 32.dp; val sendIcon = 15.dp
    // 알림 댓글 칠하기
    const val HIGHLIGHT_OPACITY = 0.14f; const val HIGHLIGHT_MILLIS = 1500L
    // 움직임
    const val TOGGLE_MILLIS = 200; const val INFO_FADE_MILLIS = 150

    /** iOS AppTextStyle(size, weight) — Pretendard, 줄높이는 글자 크기 × 1.4(AppTypography 와 같은 규칙). */
    private fun style(size: TextUnit, weight: FontWeight) =
        TextStyle(fontFamily = AppFonts.Pretendard, fontSize = size, fontWeight = weight, lineHeight = size * 1.4f)
}

private typealias M = StyleCommentsMetrics

/** 목록 한 줄(본댓글·답글·더 보기·접힘 줄·꼬리) — LazyColumn 키와 알림 댓글 스크롤 자리 찾기에 쓴다. */
private sealed interface Row_ {
    val key: String
    data class Parent(val c: CommunityComment) : Row_ { override val key get() = "c${c.id}" }
    data class Reply(val r: CommunityComment) : Row_ { override val key get() = "c${r.id}" }
    data class MoreReplies(val parentId: Long, val loading: Boolean) : Row_ { override val key get() = "more$parentId" }
    data class Toggle(val c: CommunityComment, val count: Int, val open: Boolean, val firstImage: String?) : Row_ { override val key get() = "tg${c.id}" }
}

/**
 * 댓글 시트 몸 — [StyleCommentsLayer] 안에 둔다.
 * @param postCommentCount 상세 글의 댓글 수(머리 "댓글 N"). 글이 없으면 null.
 * @param onAuthor 작성자 사진·이름 → 상대 스타일 페이지.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StyleCommentsSheet(model: StyleCommentsModel, postCommentCount: Int?, onAuthor: (Long) -> Unit) {
    var showInfo by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(showInfo) {
        if (!showInfo) return@LaunchedEffect
        delay(M.INFO_MILLIS)
        showInfo = false
    }

    Box(Modifier.fillMaxSize().background(AppColors.Surface)) {
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier.align(Alignment.CenterHorizontally).padding(top = M.handleTop, bottom = M.handleBottom)
                    .size(M.handleWidth, M.handleHeight).clip(RoundedCornerShape(M.handleRadius)).background(AppColors.DividerStrong),
            )
            Header(model.headerCount(postCommentCount)) { showInfo = !showInfo }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                CommentsList(model, onAuthor, onEmptyTap = { if (model.requireLogin()) model.focusRequest = true })
            }
            val q = mentionQuery(model.text, focused)
            // ★ 12-05 "@글자" 가 바뀌면 서버 찾기(0.25초 디바운스는 모델이). 후보가 닫히면 null 로 멈춘다.
            LaunchedEffect(q) { model.searchMentions(q) }
            if (q != null) {
                val people = model.mentionOptions(q)
                val searching = model.mentionSearching && q.isNotBlank()
                if (people.isNotEmpty() || searching) MentionList(people, searching) { a -> model.pick(a) }
            }
            model.replyingTo?.let { r ->
                Indicator(stringResource(R.string.style_cmt_replying, r.author.name.orEmpty()), AppColors.TextSub, stringResource(R.string.style_cmt_cancel_reply)) { model.cancelReply() }
            }
            if (model.editing != null) {
                Indicator(stringResource(R.string.style_cmt_editing), AppColors.Primary, stringResource(R.string.common_cancel)) { model.cancelEdit() }
            }
            InputBar(model) { focused = it }
        }
        InfoBubble(showInfo) { showInfo = false }
    }

    // ── 길게 누르기 메뉴 · 지우기 확인 ──
    model.menuTarget?.let { c ->
        ActionSheet(
            title = stringResource(if (c.isMine) R.string.community_my_comment else R.string.community_comment),
            actions = if (c.isMine) listOf(
                SheetAction(stringResource(R.string.style_cmt_edit), true) { model.edit(c) },
                SheetAction(stringResource(R.string.style_cmt_delete), false) { model.askDelete(c) },
            ) else listOfNotNull(
                SheetAction(stringResource(R.string.style_cmt_report), false) { model.report(c) },
                if (c.author.id != null) SheetAction(stringResource(R.string.style_cmt_block), false) { model.block(c) } else null,
            ),
            onDismiss = { model.menuTarget = null },
        )
    }
    CustomDialog(
        title = stringResource(R.string.style_cmt_delete_q), content = null,
        leftButtonText = stringResource(R.string.common_cancel), rightButtonText = stringResource(R.string.common_delete),
        buttonCount = 2, alignment = ContentAlignment.Middle, onDismiss = { model.deleteTarget = null },
        onLeftButtonClick = { model.deleteTarget = null }, onRightButtonClick = { model.confirmDelete() },
        showPopup = model.deleteTarget != null,
    )
}

// ── 머리 ──

@Composable
private fun Header(count: Int, onInfo: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(M.headerHeight)) {
        Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(M.headerGap)) {
            Text(stringResource(R.string.style_cmt_title), style = M.headerTitle, color = AppColors.TextHead)
            if (count > 0) Text("$count", style = M.headerTitle, color = AppColors.TextHint)
        }
        val label = stringResource(R.string.style_cmt_info_label)
        Box(
            Modifier.align(Alignment.CenterEnd).padding(end = M.infoTrailing).size(M.infoButton)
                .clip(CircleShape).border(1.dp, AppColors.DividerStrong, CircleShape)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onInfo)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Text("i", style = M.infoIcon, color = AppColors.TextHead)
        }
    }
}

@Composable
private fun InfoBubble(show: Boolean, onClose: () -> Unit) {
    AnimatedVisibility(show, enter = fadeIn(tween(M.INFO_FADE_MILLIS)), exit = fadeOut(tween(M.INFO_FADE_MILLIS))) {
        Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)) {
            Text(
                stringResource(R.string.style_cmt_info), style = M.infoText, color = Color.White, maxLines = 3,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = M.infoTop, end = M.infoBubbleTrailing)
                    .widthIn(max = M.infoMaxWidth).clip(RoundedCornerShape(M.infoRadius)).background(M.infoBg)
                    .padding(horizontal = M.infoPadH, vertical = M.infoPadV),
            )
        }
    }
}

// ── 목록 ──

@Composable
private fun CommentsList(model: StyleCommentsModel, onAuthor: (Long) -> Unit, onEmptyTap: () -> Unit) {
    when {
        !model.loadedOnce -> StyleCommentsSkeleton()
        model.visibleParents.isEmpty() && !model.cursor.hasMore -> Box(
            Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onEmptyTap),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.style_cmt_first), style = M.emptyText, color = AppColors.TextSub)
        }
        else -> FilledList(model, onAuthor)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilledList(model: StyleCommentsModel, onAuthor: (Long) -> Unit) {
    val scroll = LocalStyleCommentsScroll.current
    val listState = rememberLazyListState()
    val mentionNames = model.mentionPeople.mapNotNull { it.name }

    val rows = buildList {
        for (c in model.visibleParents) {
            add(Row_.Parent(c))
            val count = model.replyCount(c)
            val open = c.id in model.expanded
            val visible = model.visibleReplies(c.id)
            if (count > 0 || (open && visible.isNotEmpty())) {
                if (open) {
                    visible.forEach { add(Row_.Reply(it)) }
                    val rs = model.replies[c.id]
                    if (rs != null && (rs.cursor.hasMore || rs.loading)) add(Row_.MoreReplies(c.id, rs.loading))
                }
                add(Row_.Toggle(c, count, open, visible.firstOrNull()?.author?.image))
            }
        }
    }
    // 맨 위인지 — 시트 끌기 판정(맨 위 + 아래로일 때만 시트).
    LaunchedEffect(listState, scroll) {
        snapshotFlow { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 }.collect { scroll?.atTop = it }
    }
    DisposableEffect(scroll) { onDispose { scroll?.atTop = true } }
    CursorLoadMoreEffect(listState, canLoad = model.cursor.canAutoLoad && !model.loading) { model.loadMore() }
    // 보낸 직후·알림 댓글 — 그 줄을 가운데로.
    val target = model.scrollRequest
    LaunchedEffect(target, rows.size) {
        val id = target ?: return@LaunchedEffect
        val i = rows.indexOfFirst { it.key == "c$id" }
        if (i < 0) return@LaunchedEffect
        model.scrollRequest = null
        scrollToCenter(listState, i)
    }

    LazyColumn(Modifier.fillMaxSize(), state = listState, userScrollEnabled = scroll?.sheetDragging != true) {
        items(rows, key = { it.key }) { row ->
            val anim = Modifier.animateItem(fadeInSpec = tween(M.TOGGLE_MILLIS), placementSpec = tween(M.TOGGLE_MILLIS), fadeOutSpec = tween(M.TOGGLE_MILLIS))
            when (row) {
                is Row_.Parent -> ParentRow(row.c, model, mentionNames, onAuthor, anim.background(highlight(model, row.c.id)))
                is Row_.Reply -> ReplyRow(row.r, model, mentionNames, onAuthor, anim.background(highlight(model, row.r.id)))
                is Row_.MoreReplies -> ToggleLine(
                    anim, enabled = !row.loading, onClick = { model.loadMoreReplies(row.parentId) },
                ) { Text(stringResource(if (row.loading) R.string.common_loading else R.string.style_cmt_more_replies)) }
                is Row_.Toggle -> ToggleLine(anim, enabled = true, onClick = { model.toggleReplies(row.c.id) }) {
                    if (row.open) Text(stringResource(R.string.style_cmt_hide))
                    else {
                        StyleCommentAvatar(row.firstImage, M.toggleAvatar)
                        Text("·")
                        Text(stringResource(R.string.style_cmt_replies_n, row.count))
                    }
                }
            }
        }
        item(key = "footer") {
            CursorListFooter(
                loading = model.loading, error = model.error,
                hasMore = model.cursor.needsTap || model.error != null, onLoadMore = { model.loadMore() },
            )
        }
    }
}

private suspend fun scrollToCenter(state: LazyListState, index: Int) {
    // 줄이 그려지기 전이면 한 프레임 기다린다.
    snapshotFlow { state.layoutInfo.totalItemsCount }.filter { it > index }.first()
    state.animateScrollToItem(index)
    val info = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return
    val viewport = state.layoutInfo.viewportEndOffset - state.layoutInfo.viewportStartOffset
    val delta = info.offset + info.size / 2 - viewport / 2
    if (delta != 0) state.animateScrollBy(delta.toFloat())
}

@Composable
private fun highlight(model: StyleCommentsModel, id: Long): Color =
    if (model.highlightedId == id) AppColors.Primary.copy(alpha = M.HIGHLIGHT_OPACITY) else Color.Transparent

/** 접힘: "——  (첫 사람 사진) · 답글 N개" / 펼침: "——  접기" / 더 보기. 본댓글 글 칸(66)에 맞춘다. */
@Composable
private fun ToggleLine(modifier: Modifier, enabled: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    Row(
        modifier.fillMaxWidth().padding(start = M.replyIndent, bottom = M.toggleBottom),
    ) {
        Row(
            Modifier.heightIn(min = M.touchMin)
                .clickable(enabled = enabled, interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(M.toggleGap),
        ) {
            Box(Modifier.size(M.toggleLineWidth, 1.dp).background(AppColors.TextHint.copy(alpha = M.TOGGLE_LINE_OPACITY)))
            androidx.compose.material3.ProvideTextStyle(M.toggleText.copy(color = AppColors.TextHint)) { content() }
        }
    }
}

// ── 줄 ──

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ParentRow(c: CommunityComment, model: StyleCommentsModel, names: List<String>, onAuthor: (Long) -> Unit, modifier: Modifier) {
    val noRipple = remember { MutableInteractionSource() }
    val menu = { model.openMenu(c) }
    Row(
        modifier.fillMaxWidth()
            .combinedClickable(interactionSource = noRipple, indication = null, onClick = {}, onLongClick = menu)
            .padding(horizontal = M.rowPadH, vertical = M.rowPadV),
        horizontalArrangement = Arrangement.spacedBy(M.avatarGap),
    ) {
        StyleCommentAvatar(c.author.image, M.avatar, Modifier.authorTap(c, onAuthor, menu))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(M.lineGap)) {
            Row(horizontalArrangement = Arrangement.spacedBy(M.nameTimeGap), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (c.deleted) stringResource(R.string.community_comment_deleted_name) else c.author.name.orEmpty(),
                    style = M.nameText, color = if (c.deleted) AppColors.TextHint else AppColors.TextHead,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false).authorTap(c, onAuthor, menu),
                )
                Text(timeAgo(c.createdAt), style = M.timeText, color = AppColors.TextHint)
            }
            CommentBody(c, M.bodyText, names, onAuthor, onTap = { if (!c.deleted) model.startReply(c) }, onLong = menu)
            ActionLine(c, model, M.replyButtonText, AppColors.TextHint, menu)
        }
        StyleCommentHeart(c, M.heart, model)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReplyRow(r: CommunityComment, model: StyleCommentsModel, names: List<String>, onAuthor: (Long) -> Unit, modifier: Modifier) {
    val noRipple = remember { MutableInteractionSource() }
    val menu = { model.openMenu(r) }
    Row(
        modifier.fillMaxWidth()
            .combinedClickable(interactionSource = noRipple, indication = null, onClick = {}, onLongClick = menu)
            .padding(start = M.replyIndent, end = M.rowPadH, top = M.replyPadV, bottom = M.replyPadV),
        horizontalArrangement = Arrangement.spacedBy(M.replyAvatarGap),
    ) {
        StyleCommentAvatar(r.author.image, M.replyAvatar, Modifier.authorTap(r, onAuthor, menu))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(M.replyLineGap)) {
            Row(horizontalArrangement = Arrangement.spacedBy(M.nameTimeGap), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (r.deleted) stringResource(R.string.community_comment_deleted_name) else r.author.name.orEmpty(),
                    style = M.replyNameText, color = AppColors.TextHead,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false).authorTap(r, onAuthor, menu),
                )
                Text("·", style = M.replyTimeText, color = AppColors.TextSub)
                Text(timeAgo(r.createdAt), style = M.replyTimeText, color = AppColors.TextSub)
            }
            CommentBody(r, M.replyBodyText, names, onAuthor, onTap = { if (!r.deleted) model.startReply(r) }, onLong = menu)
            ActionLine(r, model, M.replyButtonSmall, AppColors.TextSub, menu)
        }
        StyleCommentHeart(r, M.replyHeart, model)
    }
}

@Composable
private fun bodyOf(c: CommunityComment): String =
    if (c.deleted && c.body.isBlank()) stringResource(R.string.style_cmt_gone) else c.body

/**
 * ★ 12-05 댓글 글 — @이름 색칠은 지금처럼(후보 이름 + 이 댓글 mentions). 이 댓글 mentions 에 있는 @이름만 눌리고
 *   누르면 그 사람 스타일 페이지([onAuthor], 작성자 사진·이름과 같은 길). 나머지 자리는 지금처럼 누르면 답글·길게 누르면 메뉴.
 *   mentions 가 없는 옛 댓글은 색만. TalkBack 은 태그마다 "{이름}님 스타일 보기" 동작.
 */
@Composable
private fun CommentBody(c: CommunityComment, style: TextStyle, names: List<String>, onAuthor: (Long) -> Unit, onTap: () -> Unit, onLong: () -> Unit) {
    val body = bodyOf(c)
    val links = if (c.deleted) emptyList() else c.mentions
    val text = remember(body, names, links) { mentionColored(body, names + links.map { it.name }, links = links) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val haptic = LocalHapticFeedback.current
    val tap by rememberUpdatedState(onTap)
    val long by rememberUpdatedState(onLong)
    val open by rememberUpdatedState(onAuthor)
    val actions = links.distinctBy { it.id }.map { m ->
        val label = stringResource(R.string.style_mention_profile, m.name)
        CustomAccessibilityAction(label) { open(m.id); true }
    }
    Text(
        text, style = style, color = if (c.deleted) AppColors.TextHint else AppColors.TextHead,
        onTextLayout = { layout = it },
        modifier = Modifier.fillMaxWidth()
            .pointerInput(text) {
                detectTapGestures(
                    onTap = { pos -> layout?.let { mentionLinkAt(text, it, pos) }?.let(open) ?: tap() },
                    onLongPress = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); long() },
                )
            }
            .then(if (actions.isEmpty()) Modifier else Modifier.semantics { customActions = actions }),
    )
}

/** 누른 자리가 태그(@이름) 글자 위면 그 사람 id. 줄 끝 빈 곳은 태그가 아니다(글자 칸 안인지 본다). */
private fun mentionLinkAt(text: AnnotatedString, layout: TextLayoutResult, pos: Offset): Long? {
    val o = layout.getOffsetForPosition(pos)
    return listOf(o, o - 1).firstNotNullOfOrNull { i ->
        if (i < 0 || i >= text.length || !layout.getBoundingBox(i).contains(pos)) null else mentionLinkAt(text, i)
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.authorTap(c: CommunityComment, onAuthor: (Long) -> Unit, onLong: () -> Unit): Modifier = composedNoRipple { src ->
    combinedClickable(interactionSource = src, indication = null, onClick = { c.author.id?.let(onAuthor) }, onLongClick = onLong)
}

private fun Modifier.composedNoRipple(block: Modifier.(MutableInteractionSource) -> Modifier): Modifier =
    composed { block(remember { MutableInteractionSource() }) }

/**
 * "답글 달기" 줄 — 내 댓글이면 오른쪽 끝에 [수정 글자][빨간 휴지통 16(누름 칸 28)] (PACERA CommentRow 와 같은 자리).
 *   남의 댓글·지운 댓글은 빈칸. 줄 높이는 늘 최소 28 이라 내 댓글이든 아니든 높이가 같다.
 */
@Composable
private fun ActionLine(c: CommunityComment, model: StyleCommentsModel, style: TextStyle, color: Color, onLong: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = M.touchMin), verticalAlignment = Alignment.CenterVertically) {
        ReplyButton(style, color, c.deleted, onLong) { model.startReply(c) }
        Spacer(Modifier.weight(1f))
        if (c.isMine && !c.deleted) {
            Box(
                Modifier.heightIn(min = M.touchMin).padding(horizontal = M.actionGap)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { model.startEdit(c) },
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.style_cmt_edit), style = style, color = color)
            }
            val deleteLabel = stringResource(R.string.style_cmt_delete)
            Box(
                Modifier.size(M.touchMin)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { model.askDelete(c) }
                    .semantics { contentDescription = deleteLabel },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Delete, null, tint = AppColors.Danger, modifier = Modifier.size(M.trashIcon))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReplyButton(style: TextStyle, color: Color, deleted: Boolean, onLong: () -> Unit, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = M.touchMin)
            .then(
                if (deleted) Modifier
                else Modifier.combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick, onLongClick = onLong),
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(stringResource(R.string.style_cmt_reply), style = style, color = if (deleted) Color.Transparent else color)
    }
}

/** 동그란 사진 — 없으면 회색 동그라미. 지운 댓글도 회색. */
@Composable
fun StyleCommentAvatar(url: String?, size: Dp, modifier: Modifier = Modifier) {
    if (url.isNullOrEmpty()) Box(modifier.size(size).clip(CircleShape).background(AppColors.Placeholder))
    else Avatar(url, size, modifier)
}

/** 댓글 하트 — 줄 오른쪽 첫 줄 높이. 누른 것은 Primary 채운 하트, 아니면 TextHint 빈 하트. 0 보다 크면 아래 작은 수. */
@Composable
private fun StyleCommentHeart(c: CommunityComment, size: Dp, model: StyleCommentsModel) {
    val haptic = LocalHapticFeedback.current
    val label = stringResource(R.string.style_cmt_like)
    Column(
        Modifier.sizeIn(minWidth = M.touchMin, minHeight = M.touchMin)
            .then(if (c.deleted) Modifier else Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                if (model.isLoggedIn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                model.toggleLike(c)
            })
            .semantics { contentDescription = "$label ${c.likeCount}" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(M.heartCountGap),
    ) {
        if (c.deleted) return@Column
        Icon(
            if (c.likedByMe) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, null,
            tint = if (c.likedByMe) AppColors.Primary else AppColors.TextHint, modifier = Modifier.size(size),
        )
        Text("${c.likeCount}", style = M.heartCount, color = if (c.likeCount > 0) AppColors.TextHint else Color.Transparent)
    }
}

/** 첫 쪽을 받는 동안 — 댓글 줄과 같은 자리(사진 40 · 이름 · 글 두 줄) 뼈대 4줄. 0.8초마다 1 ↔ 0.5 숨쉬기. */
@Composable
private fun StyleCommentsSkeleton() {
    val alpha by rememberInfiniteTransition(label = "skeleton").animateFloat(
        1f, 0.5f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "skeletonAlpha",
    )
    Column(
        Modifier.fillMaxSize().padding(start = M.rowPadH, end = M.rowPadH, top = M.skeletonTop)
            .then(Modifier.background(Color.Transparent)),
        verticalArrangement = Arrangement.spacedBy(M.skeletonRowGap),
    ) {
        repeat(M.SKELETON_ROWS) { i ->
            Row(horizontalArrangement = Arrangement.spacedBy(M.avatarGap)) {
                Box(Modifier.size(M.avatar).clip(CircleShape).background(AppColors.Placeholder.copy(alpha = alpha)))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(M.skeletonLineGap)) {
                    Bar(Modifier.width(M.skeletonNameWidth), alpha)
                    Bar(Modifier.fillMaxWidth(), alpha)
                    Bar(Modifier.width(M.skeletonShortWidths[i % M.skeletonShortWidths.size]), alpha)
                }
            }
        }
    }
}

@Composable
private fun Bar(modifier: Modifier, alpha: Float) {
    Box(modifier.height(M.skeletonLine).clip(RoundedCornerShape(6.dp)).background(AppColors.Placeholder.copy(alpha = alpha)))
}

// ── 글 안 @이름 칠하기 · 멘션 후보 ──

/**
 * 글 안 "@이름"(멘션 후보에 있는 이름)을 브랜드색으로. 긴 이름부터 — 짧은 이름이 긴 이름 일부를 먼저 칠하지 않게.
 * ★ 12-05 [links](댓글 mentions) 자리에는 [MENTION_TAG] 표(값 = 사람 id)를 단다 — [mentionLinkAt] 이 읽는다.
 */
internal fun mentionColored(s: String, names: List<String>, color: Color = AppColors.Primary, links: List<CommentMention> = emptyList()): AnnotatedString {
    val taken = BooleanArray(s.length)
    val spans = mutableListOf<IntRange>()
    for (name in names.filter { it.isNotEmpty() }.sortedByDescending { it.length }) {
        val token = "@$name"
        var from = 0
        while (true) {
            val at = s.indexOf(token, from)
            if (at < 0) break
            val end = at + token.length
            if ((at until end).none { taken[it] }) { for (k in at until end) taken[k] = true; spans += at until end }
            from = at + 1
        }
    }
    return buildAnnotatedString {
        append(s)
        spans.forEach { addStyle(SpanStyle(color = color), it.first, it.last + 1) }
        CommentMentions.spans(s, links).forEach { (r, id) -> addStringAnnotation(MENTION_TAG, id.toString(), r.first, r.last + 1) }
    }
}

internal const val MENTION_TAG = "mention"

/** ★ 12-05 글자 자리 [offset] 이 눌리는 태그 안이면 그 사람 id. */
internal fun mentionLinkAt(text: AnnotatedString, offset: Int): Long? =
    text.getStringAnnotations(MENTION_TAG, offset, offset + 1).firstOrNull()?.item?.toLongOrNull()

/** 입력 끝의 "@글자"(빈칸 없음, @ 앞은 처음이거나 빈칸) — 아니면 null. */
internal fun mentionQuery(text: String, focused: Boolean): String? {
    if (!focused) return null
    val at = text.lastIndexOf('@')
    if (at < 0) return null
    val q = text.substring(at + 1)
    if (q.any { it.isWhitespace() }) return null
    if (at > 0 && !text[at - 1].isWhitespace()) return null
    return q
}

internal fun mentionCandidates(people: List<CommunityAuthor>, q: String): List<CommunityAuthor> =
    if (q.isEmpty()) people else people.filter { it.name.orEmpty().contains(q, ignoreCase = true) }

internal fun pickMention(text: String, a: CommunityAuthor): String {
    val at = text.lastIndexOf('@')
    if (at < 0) return text
    return text.substring(0, at) + "@${a.name.orEmpty()} "
}

@Composable
private fun MentionList(people: List<CommunityAuthor>, searching: Boolean, onPick: (CommunityAuthor) -> Unit) {
    Column(Modifier.fillMaxWidth().background(AppColors.Surface)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(AppColors.Divider))
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = M.mentionMaxHeight)) {
            items(people.size, key = { i -> people[i].id ?: -i.toLong() - 1 }) { i ->
                val a = people[i]
                Row(
                    Modifier.fillMaxWidth()
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onPick(a) }
                        .padding(horizontal = M.rowPadH, vertical = M.mentionPadV),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(M.mentionGap),
                ) {
                    StyleCommentAvatar(a.image, M.mentionAvatar)
                    Text(a.name.orEmpty(), style = M.mentionText, color = AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            // ★ 12-05 서버에서 더 찾는 중 — 후보 아래 작은 도는 표시 + "찾는 중이에요".
            if (searching) item(key = "searching") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = M.rowPadH, vertical = M.mentionPadV),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(M.mentionGap),
                ) {
                    Box(Modifier.size(M.mentionAvatar), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AppColors.TextHint, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    }
                    Text(stringResource(R.string.style_mention_searching), style = M.mentionText, color = AppColors.TextHint)
                }
            }
        }
    }
}

// ── 답글/수정 표시 · 입력줄 ──

@Composable
private fun Indicator(text: String, color: Color, label: String, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = M.chipRowPadH, vertical = M.chipRowPadV),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(M.headerGap),
    ) {
        Text(
            text, style = M.chipText, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(M.chipRadius)).background(AppColors.SurfaceMuted)
                .padding(horizontal = M.chipPadH, vertical = M.chipPadV),
        )
        Box(
            Modifier.size(M.touchMin).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Close, null, tint = AppColors.TextSub, modifier = Modifier.size(M.chipClose))
        }
    }
}

/** 입력칸 @이름 칠하기 — 글자 자리는 그대로(Identity). */
private class MentionTransformation(private val names: List<String>) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText =
        TransformedText(mentionColored(text.text, names), OffsetMapping.Identity)
    override fun equals(other: Any?) = other is MentionTransformation && other.names == names
    override fun hashCode() = names.hashCode()
}

@Composable
private fun InputBar(model: StyleCommentsModel, onFocus: (Boolean) -> Unit) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    // 글은 모델(임시저장)이 주인 — 바깥에서 바뀌면(답글 "@이름 "·보낸 뒤 비움) 커서를 끝으로.
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(model.text, TextRange(model.text.length))) }
    if (value.text != model.text) value = TextFieldValue(model.text, TextRange(model.text.length))
    val names = (model.mentionPeople.mapNotNull { it.name } + model.picked.map { it.name }).distinct()
    val transformation = remember(names) { MentionTransformation(names) }
    val canSend = model.text.isNotBlank() && !model.sending

    LaunchedEffect(model.focusRequest) {
        if (!model.focusRequest) return@LaunchedEffect
        model.focusRequest = false
        // 시트가 막 열리는 중이면 입력칸이 아직 안 붙었다 — 한 프레임 뒤.
        delay(16)
        runCatching { focusRequester.requestFocus() }
        keyboard?.show()
    }

    Box(Modifier.fillMaxWidth().background(AppColors.Surface).padding(horizontal = M.inputOuterH, vertical = M.inputOuterV)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = M.inputMinHeight).clip(RoundedCornerShape(M.inputRadius)).background(AppColors.SurfaceMuted)
                .padding(start = M.inputPadLeading, end = M.inputPadTrailing, top = M.inputPadV, bottom = M.inputPadV),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(M.inputGap),
        ) {
            StyleCommentAvatar(model.myImage, M.inputAvatar)
            val hint = stringResource(R.string.style_cmt_hint)
            BasicTextField(
                value = value,
                onValueChange = { v ->
                    val cut = if (v.text.length > StyleCommentUseCase.COMMENT_MAX) v.copy(text = v.text.take(StyleCommentUseCase.COMMENT_MAX)) else v
                    value = cut
                    model.text = cut.text
                },
                textStyle = M.inputText.copy(color = AppColors.TextHead),
                cursorBrush = SolidColor(AppColors.Primary),
                maxLines = M.INPUT_MAX_LINES,
                visualTransformation = transformation,
                modifier = Modifier.weight(1f).padding(vertical = M.inputEditorPadV)
                    .focusRequester(focusRequester).onFocusChanged { onFocus(it.isFocused) },
                decorationBox = { inner ->
                    Box {
                        if (value.text.isEmpty()) Text(hint, style = M.inputText, color = AppColors.TextHint, maxLines = 1)
                        inner()
                    }
                },
            )
            val sendLabel = stringResource(R.string.style_cmt_send)
            Box(
                Modifier.size(M.sendSize).clip(CircleShape)
                    .background(if (canSend || model.sending) AppColors.Primary else AppColors.Placeholder)
                    .clickable(enabled = canSend, interactionSource = remember { MutableInteractionSource() }, indication = null) { model.submit() }
                    .semantics { contentDescription = sendLabel },
                contentAlignment = Alignment.Center,
            ) {
                if (model.sending) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                else Icon(Icons.Filled.ArrowUpward, null, tint = if (canSend) AppColors.TextOnPrimary else AppColors.TextHint, modifier = Modifier.size(M.sendIcon))
            }
        }
        // 비로그인 — 입력줄 어디를 눌러도 로그인으로(키보드를 띄우지 않는다).
        if (!model.isLoggedIn) Box(
            Modifier.matchParentSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { model.requireLogin() },
        )
    }
}
