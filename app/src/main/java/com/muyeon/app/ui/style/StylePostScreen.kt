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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import com.muyeon.app.ui.community.components.CommentCallbacks
import com.muyeon.app.ui.community.components.CommunityCommentThread
import com.muyeon.app.ui.components.ActionSheet
import com.muyeon.app.ui.components.Avatar
import com.muyeon.app.ui.components.CursorListFooter
import com.muyeon.app.ui.components.CursorLoadMoreEffect
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.components.InputWithButton
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.components.ReportSheet
import com.muyeon.app.ui.components.SheetAction
import com.muyeon.app.ui.format.timeAgo
import com.muyeon.app.ui.style.components.StyleCardView
import com.muyeon.app.ui.style.components.StylePhotoPager
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.style.StylePost
import com.muyeon.domain.model.style.StyleTag
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-12-05 스타일 상세 — 흰 위 바(뒤로) · 작성자 줄 · (내 글) 조회·클릭 줄 + [통계 보기] · 사진 넘기기(누르면 칩 토글) ·
 *   [♡ N][댓글 N][관심] … [공유][⋯] · 본문 · 상품 목록 · 댓글 · "{이름}님의 다른 스타일" · 아래 댓글 입력줄.
 */
@Composable
fun StylePostScreen(
    onBack: () -> Unit,
    onLogin: (Long) -> Unit,
    onEdit: (Long) -> Unit,
    onInsights: (Long) -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenPost: (Long) -> Unit,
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
                is StylePostEvent.OpenUrl -> onOpenUrl(e.url)
                is StylePostEvent.ReportDone -> reportResult = if (e.ok) reportDone else (e.message ?: reportFailed)
            }
        }
    }
    CursorLoadMoreEffect(listState, canLoad = state.commentCursor.canAutoLoad && !state.commentsLoading, onLoadMore = { viewModel.loadComments() })

    val cb = CommentCallbacks(
        onEditText = viewModel::onEditText,
        onSaveEdit = viewModel::saveEdit,
        onCancelEdit = viewModel::cancelEdit,
        onMore = { viewModel.openCommentSheet(it) },
        onLike = viewModel::likeComment,
        onReply = viewModel::openReply,
        onAuthor = {},
        onReplyText = viewModel::onReplyText,
        onSendReply = viewModel::addReply,
        onToggleReplies = viewModel::toggleReplies,
        onMoreReplies = { viewModel.loadReplies(it) },
    )

    Column(Modifier.fillMaxSize().background(AppColors.Surface).imePadding()) {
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
                        StylePhotoPager(post.images, showTags = state.showTags, onToggleTags = viewModel::toggleTags, onTagClick = viewModel::openTag)
                    }
                    val tags = post.allTags
                    if (tags.isNotEmpty()) item(key = "products") {
                        // ★ 12-05 사진 바로 아래 옆으로 미는 상품 줄 — 다음 상품이 살짝 보이게(하나뿐이면 꽉 채움), 아래 얇은 구분선
                        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val cardW = if (tags.size == 1) maxWidth - Dimensions.gutter * 2 else maxWidth - Dimensions.gutter * 2 - ProductPeek
                            androidx.compose.foundation.lazy.LazyRow(
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Dimensions.gutter),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(vertical = 12.dp),
                            ) {
                                items(tags.size, key = { tags[it].id ?: it.toLong() }) { i ->
                                    ProductRow(tags[i], Modifier.width(cardW)) { viewModel.openTag(tags[i]) }
                                }
                            }
                        }
                        HorizontalDivider(thickness = 1.dp, color = AppColors.Divider)
                    }
                    item(key = "actions") {
                        ActionRow(
                            post = post, busy = state.busy,
                            onLike = viewModel::likePost,
                            onComment = { listState.requestScrollToItem(commentsIndex(post)) },
                            onScrap = viewModel::toggleScrap,
                            onShare = { sharePost(context, post.id) },
                        )
                    }
                    item(key = "author") { AuthorRow(post) }
                    // ★ 12-05 조회·상품 클릭 줄은 화면에서 빼고 ⋯ 메뉴의 "통계 보기" 줄로 옮겼다
                    if (post.body.isNotBlank()) item(key = "body") {
                        Text(post.body, style = AppTypography.Body15, color = AppColors.TextBody,
                            modifier = Modifier.padding(horizontal = Dimensions.gutter).padding(bottom = Dimensions.spacingL))
                    }
                    item(key = "commentHead") {
                        HorizontalDivider(thickness = 8.dp, color = AppColors.SurfaceMuted)
                        SectionTitle(stringResource(R.string.style_section_comments_count, post.commentCount))
                    }
                    if (state.comments.isEmpty()) item(key = "commentEmpty") {
                        Text(
                            stringResource(
                                when {
                                    state.commentsLoading -> R.string.community_comments_loading
                                    state.commentsError != null -> R.string.community_comments_failed
                                    else -> R.string.style_comments_empty
                                },
                            ),
                            style = AppTypography.Body14, color = AppColors.TextHint,
                            modifier = Modifier.padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingS),
                        )
                    }
                    items(state.comments, key = { "c${it.id}" }) { c ->
                        CommunityCommentThread(
                            comment = c, replies = state.replies[c.id], replyTo = state.replyTo, replyText = state.replyText,
                            editId = state.editId, editText = state.editText, busy = state.busy, cb = cb,
                            modifier = Modifier.padding(horizontal = Dimensions.gutter),
                        )
                    }
                    item(key = "commentFooter") {
                        CursorListFooter(
                            loading = state.commentsLoading && state.comments.isNotEmpty(),
                            error = state.commentsError.takeIf { state.comments.isNotEmpty() },
                            hasMore = state.commentCursor.needsTap || (state.commentsError != null && state.comments.isNotEmpty()),
                            onLoadMore = { viewModel.loadComments() },
                        )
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
                // 아래 댓글 입력줄(늘 보인다).
                HorizontalDivider(thickness = 1.dp, color = AppColors.Divider)
                InputWithButton(
                    value = state.text, onValueChange = viewModel::onText,
                    placeholder = stringResource(R.string.style_comment_hint), buttonText = stringResource(R.string.style_comment_submit),
                    onButton = viewModel::addComment, enabled = !state.busy, maxLength = 1000,
                    modifier = Modifier.navigationBarsPadding().padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingS),
                )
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
    state.myCommentSheet?.let { c ->
        ActionSheet(
            title = stringResource(R.string.community_my_comment),
            actions = listOf(
                SheetAction(stringResource(R.string.common_edit), true) { viewModel.startEdit(c) },
                SheetAction(stringResource(R.string.common_delete), false) { viewModel.askDeleteComment(c) },
            ),
            onDismiss = { viewModel.openCommentSheet(null) },
        )
    }
    state.otherCommentSheet?.let { c ->
        val authorId = c.author.id
        ActionSheet(
            title = stringResource(R.string.community_comment),
            actions = listOfNotNull(
                SheetAction(stringResource(R.string.report_submit), false) { viewModel.openReport(ReportTarget(StylePostViewModel.REPORT_COMMENT, c.id)) },
                if (authorId != null) SheetAction(stringResource(R.string.block_button), true) {
                    viewModel.openBlock(BlockTarget(authorId, c.author.name, leaveAfter = false))
                } else null,
            ),
            onDismiss = { viewModel.openCommentSheet(null) },
        )
    }
    if (state.report != null) ReportSheet(busy = state.busy, onSubmit = viewModel::submitReport, onDismiss = { viewModel.openReport(null) })

    Confirm(state.confirmDeleteComment != null, stringResource(R.string.community_delete_comment_q), stringResource(R.string.common_delete),
        viewModel::confirmDeleteComment, viewModel::dismissDeleteComment)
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

