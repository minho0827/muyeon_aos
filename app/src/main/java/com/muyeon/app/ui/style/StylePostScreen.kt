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
        MainTopBar(title = stringResource(R.string.tab_style), primary = false, onBack = onBack)
        val post = state.post
        when {
            post == null && state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = AppColors.Primary) }
            post == null -> EmptyView(
                title = stringResource(R.string.style_load_failed),
                buttonText = stringResource(R.string.common_retry), onButton = viewModel::reload,
            )
            else -> {
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState) {
                    item(key = "author") { AuthorRow(post, onMore = { viewModel.openPostSheet(true) }) }
                    if (post.isMine && post.stats != null) item(key = "mine") {
                        MyStatsLine(post.stats!!.viewCount, post.stats!!.clickCount, onInsights = viewModel::openInsights)
                    }
                    item(key = "photos") {
                        StylePhotoPager(post.images, showTags = state.showTags, onToggleTags = viewModel::toggleTags, onTagClick = viewModel::openTag)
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
                    if (post.body.isNotBlank()) item(key = "body") {
                        Text(post.body, style = AppTypography.Body15, color = AppColors.TextBody,
                            modifier = Modifier.padding(horizontal = Dimensions.gutter).padding(bottom = Dimensions.spacingL))
                    }
                    val tags = post.allTags
                    if (tags.isNotEmpty()) item(key = "products") {
                        SectionTitle(stringResource(R.string.style_section_products))
                        tags.forEach { t -> ProductRow(t) { viewModel.openTag(t) } }
                        Spacer(Modifier.height(Dimensions.spacingS))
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
        if (post.isMine) ActionSheet(
            title = stringResource(R.string.style_my_post),
            actions = listOf(
                SheetAction(stringResource(R.string.style_menu_edit), true, viewModel::editPost),
                SheetAction(stringResource(R.string.style_menu_stats), true, viewModel::openInsights),
                SheetAction(stringResource(R.string.style_menu_delete), false) { viewModel.askDeletePost(true) },
            ),
            onDismiss = { viewModel.openPostSheet(false) },
        ) else ActionSheet(
            title = stringResource(R.string.style_other_post),
            actions = listOfNotNull(
                SheetAction(stringResource(R.string.report_submit), false) { viewModel.openReport(ReportTarget(StylePostViewModel.REPORT_POST, post.id)) },
                post.author.id?.let { uid ->
                    SheetAction(stringResource(R.string.block_button), true) { viewModel.openBlock(BlockTarget(uid, post.author.name, leaveAfter = true)) }
                },
            ),
            onDismiss = { viewModel.openPostSheet(false) },
        )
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
    3 + (if (p.isMine && p.stats != null) 1 else 0) + (if (p.body.isNotBlank()) 1 else 0) + (if (p.allTags.isNotEmpty()) 1 else 0)

private fun sharePost(context: android.content.Context, id: Long) {
    val url = BuildConfig.API_BASE_URL.trimEnd('/') + "/style/post/$id"
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
    runCatching { context.startActivity(Intent.createChooser(send, null)) }
}

@Composable
private fun AuthorRow(post: StylePost, onMore: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(post.author.image, 36.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(post.author.name.orEmpty(), style = AppTypography.Body14SemiBold, color = AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(timeAgo(post.createdAt), style = AppTypography.Caption12, color = AppColors.TextHint)
        }
        Icon(
            Icons.Filled.MoreHoriz, stringResource(R.string.common_more_menu), tint = AppColors.TextSub,
            modifier = Modifier.size(28.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onMore).padding(2.dp),
        )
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

@Composable
private fun ActionRow(post: StylePost, busy: Boolean, onLike: () -> Unit, onComment: () -> Unit, onScrap: () -> Unit, onShare: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.clickable(enabled = !busy, onClick = onLike).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (post.likedByMe) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                stringResource(if (post.likedByMe) R.string.common_like_cancel else R.string.common_like),
                tint = if (post.likedByMe) AppColors.Primary else AppColors.TextHead, modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text("${post.likeCount}", style = AppTypography.Body14SemiBold, color = AppColors.TextHead)
        }
        Row(Modifier.clickable(onClick = onComment).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.ChatBubbleOutline, stringResource(R.string.style_section_comments), tint = AppColors.TextHead, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(4.dp))
            Text("${post.commentCount}", style = AppTypography.Body14SemiBold, color = AppColors.TextHead)
        }
        Spacer(Modifier.weight(1f))
        Icon(
            Icons.Outlined.Share, stringResource(R.string.style_share), tint = AppColors.TextHead,
            modifier = Modifier.size(30.dp).clickable(onClick = onShare).padding(3.dp),
        )
        Icon(
            if (post.scrappedByMe) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, stringResource(R.string.style_scrap),
            tint = AppColors.TextHead, modifier = Modifier.size(30.dp).clickable(onClick = onScrap).padding(3.dp),
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text, style = AppTypography.Section16, color = AppColors.TextHead,
        modifier = Modifier.padding(start = Dimensions.gutter, end = Dimensions.gutter, top = Dimensions.spacingL, bottom = Dimensions.spacingS),
    )
}

/**
 * 상품 한 줄 — ★ 12-05 왼쪽 56 네모(상품 사진 → 로고 → 태그 아이콘), brand(굵게 회색) / 이름(2줄) / 가격(굵게) / 쇼핑몰 도메인, ›.
 *   누르면 칩과 같은 앱 안 브라우저.
 */
@Composable
private fun ProductRow(tag: StyleTag, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Dimensions.gutter, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val thumb = tag.thumb
        if (thumb != null) com.muyeon.app.ui.style.components.StyleBrandLogo(thumb, 56.dp)
        else Box(
            Modifier.size(56.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).background(AppColors.SurfaceMuted),
            contentAlignment = Alignment.Center,
        ) { Icon(androidx.compose.material.icons.Icons.Filled.LocalOffer, null, tint = AppColors.TextHint, modifier = Modifier.size(22.dp)) }
        Box(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            if (tag.brand != null && tag.name != null) {
                Text(tag.brand!!, style = AppTypography.Caption12.copy(fontWeight = FontWeight.Bold), color = AppColors.TextSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                tag.name ?: tag.brand ?: domainOf(tag.url), style = AppTypography.Body14, color = AppColors.TextHead,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            tag.price?.let {
                Text(
                    stringResource(R.string.style_price_format, com.muyeon.domain.model.style.formatStylePrice(it)),
                    style = AppTypography.Body15.copy(fontWeight = FontWeight.Bold), color = AppColors.TextHead,
                )
            }
            Text(domainOf(tag.url), style = AppTypography.Caption12, color = AppColors.TextHint, maxLines = 1)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = AppColors.TextHint, modifier = Modifier.size(20.dp))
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
