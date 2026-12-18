package com.muyeon.app.ui.style

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.foundation.border
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Flag
import com.muyeon.app.ui.style.components.StyleMenuItem
import com.muyeon.app.ui.style.components.StyleMenuSheet
import com.muyeon.app.ui.style.components.StyleCircleBackButton
import com.muyeon.app.ui.style.components.StyleProductRow
import com.muyeon.app.ui.style.components.StyleShare
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.BuildConfig
import com.muyeon.app.R
import com.muyeon.app.common_components.dialog.ContentAlignment
import com.muyeon.app.common_components.dialog.CustomDialog
import com.muyeon.app.ui.common.MuyeonList
import com.muyeon.app.ui.community.BlockTarget
import com.muyeon.app.ui.community.ReportTarget
import com.muyeon.app.ui.components.Avatar
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.components.ReportSheet
import com.muyeon.app.ui.format.timeAgo
import com.muyeon.app.ui.style.components.StyleCardView
import com.muyeon.app.ui.style.comments.StyleCommentsLayer
import com.muyeon.app.ui.style.comments.StyleCommentsModel
import com.muyeon.app.ui.style.comments.StyleCommentsSheet
import com.muyeon.app.ui.style.components.StylePhotoPager
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.style.StylePost
import com.muyeon.domain.model.style.StyleTag
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-12-05 스타일 상세 — 흰 위 바(뒤로) · 작성자 줄 · (내 글) 조회·클릭 줄 + [통계 보기] · 사진 넘기기(누르면 칩 토글) ·
 *   [♡ N][댓글 N][관심] … [공유][⋯] · 본문 · 상품 목록 · 댓글 · "{이름}님의 다른 스타일".
 *   ★ 12-05 댓글 시트(iOS 2ffbb4c 1:1) — 상세 아래 댓글 목록·아래 입력줄을 뺐다. 버튼 줄 💬 · 본문 아래 "댓글 N개 모두 보기"
 *   (0개면 "첫 댓글을 남겨 보세요" — 시트 + 입력 커서)를 누르면 화면 안 레이어로 댓글 시트(comments/StyleCommentsSheet)가 열린다.
 *   알림(STYLE_COMMENT·STYLE_REPLY·STYLE_MENTION)으로 commentId 가 오면 글을 받자마자 시트를 열고 그 댓글로 내려가 칠한다.
 */