/** 댓글 머리 자리(LazyColumn 순서) — 댓글 수를 누르면 그리로 내린다. */
private fun commentsIndex(p: StylePost): Int =
    3 + (if (p.allTags.isNotEmpty()) 1 else 0) + (if (p.body.isNotBlank()) 1 else 0)

private fun sharePost(context: android.content.Context, id: Long) {
    val url = BuildConfig.API_BASE_URL.trimEnd('/') + "/style/post/$id"
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
    runCatching { context.startActivity(Intent.createChooser(send, null)) }
}

/** 위 바 — ★ 12-05 참고 화면: 왼쪽 흰 동그라미 ←(옅은 테두리), 가운데 "게시물", 오른쪽 ⋯. */
@Composable
private fun PostTopBar(onBack: () -> Unit, onMore: (() -> Unit)?) {
    Box(Modifier.fillMaxWidth().statusBarsPadding().height(60.dp).padding(horizontal = 12.dp)) {
        Box(
            Modifier.align(Alignment.CenterStart).size(44.dp).shadow(2.dp, CircleShape).clip(CircleShape).background(AppColors.Surface)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back), tint = AppColors.TextHead, modifier = Modifier.size(24.dp))
        }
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

@Composable
private fun AuthorRow(post: StylePost) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter).padding(bottom = Dimensions.spacingM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(post.author.image, 32.dp)
        Spacer(Modifier.width(10.dp))
        Text(post.author.name.orEmpty(), style = AppTypography.Body14SemiBold, color = AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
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

/** ★ 12-05 참고 화면 — 왼쪽 공유, 오른쪽 ♡ N · 댓글 N · 관심. */
@Composable
private fun ActionRow(post: StylePost, busy: Boolean, onLike: () -> Unit, onComment: () -> Unit, onScrap: () -> Unit, onShare: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            Icons.Outlined.Share, stringResource(R.string.style_share), tint = AppColors.TextHead,
            modifier = Modifier.size(32.dp).clickable(onClick = onShare).padding(4.dp),
        )
        Spacer(Modifier.weight(1f))
        Row(Modifier.clickable(enabled = !busy, onClick = onLike).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (post.likedByMe) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                stringResource(if (post.likedByMe) R.string.common_like_cancel else R.string.common_like),
                tint = if (post.likedByMe) AppColors.Primary else AppColors.TextHead, modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text("${post.likeCount}", style = AppTypography.Body15.copy(fontWeight = FontWeight.SemiBold), color = AppColors.TextHead)
        }
        Row(Modifier.clickable(onClick = onComment).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.ChatBubbleOutline, stringResource(R.string.style_section_comments), tint = AppColors.TextHead, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(4.dp))
            Text("${post.commentCount}", style = AppTypography.Body15.copy(fontWeight = FontWeight.SemiBold), color = AppColors.TextHead)
        }
        Icon(
            if (post.scrappedByMe) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, stringResource(R.string.style_scrap),
            tint = AppColors.TextHead, modifier = Modifier.size(32.dp).clickable(onClick = onScrap).padding(3.dp),
        )
    }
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

