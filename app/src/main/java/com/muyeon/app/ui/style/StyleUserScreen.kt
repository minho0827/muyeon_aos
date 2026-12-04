package com.muyeon.app.ui.style

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.common_components.dialog.ContentAlignment
import com.muyeon.app.common_components.dialog.CustomDialog
import com.muyeon.app.ui.components.Avatar
import com.muyeon.app.ui.components.CursorListFooter
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.components.ReportSheet
import com.muyeon.app.ui.style.components.StaggeredLoadMoreEffect
import com.muyeon.app.ui.style.components.StyleCardView
import com.muyeon.app.ui.style.components.StyleCircleBackButton
import com.muyeon.app.ui.style.components.StyleMenuItem
import com.muyeon.app.ui.style.components.StyleMenuSheet
import com.muyeon.app.ui.style.components.StyleProductRow
import com.muyeon.app.ui.style.components.StyleShare
import com.muyeon.app.ui.style.components.styleThumb
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.style.StyleUserPage
import org.koin.androidx.compose.koinViewModel

/** 격자 좌우 여백(카드) — 머리 줄은 여기에 [HeadInset] 을 더해 화면 기본 여백(gutter)에 맞춘다. */
private val GridInset = 12.dp
private val HeadInset = Dimensions.gutter - GridInset

/**
 * ★ 2026-12-05 상대 스타일 페이지(내 것도 같은 화면) — PACERA 상대 프로필 모양.
 *   위 바(← · ⋯) · 머리(사진 72 + 이름) · 버튼 줄(팔로우 자리 + 프로필 공유) · 숫자 두 칸(게시물 · 태그 상품) · 목록.
 *   자리·높이는 데이터가 있든 없든 고정(숫자는 받기 전 빈칸). 내가 차단한 사람은 머리 + "차단한 사용자예요" + [차단 해제].
 */
@Composable
fun StyleUserScreen(
    onBack: () -> Unit,
    onLogin: (Long) -> Unit,
    onOpenPost: (Long) -> Unit,
    onOpenUrl: (String) -> Unit,
    viewModel: StyleUserViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var reportResult by remember { mutableStateOf<String?>(null) }
    val reportDone = stringResource(R.string.report_done)
    val reportFailed = stringResource(R.string.report_failed)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { e ->
            when (e) {
                is StyleUserEvent.Toast -> Toast.makeText(context, e.text, Toast.LENGTH_SHORT).show()
                is StyleUserEvent.ToastRes -> Toast.makeText(
                    context, if (e.arg != null) context.getString(e.res, e.arg) else context.getString(e.res), Toast.LENGTH_SHORT,
                ).show()
                StyleUserEvent.LoginRequired -> onLogin(viewModel.userId)
                is StyleUserEvent.OpenUrl -> onOpenUrl(e.url)
                is StyleUserEvent.ReportDone -> reportResult = if (e.ok) reportDone else (e.message ?: reportFailed)
            }
        }
    }

    val page = state.page
    val shareTitle = page?.user?.name?.let { stringResource(R.string.style_user_share_title, it) }
    val share = { StyleShare.send(context, StyleShare.userUrl(viewModel.userId), shareTitle) }

    Column(Modifier.fillMaxSize().background(AppColors.Surface)) {
        TopBar(onBack = onBack, onMore = if (state.notFound) null else ({ viewModel.openMenu(true) }))
        when {
            state.notFound -> Unavailable(onBack)
            page == null && state.failed -> EmptyView(
                title = stringResource(R.string.style_load_failed),
                buttonText = stringResource(R.string.common_retry), onButton = viewModel::reload,
            )
            else -> Body(state, page, share = share, onOpenPost = onOpenPost, viewModel = viewModel)
        }
    }

    // ── 시트·확인창 ──
    if (state.menu && page != null) {
        val shareItem = StyleMenuItem(Icons.Outlined.Share, stringResource(R.string.style_profile_share)) { share() }
        val groups = if (page.isMe) listOf(listOf(shareItem)) else listOf(
            listOf(shareItem),
            listOf(
                StyleMenuItem(Icons.Outlined.Block, stringResource(R.string.style_menu_block)) { viewModel.askBlock(true) },
                StyleMenuItem(Icons.Outlined.Flag, stringResource(R.string.style_menu_report), danger = true) { viewModel.openReport(true) },
            ),
        )
        StyleMenuSheet(groups, onDismiss = { viewModel.openMenu(false) })
    }
    if (state.report != null) ReportSheet(busy = state.busy, onSubmit = viewModel::submitReport, onDismiss = { viewModel.openReport(false) })
    CustomDialog(
        title = stringResource(R.string.block_confirm_title, page?.user?.name ?: stringResource(R.string.block_confirm_someone)),
        content = stringResource(R.string.block_confirm_body),
        leftButtonText = stringResource(R.string.common_cancel), rightButtonText = stringResource(R.string.block_button),
        buttonCount = 2, alignment = ContentAlignment.Middle, onDismiss = { viewModel.askBlock(false) },
        onLeftButtonClick = { viewModel.askBlock(false) }, onRightButtonClick = viewModel::confirmBlock, showPopup = state.confirmBlock,
    )
    CustomDialog(
        title = reportResult.orEmpty(), content = null, leftButtonText = null, rightButtonText = stringResource(R.string.common_confirm),
        buttonCount = 1, alignment = ContentAlignment.Middle, onDismiss = { reportResult = null },
        onLeftButtonClick = {}, onRightButtonClick = { reportResult = null }, showPopup = reportResult != null,
    )
}