@Composable
fun StylePostScreen(
    onBack: () -> Unit,
    onLogin: (Long) -> Unit,
    onEdit: (Long) -> Unit,
    onInsights: (Long) -> Unit,
    onOpenUrl: (url: String, postId: Long?, tagId: Long?) -> Unit,
    onOpenPost: (Long) -> Unit,
    onOpenUser: (Long) -> Unit,
    viewModel: StylePostViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var reportResult by remember { mutableStateOf<String?>(null) }
    val reportDone = stringResource(R.string.report_done)
    val reportFailed = stringResource(R.string.report_failed)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { e ->
            when (e) {
                is StylePostEvent.Toast -> Toast.makeText(context, e.text, Toast.LENGTH_SHORT).show()
                is StylePostEvent.ToastRes -> Toast.makeText(context, e.res, Toast.LENGTH_SHORT).show()
                StylePostEvent.LoginRequired -> onLogin(viewModel.postId)
                StylePostEvent.Leave -> onBack()
                is StylePostEvent.Edit -> onEdit(e.id)
                is StylePostEvent.Insights -> onInsights(e.id)
                is StylePostEvent.OpenUrl -> onOpenUrl(e.url, e.postId, e.tagId)
                is StylePostEvent.ReportDone -> reportResult = if (e.ok) reportDone else (e.message ?: reportFailed)
                is StylePostEvent.PointsPending -> Toast.makeText(
                    context, context.getString(R.string.benefits_view_pending, com.muyeon.app.ui.points.PointsFormat.number(e.amount)), Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }
    // ★ 2026-12-08 5초 보기 — 화면이 맨 앞(RESUMED)일 때만 잰다. 다른 화면으로 가거나 앱이 뒤로 가면 멈춘다.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner, viewModel) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            when (e) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> viewModel.onVisible()
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> viewModel.onHidden()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs); viewModel.onHidden() }
    }
    // ★ 12-05 댓글 시트 이벤트
    LaunchedEffect(viewModel) {
        viewModel.comments.events.collect { e ->
            when (e) {
                is StyleCommentsModel.Event.Toast -> Toast.makeText(context, e.text, Toast.LENGTH_SHORT).show()
                is StyleCommentsModel.Event.ToastRes -> Toast.makeText(context, e.res, Toast.LENGTH_SHORT).show()
                StyleCommentsModel.Event.LoginRequired -> onLogin(viewModel.postId)
                is StyleCommentsModel.Event.CountDelta -> viewModel.bumpCommentCount(e.delta)
                is StyleCommentsModel.Event.Report -> viewModel.reportComment(e.comment)
                is StyleCommentsModel.Event.Block -> viewModel.blockCommentAuthor(e.comment)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(AppColors.Surface)) {
        // ★ 12-05 참고 화면(크림 게시물) — 동그라미 ← · 가운데 "게시물" · 오른쪽 ⋯ (팔로우 버튼은 팔로우 기능과 함께 이 자리에)
        PostTopBar(onBack = onBack, onMore = state.post?.let { { viewModel.openPostSheet(true) } })
        val post = state.post
        // ★ 12-05 보관 글에만 — 위 바 아래·사진 위 회색 한 줄 띠(목록 밖에 고정해 댓글 자리 계산은 그대로)
        if (post?.archived == true) ArchivedBanner()
        when {
            post == null && state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = AppColors.Primary) }
            post == null -> EmptyView(
                title = stringResource(R.string.style_load_failed),
                buttonText = stringResource(R.string.common_retry), onButton = viewModel::reload,
            )
            else -> {
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState) {
                    item(key = "photos") {
                        StylePhotoPager(
                            post.images, showTags = state.showTags, onToggleTags = viewModel::toggleTags, onTagClick = viewModel::openTag,
                            badge = post.bodyLabel, // ★ 12-06 사진 왼쪽 위 "172cm/78kg"
                        )
                    }
                    val tags = post.productTags  // ★ 12-05 같은 상품은 한 칸(사진 위 태그는 그대로)
                    if (tags.isNotEmpty()) item(key = "products") {
                        StyleProductStrip(tags) { viewModel.openTag(it) }
                    }
                    item(key = "actions") {
                        ActionRow(
                            post = post, busy = state.busy,
                            onLike = viewModel::likePost,
                            onComment = { viewModel.openComments() },
                            onScrap = viewModel::toggleScrap,
                            onShare = { sharePost(context, post.id) },
                        )
                    }
                    item(key = "author") { AuthorRow(post, onAuthor = onOpenUser) }
                    // ★ 12-05 조회·상품 클릭 줄은 화면에서 빼고 ⋯ 메뉴의 "통계 보기" 줄로 옮겼다
                    // ★ 12-06 제목(본문 위) · 본문 · 유형·스타일 칩(본문 아래)
                    post.title?.let { t ->
                        item(key = "title") {
                            Text(t, style = AppTypography.CardTitle16, color = AppColors.TextHead, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = Dimensions.gutter).padding(bottom = Dimensions.spacingS).testTag("style.post.title"))
                        }
                    }
                    if (post.body.isNotBlank()) item(key = "body") {
                        Text(post.body, style = AppTypography.Body15, color = AppColors.TextBody,
                            modifier = Modifier.padding(horizontal = Dimensions.gutter).padding(bottom = Dimensions.spacingL))
                    }
                    if (post.genre != null || post.styles.isNotEmpty()) item(key = "composeChips") {
                        com.muyeon.app.ui.style.write.StylePostChips(post.genre, post.styles,
                            Modifier.padding(horizontal = Dimensions.gutter).padding(bottom = Dimensions.spacingL))
                    }
                    // ★ 12-05 본문 아래 댓글 한 줄 — 누르면 댓글 시트(0개면 시트 + 입력 커서). 높이 고정 44(iOS StyleCommentsSummaryRow).
                    item(key = "commentsSummary") {
                        CommentsSummaryRow(post.commentCount) { viewModel.openComments(focus = post.commentCount == 0) }
                    }
                    if (state.others.isNotEmpty()) item(key = "others") {
                        HorizontalDivider(thickness = 8.dp, color = AppColors.SurfaceMuted, modifier = Modifier.padding(top = Dimensions.spacingL))
                        SectionTitle(stringResource(R.string.style_section_others, post.author.name ?: ""))
                        Column(Modifier.padding(horizontal = Dimensions.gutter), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.others.chunked(3).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    row.forEach { c -> StyleCardView(c, onClick = { onOpenPost(c.id) }, modifier = Modifier.weight(1f), compact = true) }
                                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                    item(key = "end") { Spacer(Modifier.height(Dimensions.spacing3XL)) }
                }
            }
        }
    }
    // ★ 12-05 댓글 시트 — 화면 안 레이어(시스템 시트 아님). 시트 안에서 작성자를 누르면 상대 스타일 페이지가 시트째로 덮고, 뒤로 오면 그대로.
    val comments = viewModel.comments
    // 시트가 열려 있는 동안 떠 있는 빠른 메뉴 버튼을 숨긴다(시트 목록·입력줄을 가리지 않게).
    androidx.compose.runtime.LaunchedEffect(comments.open) { com.muyeon.app.ui.assistant.AssistantOverlay.coveringSheetOpen = comments.open }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { com.muyeon.app.ui.assistant.AssistantOverlay.coveringSheetOpen = false } }
    if (comments.open) {
        StyleCommentsLayer(onClosed = { comments.open = false }) {
            StyleCommentsSheet(comments, postCommentCount = state.post?.commentCount, onAuthor = onOpenUser)
        }
    }
    }

    // ── 시트·확인창 ──
    val post = state.post
    if (state.postSheet && post != null) {
        // ★ 12-05 참고 화면(인스타 게시물 메뉴) — 묶음 카드 + 아이콘 줄, 위험한 것은 빨간색으로 맨 아래
        val save = StyleMenuItem(
            if (post.scrappedByMe) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
            stringResource(if (post.scrappedByMe) R.string.style_menu_unsave else R.string.style_menu_save), onClick = viewModel::toggleScrap,
        )
        val share = StyleMenuItem(Icons.Outlined.Share, stringResource(R.string.style_menu_share)) { sharePost(context, post.id) }
        val groups = if (post.isMine) listOf(
            listOf(save, share),
            listOf(
                // ★ 12-05 보관(인스타식) — 둘째 묶음 맨 위, 보관 글이면 같은 자리에 "보관 해제"
                StyleMenuItem(
                    Icons.Outlined.History,
                    stringResource(if (post.archived) R.string.style_menu_unarchive else R.string.style_menu_archive),
                    onClick = viewModel::toggleArchive,
                ),
                StyleMenuItem(Icons.Outlined.Edit, stringResource(R.string.style_menu_modify), onClick = viewModel::editPost),
                StyleMenuItem(
                    Icons.Outlined.BarChart, stringResource(R.string.style_menu_insights),
                    sub = post.stats?.let { stringResource(R.string.style_my_stats_line, it.viewCount, it.clickCount) },
                    onClick = viewModel::openInsights,
                ),
                StyleMenuItem(Icons.Outlined.Delete, stringResource(R.string.style_menu_remove), danger = true) { viewModel.askDeletePost(true) },
            ),
        ) else listOf(
            listOf(save, share),
            listOfNotNull(
                post.author.id?.let { uid ->
                    StyleMenuItem(Icons.Outlined.Block, stringResource(R.string.style_menu_block)) { viewModel.openBlock(BlockTarget(uid, post.author.name, leaveAfter = true)) }
                },
                StyleMenuItem(Icons.Outlined.Flag, stringResource(R.string.style_menu_report), danger = true) {
                    viewModel.openReport(ReportTarget(StylePostViewModel.REPORT_POST, post.id))
                },
            ),
        )
        StyleMenuSheet(groups, onDismiss = { viewModel.openPostSheet(false) })
    }
    if (state.report != null) ReportSheet(busy = state.busy, onSubmit = viewModel::submitReport, onDismiss = { viewModel.openReport(null) })

    Confirm(state.confirmDeletePost, stringResource(R.string.style_delete_q), stringResource(R.string.style_menu_delete),
        viewModel::deletePost, { viewModel.askDeletePost(false) })
    val block = state.block
    Confirm(
        block != null, stringResource(R.string.block_confirm_title, block?.name ?: stringResource(R.string.block_confirm_someone)),
        stringResource(R.string.block_button), viewModel::confirmBlock, { viewModel.openBlock(null) }, body = stringResource(R.string.block_confirm_body),
    )
    CustomDialog(
        title = reportResult.orEmpty(), content = null, leftButtonText = null, rightButtonText = stringResource(R.string.common_confirm),
        buttonCount = 1, alignment = ContentAlignment.Middle, onDismiss = { reportResult = null },
        onLeftButtonClick = {}, onRightButtonClick = { reportResult = null }, showPopup = reportResult != null,
    )
}

