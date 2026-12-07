package com.muyeon.app.ui.shop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.CursorListFooter
import com.muyeon.app.ui.components.CursorLoadMoreEffect
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.shop.ShopProductCard

private val GridSide = 16.dp
private val GridGapH = 10.dp
private val GridGapV = 24.dp

/**
 * ★ 2026-12-06 상품 카드 — 정사각 사진(오른쪽 아래 북마크) · 브랜드 · 이름 2줄 · 할인율(빨강)+가격(굵게) · 관심 n.
 *   [compact] 는 3열(카테고리 인기 상품 · 브랜드 홈) — 이름 1줄, 관심 줄 없음.
 */
@Composable
fun ShopProductCard(
    card: ShopProductCard,
    onOpen: () -> Unit,
    onScrap: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    /** ★ 2026-12-07 찜/관심 화면은 관심 수를 모른다(/me/scraps 요약에 없음) — 그 줄을 뺀다. */
    showScrapCount: Boolean = !compact,
) {
    Column(modifier.fillMaxWidth().clickable(onClick = onOpen).testTag("shop.card.${card.id}"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(6.dp)).background(AppColors.ImagePlaceholder)) {
            // 회색 자리표시 → 0.3초 동안 사진이 서서히(영상 36~40초).
            RemoteImage(card.thumbnailUrl, Modifier.fillMaxSize(), thumbnail = true, crossfadeMillis = 300, contentDescription = card.name)
            if (card.soldOut) {
                Box(Modifier.fillMaxSize().background(AppColors.Surface.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.shop_sold_out), style = AppTypography.Sub13SemiBold, color = AppColors.TextHead)
                }
            }
            ShopBookmark(card.scrapped, onScrap, Modifier.align(Alignment.BottomEnd), size = if (compact) 18.dp else 22.dp, touch = if (compact) 32.dp else 40.dp)
        }
        Column(Modifier.padding(top = 6.dp, end = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            TextEllipsis(card.brand.name, AppTypography.Caption12.copy(fontWeight = FontWeight.Bold), AppColors.TextHead)
            TextEllipsis(card.name, AppTypography.Caption12.copy(fontWeight = FontWeight.Normal), AppColors.TextBody, maxLines = if (compact) 1 else 2)
            ShopPriceLine(card.price, card.salePrice, card.discountRate, Modifier.padding(top = 2.dp))
            if (showScrapCount) Text(shopScrapCount(card.scrapCount), style = AppTypography.Caption12.copy(fontWeight = FontWeight.Normal), color = AppColors.TextHint, maxLines = 1)
        }
    }
}

/** 상품 격자 내용 — 당겨서 새로 고침 · 끝에서 다음 페이지 · 목록 끝 [다시 시도]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopProductGrid(
    page: ShopProductPage,
    state: LazyGridState,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpen: (ShopProductCard) -> Unit,
    onScrap: (ShopProductCard) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 2,
    bottomPadding: Dp = 24.dp,
    header: (LazyGridScope.() -> Unit)? = null,
) {
    CursorLoadMoreEffect(state, page.canLoadMore, onLoadMore = onLoadMore)
    PullToRefreshBox(isRefreshing = page.refreshing, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = state,
            modifier = Modifier.fillMaxSize().testTag("shop.grid"),
            contentPadding = PaddingValues(start = GridSide, end = GridSide, top = 12.dp, bottom = bottomPadding),
            horizontalArrangement = Arrangement.spacedBy(if (columns == 3) 6.dp else GridGapH),
            verticalArrangement = Arrangement.spacedBy(if (columns == 3) 16.dp else GridGapV),
        ) {
            header?.invoke(this)
            items(page.items, key = { it.id }) { c ->
                ShopProductCard(c, onOpen = { onOpen(c) }, onScrap = { onScrap(c) }, compact = columns == 3)
            }
            item(span = { GridItemSpan(maxLineSpan) }, key = "footer") {
                CursorListFooter(loading = page.loadingMore, error = page.moreError, hasMore = page.cursor.needsTap || page.moreError != null, onLoadMore = onLoadMore)
            }
        }
    }
}

/** 처음 받는 중 — 같은 자리 회색 카드(스크롤 막음). */
@Composable
fun ShopProductGridSkeleton(modifier: Modifier = Modifier, columns: Int = 2) {
    val label = stringResource(R.string.common_loading)
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        userScrollEnabled = false,
        modifier = modifier.fillMaxSize().semantics { contentDescription = label }.testTag("shop.grid.loading"),
        contentPadding = PaddingValues(start = GridSide, end = GridSide, top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(GridGapH),
        verticalArrangement = Arrangement.spacedBy(GridGapV),
    ) {
        items(columns * 3) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(6.dp)).background(AppColors.ImagePlaceholder))
                ShopBar(48.dp)
                ShopBar(110.dp)
                ShopBar(70.dp)
            }
        }
    }
}

/**
 * 한 칸의 4상태 — 받는 중(뼈대) · 내용(격자) · 빈 화면 · 오류(다시 시도). 상태마다 다른 컴포저블.
 */
@Composable
fun ShopProductGridPage(
    page: ShopProductPage,
    state: LazyGridState,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onOpen: (ShopProductCard) -> Unit,
    onScrap: (ShopProductCard) -> Unit,
    emptyTitle: String,
    modifier: Modifier = Modifier,
    emptyButton: String? = null,
    onEmptyButton: (() -> Unit)? = null,
    columns: Int = 2,
    bottomPadding: Dp = 24.dp,
    header: (LazyGridScope.() -> Unit)? = null,
) {
    when (val ui = page.ui) {
        ShopUiState.Loading -> ShopProductGridSkeleton(modifier, columns)
        is ShopUiState.Content -> ShopProductGrid(page, state, onRefresh, onLoadMore, onOpen, onScrap, modifier, columns, bottomPadding, header)
        ShopUiState.Empty -> ShopEmpty(emptyTitle, modifier.testTag("shop.empty"), emptyButton, onEmptyButton)
        is ShopUiState.Error -> ShopError(ui.message, onRetry, modifier)
    }
}

/** 조건(필터·정렬·체크)이 바뀌면 목록을 맨 위로 — 처음 그릴 때와 상세에서 돌아올 때는 그대로 둔다. */
@Composable
internal fun ScrollTopOnChange(key: Any, state: androidx.compose.foundation.lazy.grid.LazyGridState) {
    var last by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(key.hashCode()) }
    androidx.compose.runtime.LaunchedEffect(key) {
        if (key.hashCode() != last) {
            last = key.hashCode()
            state.scrollToItem(0)
        }
    }
}