/** 위 바 — 왼쪽 44 흰 동그라미 ←(상세와 같은 부품), 오른쪽 44 ⋯. */
@Composable
private fun TopBar(onBack: () -> Unit, onMore: (() -> Unit)?) {
    Box(Modifier.fillMaxWidth().statusBarsPadding().height(60.dp).padding(horizontal = 12.dp)) {
        StyleCircleBackButton(onBack, Modifier.align(Alignment.CenterStart))
        if (onMore != null) Icon(
            Icons.Filled.MoreHoriz, stringResource(R.string.common_more_menu), tint = AppColors.TextHead,
            modifier = Modifier.align(Alignment.CenterEnd).size(44.dp).clip(CircleShape).clickable(onClick = onMore).padding(10.dp),
        )
    }
}

/** 404 — 나를 차단·탈퇴·없는 사람. */
@Composable
private fun Unavailable(onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = Dimensions.gutter).navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(stringResource(R.string.style_user_unavailable), style = AppTypography.Section16, color = AppColors.TextHead, textAlign = TextAlign.Center)
        Spacer(Modifier.height(Dimensions.spacingL))
        OutlineButton(stringResource(R.string.style_user_back), onClick = onBack, modifier = Modifier.width(120.dp))
    }
}

@Composable
private fun Body(
    state: StyleUserUiState,
    page: StyleUserPage?,
    share: () -> Unit,
    onOpenPost: (Long) -> Unit,
    viewModel: StyleUserViewModel,
) {
    val grid = rememberLazyStaggeredGridState()
    val part = if (state.tab == StyleUserTab.POSTS) state.posts.cursor to state.posts.loading else state.products.cursor to state.products.loading
    StaggeredLoadMoreEffect(grid, canLoad = part.first.canAutoLoad && !part.second, onLoadMore = viewModel::loadMore)
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        state = grid,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = GridInset, end = GridInset, bottom = Dimensions.spacing3XL),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalItemSpacing = 18.dp,
    ) {
        full("head") { Head(page) }
        if (page?.blockedByMe == true) {
            full("blocked") { Blocked(busy = state.busy, onUnblock = viewModel::unblock) }
            return@LazyVerticalStaggeredGrid
        }
        full("buttons") { Buttons(isMe = page?.isMe == true, onShare = share) }
        full("counts") { Counts(page, state.tab, viewModel::selectTab) }
        when (state.tab) {
            StyleUserTab.POSTS -> {
                val p = state.posts
                when {
                    p.firstLoading -> full("loading") { Loading() }
                    p.items.isEmpty() && p.error != null -> full("error") { Failed(viewModel::reload) }
                    p.items.isEmpty() -> full("empty") { Empty(stringResource(R.string.style_user_posts_empty)) }
                    else -> items(p.items, key = { "s${it.id}" }) { card -> StyleCardView(card, onClick = { onOpenPost(card.id) }) }
                }
                full("footer") { Footer(p.loading && p.items.isNotEmpty(), p.error.takeIf { p.items.isNotEmpty() }, p.cursor.needsTap, viewModel::loadMore) }
            }
            StyleUserTab.PRODUCTS -> {
                val p = state.products
                when {
                    p.firstLoading -> full("loading") { Loading() }
                    p.items.isEmpty() && p.error != null -> full("error") { Failed(viewModel::reload) }
                    p.items.isEmpty() -> full("empty") { Empty(stringResource(R.string.style_user_products_empty)) }
                    else -> items(p.items, key = { "t${it.tagId}" }, span = { StaggeredGridItemSpan.FullLine }) { item ->
                        StyleProductRow(
                            item.asTag(), Modifier.fillMaxWidth().padding(horizontal = HeadInset),
                            trailing = { CoverThumb(item.cover) { onOpenPost(item.postId) } },
                        ) { viewModel.openProduct(item) }
                    }
                }
                full("footer") { Footer(p.loading && p.items.isNotEmpty(), p.error.takeIf { p.items.isNotEmpty() }, p.cursor.needsTap, viewModel::loadMore) }
            }
        }
    }
}

private fun LazyStaggeredGridScope.full(key: String, content: @Composable () -> Unit) {
    item(key = key, span = StaggeredGridItemSpan.FullLine) { content() }
}