/** ★ 12-05 공유 주소 https://muyeon.co.kr/style/post/{id} — 앱 링크로 다시 상세가 열린다. */
private fun sharePost(context: android.content.Context, id: Long) = StyleShare.send(context, StyleShare.postUrl(id))

/** 위 바 — ★ 12-05 참고 화면: 왼쪽 흰 동그라미 ←(옅은 테두리), 가운데 "게시물", 오른쪽 ⋯. */
@Composable
private fun PostTopBar(onBack: () -> Unit, onMore: (() -> Unit)?) {
    Box(Modifier.fillMaxWidth().statusBarsPadding().height(60.dp).padding(horizontal = 12.dp)) {
        StyleCircleBackButton(onBack, Modifier.align(Alignment.CenterStart))
        Text(stringResource(R.string.style_post_title), style = AppTypography.Section16.copy(fontSize = 17.sp), color = AppColors.TextHead, modifier = Modifier.align(Alignment.Center))
        if (onMore != null) Icon(
            Icons.Filled.MoreHoriz, stringResource(R.string.common_more_menu), tint = AppColors.TextHead,
            modifier = Modifier.align(Alignment.CenterEnd).size(44.dp).clip(CircleShape).clickable(onClick = onMore).padding(10.dp),
        )
    }
}

/** ★ 12-05 보관 띠 — "보관한 게시물이에요. 나만 볼 수 있어요". */
@Composable
private fun ArchivedBanner() {
    Text(
        stringResource(R.string.style_archived_banner), style = AppTypography.Sub13, color = AppColors.TextSub,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth().background(AppColors.SurfaceMuted).padding(horizontal = Dimensions.gutter, vertical = 10.dp),
    )
}