/**
 * 상품 한 칸 — ★ 12-05 참고 화면(크림): 테두리 없이 왼쪽 72 네모(상품 사진 → 로고 → 태그 아이콘),
 *   이름 1줄(넘치면 …) / 가격 굵게 / 브랜드·쇼핑몰(회색). 누르면 칩과 같은 앱 안 브라우저.
 */
@Composable
private fun ProductRow(tag: StyleTag, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(modifier.height(72.dp).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        val thumb = tag.thumb
        if (thumb != null) com.muyeon.app.ui.style.components.StyleBrandLogo(thumb, 72.dp)
        else Box(
            Modifier.size(72.dp).clip(RoundedCornerShape(8.dp)).background(AppColors.SurfaceMuted),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.LocalOffer, null, tint = AppColors.TextHint, modifier = Modifier.size(24.dp)) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            // ★ 12-05 세 줄 자리는 늘 같다 — 가격 등이 없어도 빈 줄로 높이를 지킨다
            Text(
                tag.name ?: tag.brand ?: domainOf(tag.url), style = AppTypography.Body15, color = AppColors.TextBody,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                tag.price?.let { stringResource(R.string.style_price_format, com.muyeon.domain.model.style.formatStylePrice(it)) }.orEmpty(),
                style = AppTypography.Body15.copy(fontWeight = FontWeight.Bold, fontSize = 17.sp), color = AppColors.TextHead, maxLines = 1,
            )
            val sub = listOfNotNull(tag.brand.takeIf { tag.name != null }, domainOf(tag.url)).joinToString(" · ")
            Text(sub, style = AppTypography.Sub13, color = AppColors.TextHint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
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