/** 머리 — 사진 72 동그라미 + 이름(18 굵게 1줄 …). 받기 전에도 같은 높이(기본 아바타 + 빈 이름). */
@Composable
private fun Head(page: StyleUserPage?) {
    Row(Modifier.fillMaxWidth().padding(horizontal = HeadInset).padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(page?.user?.image, 72.dp)
        Spacer(Modifier.width(16.dp))
        Text(
            page?.user?.name.orEmpty(), style = AppTypography.Section16.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            color = AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
    }
}

/** 버튼 줄(높이 40 고정) — 남: [팔로우 자리(안 보임, 다음 차수)] [프로필 공유] 반반 · 나: [프로필 공유] 한 칸. */
@Composable
private fun Buttons(isMe: Boolean, onShare: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(40.dp).padding(horizontal = HeadInset), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!isMe) {
            // 팔로우는 다음 차수 — 자리(폭·높이)만 잡고 안 보이게, 누를 수도 없다.
            OutlineButton(stringResource(R.string.style_user_follow), onClick = null, modifier = Modifier.weight(1f).fillMaxHeight().alpha(0f))
        }
        OutlineButton(stringResource(R.string.style_profile_share), onClick = onShare, modifier = Modifier.weight(1f).fillMaxHeight())
    }
}

/** 숫자 두 칸(높이 48 고정) — 고른 칸 굵게 + 아래 2 밑줄, 줄 아래 1 구분선(화면 끝까지). 숫자는 받기 전 빈칸. */
@Composable
private fun Counts(page: StyleUserPage?, tab: StyleUserTab, onSelect: (StyleUserTab) -> Unit) {
    Column(Modifier.fullBleed(GridInset)) {
        Row(Modifier.fillMaxWidth().height(48.dp)) {
            CountCell(stringResource(R.string.style_user_posts), page?.postCount, tab == StyleUserTab.POSTS, Modifier.weight(1f)) { onSelect(StyleUserTab.POSTS) }
            CountCell(stringResource(R.string.style_user_products), page?.productCount, tab == StyleUserTab.PRODUCTS, Modifier.weight(1f)) { onSelect(StyleUserTab.PRODUCTS) }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(AppColors.Divider))
    }
}

@Composable
private fun CountCell(label: String, count: Int?, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.fillMaxHeight().clickable(onClick = onClick)) {
        val style = AppTypography.Body15.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
        val color = if (on) AppColors.TextHead else AppColors.TextSub
        Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = style, color = color, maxLines = 1)
            Spacer(Modifier.width(4.dp))
            // 받기 전에는 "0" 대신 빈칸(같은 높이)
            Text(count?.toString() ?: " ", style = style, color = color, maxLines = 1)
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp).background(if (on) AppColors.TextHead else Color.Transparent))
    }
}

/** 내가 차단한 사람 — 숫자·목록 없이 안내 + [차단 해제]. */
@Composable
private fun Blocked(busy: Boolean, onUnblock: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = 48.dp, start = HeadInset, end = HeadInset),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.style_user_blocked), style = AppTypography.Body15, color = AppColors.TextSub)
        Spacer(Modifier.height(Dimensions.spacingL))
        OutlineButton(stringResource(R.string.style_user_unblock), onClick = if (busy) null else onUnblock, modifier = Modifier.width(120.dp).height(40.dp))
    }
}

/** 태그 상품 줄 오른쪽 — 그 글 표지(40). 누르면 그 글 상세. */
@Composable
private fun CoverThumb(url: String?, onClick: () -> Unit) {
    val label = stringResource(R.string.style_user_open_post)
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(6.dp)).background(AppColors.ImagePlaceholder).clickable(onClickLabel = label, onClick = onClick),
    ) { RemoteImage(styleThumb(url), Modifier.fillMaxSize()) }
}

@Composable
private fun OutlineButton(text: String, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier.height(40.dp).clip(shape).border(1.dp, AppColors.ChipBorder, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = AppTypography.Body14SemiBold, color = AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = AppColors.Primary, modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun Empty(text: String) {
    Text(
        text, style = AppTypography.Body14, color = AppColors.TextHint, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
    )
}

@Composable
private fun Failed(onRetry: () -> Unit) {
    EmptyView(title = stringResource(R.string.common_list_failed), buttonText = stringResource(R.string.common_retry), onButton = onRetry)
}

@Composable
private fun Footer(loading: Boolean, error: String?, needsTap: Boolean, onLoadMore: () -> Unit) {
    CursorListFooter(loading = loading, error = error, hasMore = needsTap || error != null, onLoadMore = onLoadMore)
}

/** 격자 좌우 여백([inset])을 넘어 화면 끝까지 그린다(구분선용). */
private fun Modifier.fullBleed(inset: Dp): Modifier = layout { measurable, constraints ->
    val extra = (inset * 2).roundToPx()
    val w = constraints.maxWidth + extra
    val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}