/** 작성자 줄 — ★ 12-05 사진·이름을 누르면 상대 스타일 페이지. ★ 12-06 [onAuthor] null 이면 누르기 없음(미리보기). */
@Composable
internal fun AuthorRow(post: StylePost, onAuthor: ((Long) -> Unit)?) {
    val authorId = post.author.id
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter).padding(bottom = Dimensions.spacingM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f, fill = false).then(if (authorId != null && onAuthor != null) Modifier.clickable { onAuthor(authorId) } else Modifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(post.author.image, 32.dp)
            Spacer(Modifier.width(10.dp))
            Text(post.author.name.orEmpty(), style = AppTypography.Body14SemiBold, color = AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        }
        Spacer(Modifier.width(8.dp))
        Text(timeAgo(post.createdAt), style = AppTypography.Caption12, color = AppColors.TextHint)
    }
}

@Composable
private fun MyStatsLine(views: Int, clicks: Int, onInsights: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter).padding(bottom = Dimensions.spacingM)
            .clip(RoundedCornerShape(10.dp)).background(MuyeonList.fillBg).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.style_my_stats_line, views, clicks), style = AppTypography.Sub13SemiBold, color = AppColors.TextHead, modifier = Modifier.weight(1f))
        Text(stringResource(R.string.style_stats_button), style = AppTypography.Sub13SemiBold, color = AppColors.Primary, modifier = Modifier.clickable(onClick = onInsights))
    }
}

