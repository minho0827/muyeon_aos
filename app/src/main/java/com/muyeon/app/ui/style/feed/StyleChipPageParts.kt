package com.muyeon.app.ui.style.feed

import com.muyeon.domain.common.CursorState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.CursorListFooter
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.style.components.PHOTO_FADE_MS
import com.muyeon.app.ui.style.components.StaggeredLoadMoreEffect
import com.muyeon.app.ui.style.components.StyleCardView
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/*
 * ★ 2026-12-05 3차 칩 페이지(스타일 탭 칩 한 장 · 검색 결과) — 상태 4가지를 따로 된 부품으로:
 *   [StyleSkeletonGrid](로딩 뼈대) · [StyleCardGrid](내용) · [StylePageEmpty](빈 화면) · [StylePageError](오류 + 다시 시도).
 *   [StyleChipPageView] 는 상태에 맞는 부품 하나만 고르고, 모두 Pull-to-Refresh 안에 둔다(1쪽부터 다시).
 */

/**
 * ★ 2026-12-08 [전체] 칩 첫 쪽에 끼우는 카드 — 이벤트 카드(2번째 칸) · 첫 스타일 올리기 카드(4번째 칸). 다른 칩·검색은 null.
 * @param gift null 이면 이벤트 카드 없음.
 * @param firstPostAmount null 이면 500P 카드 없음.
 */
data class StyleGridExtras(
    val gift: com.muyeon.app.ui.gift.GiftCardUiState?,
    val firstPostAmount: Long?,
    val onGift: () -> Unit,
    val onFirstPost: () -> Unit,
    /** ★ 12-09 글 사이에 섞을 이벤트 카드(GiftRules.feedEventCards) · 누르면 상세 주소로. */
    val eventCards: List<com.muyeon.domain.model.gift.GiftEventCard> = emptyList(),
    val onEventCard: (com.muyeon.domain.model.gift.GiftEventCard) -> Unit = {},
)

/** 빈 화면 문구·버튼(칩마다 다르다). */
data class StylePageEmptyText(val title: String, val sub: String? = null, val button: String? = null, val onButton: (() -> Unit)? = null)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StyleChipPageView(
    page: StyleChipPage,
    gridState: LazyStaggeredGridState,
    empty: StylePageEmptyText,
    errorTitle: String,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onOpen: (Long) -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    onAuthor: ((Long) -> Unit)? = null,
    /** 새 글 알약 — 스타일 탭만(검색 결과는 null). */
    onShowPending: (() -> Unit)? = null,
    /** ★ 12-08 [전체] 칩 카드(이벤트 · 500P). */
    extras: StyleGridExtras? = null,
) {
    PullToRefreshBox(isRefreshing = page.refreshing, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        when (val ui = page.ui) {
            StyleChipUiState.Loading -> StyleSkeletonGrid(bottomPadding)
            is StyleChipUiState.Content -> StyleCardGrid(ui, gridState, onLoadMore, onOpen, onAuthor, bottomPadding, extras)
            // ★ 12-09 글이 없어도 이벤트 카드가 있으면 카드만 보인다(빈 화면 대신).
            StyleChipUiState.Empty -> if (extras?.eventCards.isNullOrEmpty()) StylePageEmpty(empty)
                else StyleCardGrid(StyleChipUiState.Content(emptyList(), CursorState(loaded = true)), gridState, onLoadMore, onOpen, onAuthor, bottomPadding, extras)
            is StyleChipUiState.Error -> StylePageError(errorTitle, ui.message, onRetry)
        }
        if (onShowPending != null) {
            StyleNewPostsPill(page.pending.size, onShowPending, Modifier.align(Alignment.TopCenter).padding(top = 12.dp))
        }
    }
}

/** 칸 사이·여백 — 뼈대와 내용이 같은 자리(뼈대 → 사진으로 바뀔 때 흔들리지 않게). */
private val GridSide = 12.dp
private val GridGapH = 10.dp
private val GridGapV = 18.dp
private const val KEY_TOP = "top"

/**
 * 내용 — 2열 지그재그. 맨 앞 [KEY_TOP] 은 1dp 자리 표시(맨 위인지 알려 주고, 맨 위일 때 새 글이 그 아래에 보이게 넣히는 닻).
 *   카드는 들어올 때 0.2초 나타나고(새 글), 사진도 0.2초 부드럽게 나타난다.
 */