/** ★ 12-05 참고 화면 — 왼쪽 공유, 오른쪽 ♡ N · 댓글 N · 관심. ★ 12-06 [enabled] false 면 모두 누르기 없음(미리보기). */
@Composable
internal fun ActionRow(
    post: StylePost, busy: Boolean, onLike: () -> Unit, onComment: () -> Unit, onScrap: () -> Unit, onShare: () -> Unit,
    enabled: Boolean = true,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            Icons.Outlined.Share, stringResource(R.string.style_share), tint = AppColors.TextHead,
            modifier = Modifier.size(32.dp).clickable(enabled = enabled, onClick = onShare).padding(4.dp),
        )
        Spacer(Modifier.weight(1f))
        Row(Modifier.clickable(enabled = enabled && !busy, onClick = onLike).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (post.likedByMe) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                stringResource(if (post.likedByMe) R.string.common_like_cancel else R.string.common_like),
                tint = if (post.likedByMe) AppColors.Primary else AppColors.TextHead, modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text("${post.likeCount}", style = AppTypography.Body15.copy(fontWeight = FontWeight.SemiBold), color = AppColors.TextHead)
        }
        Row(Modifier.clickable(enabled = enabled, onClick = onComment).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.ChatBubbleOutline, stringResource(R.string.style_section_comments), tint = AppColors.TextHead, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(4.dp))
            Text("${post.commentCount}", style = AppTypography.Body15.copy(fontWeight = FontWeight.SemiBold), color = AppColors.TextHead)
        }
        Icon(
            if (post.scrappedByMe) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, stringResource(R.string.style_scrap),
            tint = AppColors.TextHead, modifier = Modifier.size(32.dp).clickable(enabled = enabled, onClick = onScrap).padding(3.dp),
        )
    }
}

/** ★ 12-05 "댓글 N개 모두 보기"(0개면 "첫 댓글을 남겨 보세요") — 14 Normal TextHint, 좌우 gutter, 높이 고정 44(iOS 같음). */
@Composable
internal fun CommentsSummaryRow(count: Int, onTap: (() -> Unit)?) {
    Box(
        Modifier.fillMaxWidth().height(44.dp)
            .clickable(enabled = onTap != null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { onTap?.invoke() }
            .padding(horizontal = Dimensions.gutter),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            if (count > 0) stringResource(R.string.style_cmt_all_n, count) else stringResource(R.string.style_cmt_first),
            style = AppTypography.Body14, color = AppColors.TextHint, maxLines = 1,
        )
    }
}

/**
 * ★ 12-05 사진 바로 아래 옆으로 미는 상품 줄 — 다음 상품이 살짝 보이게(하나뿐이면 꽉 채움), 아래 얇은 구분선.
 *   ★ 12-06 글쓰기 미리보기도 같이 쓴다(누르기 없음 = [onTag] 빈 함수).
 */
@Composable
internal fun StyleProductStrip(tags: List<StyleTag>, onTag: (StyleTag) -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cardW = if (tags.size == 1) maxWidth - Dimensions.gutter * 2 else maxWidth - Dimensions.gutter * 2 - ProductPeek
        androidx.compose.foundation.lazy.LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Dimensions.gutter),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(vertical = 12.dp),
        ) {
            items(tags.size, key = { tags[it].id ?: it.toLong() }) { i ->
                StyleProductRow(tags[i], Modifier.width(cardW)) { onTag(tags[i]) }
            }
        }
    }
    HorizontalDivider(thickness = 1.dp, color = AppColors.Divider)
}

/** 다음 상품 카드가 오른쪽에 보이는 폭. */
private val ProductPeek = 40.dp

@Composable
private fun SectionTitle(text: String) {
    Text(
        text, style = AppTypography.Section16, color = AppColors.TextHead,
        modifier = Modifier.padding(start = Dimensions.gutter, end = Dimensions.gutter, top = Dimensions.spacingL, bottom = Dimensions.spacingS),
    )
}

private fun buildTitle(brand: String?, name: String?): androidx.compose.ui.text.AnnotatedString? {
    if (brand == null && name == null) return null
    return androidx.compose.ui.text.buildAnnotatedString {
        brand?.let { b -> withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)) { append(b) } }
        if (brand != null && name != null) append("  ")
        name?.let { append(it) }
    }
}

internal fun domainOf(url: String): String =
    runCatching { android.net.Uri.parse(url).host?.removePrefix("www.") }.getOrNull() ?: url

@Composable
private fun Confirm(show: Boolean, title: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, body: String? = null) {
    CustomDialog(
        title = title, content = body, leftButtonText = stringResource(R.string.common_cancel), rightButtonText = confirm,
        buttonCount = 2, alignment = ContentAlignment.Middle, onDismiss = onDismiss,
        onLeftButtonClick = onDismiss, onRightButtonClick = onConfirm, showPopup = show,
    )
}