@Composable
fun StyleCardGrid(
    ui: StyleChipUiState.Content,
    gridState: LazyStaggeredGridState,
    onLoadMore: () -> Unit,
    onOpen: (Long) -> Unit,
    onAuthor: ((Long) -> Unit)?,
    bottomPadding: Dp,
    extras: StyleGridExtras? = null,
) {
    // ★ 12-08 글 사이에 카드를 끼운 칸 목록(열쇠 고정 — 이어 받기·당겨서 새로 고침에도 한 번만).
    val entries = androidx.compose.runtime.remember(ui.items, extras?.gift != null, extras?.firstPostAmount, extras?.eventCards) {
        com.muyeon.app.ui.gift.GiftRules.entries(
            ui.items, event = extras?.gift != null, firstPostAmount = extras?.firstPostAmount, eventCards = extras?.eventCards.orEmpty(),
        )
    }
    StaggeredLoadMoreEffect(gridState, canLoad = ui.cursor.canAutoLoad && !ui.loadingMore, onLoadMore = onLoadMore)
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = GridSide, end = GridSide, bottom = bottomPadding),
        horizontalArrangement = Arrangement.spacedBy(GridGapH),
        verticalItemSpacing = GridGapV,
    ) {
        item(key = KEY_TOP, span = StaggeredGridItemSpan.FullLine) { Spacer(Modifier.fillMaxWidth().height(1.dp)) }
        items(entries, key = { it.key }, contentType = { it::class }) { entry ->
            val anim = Modifier.animateItem(
                fadeInSpec = tween(PHOTO_FADE_MS),
                placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                fadeOutSpec = tween(PHOTO_FADE_MS),
            )
            when (entry) {
                is com.muyeon.app.ui.gift.StyleGridEntry.Post -> StyleCardView(
                    entry.card, onClick = { onOpen(entry.card.id) }, onAuthor = onAuthor, fadeIn = true, modifier = anim,
                )
                com.muyeon.app.ui.gift.StyleGridEntry.GiftEvent -> extras?.gift?.let { g ->
                    com.muyeon.app.ui.gift.GiftEventCard(g, onClick = extras.onGift, modifier = anim)
                }
                is com.muyeon.app.ui.gift.StyleGridEntry.FirstPost -> com.muyeon.app.ui.gift.FirstPostRewardCard(
                    entry.amount, onClick = { extras?.onFirstPost?.invoke() }, modifier = anim,
                )
                is com.muyeon.app.ui.gift.StyleGridEntry.EventCard -> StyleEventCard(
                    entry.card, onClick = { extras?.onEventCard?.invoke(entry.card) }, modifier = anim,
                )
            }
        }
        item(key = "footer", span = StaggeredGridItemSpan.FullLine) {
            CursorListFooter(
                loading = ui.loadingMore,
                error = ui.moreError,
                hasMore = ui.cursor.needsTap || ui.moreError != null,
                onLoadMore = onLoadMore,
                modifier = Modifier.padding(bottom = Dimensions.spacingL),
            )
        }
    }
}

/** 뼈대 높이 섞기(폭/높이) — 영상처럼 2열 지그재그가 보이게. */
private val SkeletonRatios = listOf(0.75f, 1f, 0.8f, 0.75f, 1f, 0.8f, 0.75f, 0.8f)

/** 로딩 — 둥근 회색 사진 자리 + 회색 줄 2개(작성자·글). 스크롤은 막는다. */
@Composable
fun StyleSkeletonGrid(bottomPadding: Dp) {
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        userScrollEnabled = false,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = GridSide, end = GridSide, bottom = bottomPadding),
        horizontalArrangement = Arrangement.spacedBy(GridGapH),
        verticalItemSpacing = GridGapV,
    ) {
        item(key = KEY_TOP, span = StaggeredGridItemSpan.FullLine) { Spacer(Modifier.fillMaxWidth().height(1.dp)) }
        items(SkeletonRatios.size) { i -> SkeletonCard(SkeletonRatios[i]) }
    }
}

@Composable
private fun SkeletonCard(ratio: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(14.dp)).background(AppColors.ImagePlaceholder))
        Box(Modifier.padding(horizontal = 2.dp).fillMaxWidth(0.55f).height(12.dp).clip(RoundedCornerShape(4.dp)).background(AppColors.Placeholder))
        Box(Modifier.padding(horizontal = 2.dp).fillMaxWidth(0.85f).height(12.dp).clip(RoundedCornerShape(4.dp)).background(AppColors.Placeholder))
    }
}

/** 빈 화면 — 당겨서 새로 고칠 수 있게 스크롤되는 칸 안에. */
@Composable
fun StylePageEmpty(t: StylePageEmptyText) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        EmptyView(title = t.title, content = t.sub, buttonText = t.button, onButton = t.onButton)
    }
}

/** 오류 — [다시 시도]. */
@Composable
fun StylePageError(title: String, message: String?, onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        EmptyView(title = title, content = message, buttonText = stringResource(R.string.common_retry), onButton = onRetry)
    }
}

/** "새 스타일 N개 ↑" — 아래로 내려가 있는 동안 온 새 글. 누르면 맨 위로 올라가며 넣는다. 0개면 숨김. */
@Composable
fun StyleNewPostsPill(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = count > 0, modifier = modifier,
        enter = fadeIn(tween(150)) + slideInVertically(tween(200)) { -it / 2 },
        exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 2 },
    ) {
        val a11y = stringResource(R.string.style_new_posts_a11y, count)
        Row(
            Modifier.shadow(4.dp, CircleShape).clip(CircleShape).background(AppColors.TextHead)
                .clickable(onClick = onClick).semantics { contentDescription = a11y }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(stringResource(R.string.style_new_posts, count), style = AppTypography.Sub13SemiBold, color = AppColors.Surface, maxLines = 1)
            // 기존 꺾쇠 벡터를 위로 돌려 ↑ 로 쓴다
            Icon(painterResource(R.drawable.ic_web_arrow), null, tint = AppColors.Surface, modifier = Modifier.size(14.dp).rotate(180f))
        }
    }
}

