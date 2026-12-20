package com.muyeon.app.ui.style

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.CursorListFooter
import com.muyeon.app.ui.components.CursorLoadMoreEffect
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.style.components.PHOTO_FADE_MS
import com.muyeon.app.ui.style.components.styleThumb
import com.muyeon.app.ui.style.feed.displayLabel
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.style.StyleCategory
import com.muyeon.domain.model.style.StyleUserProduct
import com.muyeon.domain.model.style.formatStylePrice
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import com.muyeon.app.ui.style.components.StyleSponsoredLabel

/*
 * ★ 2026-12-05 상대 스타일 페이지 [태그 상품] — KREAM [태그 상품] 화면 모양.
 *   알약 칩 줄(전체 + 종류) · 칩마다 따로 된 페이지(HorizontalPager) · 2열 정사각 칸 · 오른쪽 아래 착용샷 미리보기 칸 ·
 *   길게 누르면 미리보기 카드(StyleProductPreviewLayer).
 */

/** 칩 줄 높이(칩 36 + 위아래 10) — 안 보일 때도 이 자리를 지킨다. */
private val ChipRowHeight = 56.dp
private val ChipHeight = 36.dp
private val ChipShape = RoundedCornerShape(50)
private val GridSide = 16.dp
private val GridGap = 10.dp
private val GridRowGap = 20.dp
private val CellShape = RoundedCornerShape(12.dp)
/** KREAM 칸 바탕 #F4F4F4. */
private val CellBg = Color(0xFFF4F4F4)
/** 상품 사진 안쪽 여백(칸 폭의 약 12%). */
private const val CELL_INSET_RATIO = 0.12f
private val WearSize = 36.dp
private val WearShape = RoundedCornerShape(8.dp)
/** 길게 누르기 시작 시간(영상 0.4초). */
private const val LONG_PRESS_MS = 400L

/** 길게 누르기로 연 미리보기 — [from] 은 눌린 칸(정사각 사진 칸)의 창 기준 자리. */
data class StyleProductPreview(val item: StyleUserProduct, val from: Rect)

/**
 * 알약 칩 줄 — 고른 칩 검정 바탕 흰 글자, 나머지 흰 바탕 회색 테두리 1 검정 글자. 글자 15, 칩 사이 8, 좌우 여백 16.
 *   [visible] 이 false 면 자리(높이)만 잡고 안 보이고 눌리지도 않는다. 아래 1 구분선은 늘 보인다.
 */
@Composable
fun StyleProductChipRow(
    categories: List<StyleCategory>,
    selected: String,
    visible: Boolean,
    onSelect: (String) -> Unit,
) {
    val rowState = rememberLazyListState()
    val keys = listOf(StyleUserProducts.ALL) + categories.map { it.code }
    LaunchedEffect(selected, categories) {
        val idx = keys.indexOf(selected)
        if (idx < 0) return@LaunchedEffect
        val info = rowState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == idx }
        val fullyVisible = item != null && item.offset >= info.viewportStartOffset && item.offset + item.size <= info.viewportEndOffset
        if (!fullyVisible) rowState.animateScrollToItem(idx)
    }
    Column(Modifier.fillMaxWidth()) {
        LazyRow(
            state = rowState,
            userScrollEnabled = visible,
            contentPadding = PaddingValues(horizontal = GridSide),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().height(ChipRowHeight).fadeAlpha(if (visible) 1f else 0f),
        ) {
            itemsIndexed(keys, key = { _, k -> k }) { i, k ->
                val on = k == selected
                val label = if (i == 0) stringResource(R.string.common_all) else categories[i - 1].displayLabel()
                Box(
                    Modifier.height(ChipHeight).clip(ChipShape)
                        .background(if (on) AppColors.ChipSelectedBg else AppColors.Surface)
                        .then(if (on) Modifier else Modifier.border(1.dp, AppColors.ChipBorder, ChipShape))
                        .clickable(enabled = visible) { onSelect(k) }
                        .padding(horizontal = 14.dp)
                        .testTag("style.user.chip.$k"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label, style = AppTypography.Body15.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (on) Color.White else AppColors.TextHead, maxLines = 1,
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(AppColors.Divider))
    }
}

/**
 * 칩 페이지들 — 칩 누르기와 좌우 밀기 둘 다 이동, 칩 표시와 페이지 위치를 늘 같게.
 *   페이지 key = 칩 key 라 페이지마다 목록 스크롤 자리를 따로 기억한다.
 */
@Composable
fun StyleProductPager(
    products: StyleUserProducts,
    onSelect: (String) -> Unit,
    content: @Composable (key: String) -> Unit,
) {
    val keys = products.keys
    val latestKeys by rememberUpdatedState(keys)
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(initialPage = keys.indexOf(products.selected).coerceAtLeast(0)) { latestKeys.size }
    // 페이지 → 고른 칩
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.collect { i -> latestKeys.getOrNull(i)?.let(onSelect) }
    }
    // 칩 목록·고른 칩이 바뀌면(칩 누르기·종류가 새로 옴) 그 페이지로
    LaunchedEffect(keys, products.selected) {
        val i = keys.indexOf(products.selected)
        if (i >= 0 && i != pager.currentPage && i != pager.targetPage) pager.animateScrollToPage(i)
    }
    Column(Modifier.fillMaxSize()) {
        StyleProductChipRow(
            categories = products.categories,
            selected = keys.getOrNull(pager.currentPage) ?: products.selected,
            visible = products.chipsVisible,
            onSelect = { k ->
                val i = keys.indexOf(k)
                if (i >= 0) {
                    onSelect(k)
                    scope.launch { pager.animateScrollToPage(i) }
                }
            },
        )
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { latestKeys.getOrNull(it) ?: it }) { i ->
            val k = keys.getOrNull(i) ?: return@HorizontalPager
            content(k)
        }
    }
}

/** 칩 한 장 — 상태(뼈대 · 내용 · 빈 화면 · 오류) 하나만 그린다. 처음 보이면 첫 쪽을 받는다. */
@Composable
fun StyleProductPageView(
    key: String,
    page: StyleProductPage,
    onEnsure: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenProduct: (StyleUserProduct) -> Unit,
    onOpenPost: (Long) -> Unit,
    onPreview: (StyleProductPreview) -> Unit,
) {
    LaunchedEffect(key) { onEnsure() }
    when (val ui = page.ui) {
        StyleProductUiState.Loading -> ProductSkeletonGrid()
        is StyleProductUiState.Content -> ProductGrid(ui, onLoadMore, onOpenProduct, onOpenPost, onPreview)
        StyleProductUiState.Empty -> Scrollable {
            EmptyView(
                title = stringResource(
                    if (key == StyleUserProducts.ALL) R.string.style_user_products_empty else R.string.style_user_products_category_empty,
                ),
            )
        }
        is StyleProductUiState.Error -> Scrollable {
            EmptyView(
                title = stringResource(R.string.common_list_failed), content = ui.message,
                buttonText = stringResource(R.string.common_retry), onButton = onRetry,
            )
        }
    }
}

/** 빈 화면·오류도 당겨서 새로 고칠 수 있게 스크롤되는 칸 안에. */
@Composable
private fun Scrollable(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { content() }
}

@Composable
private fun ProductGrid(
    ui: StyleProductUiState.Content,
    onLoadMore: () -> Unit,
    onOpenProduct: (StyleUserProduct) -> Unit,
    onOpenPost: (Long) -> Unit,
    onPreview: (StyleProductPreview) -> Unit,
) {
    val grid = rememberLazyGridState()
    CursorLoadMoreEffect(grid, canLoad = ui.cursor.canAutoLoad && !ui.loadingMore, onLoadMore = onLoadMore)
    // 길게 누르기 0.4초(영상 값) — 칸 안에서만 바꾼다.
    val base = LocalViewConfiguration.current
    val config = remember(base) {
        object : ViewConfiguration by base {
            override val longPressTimeoutMillis: Long get() = LONG_PRESS_MS
        }
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = grid,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = GridSide, end = GridSide, top = GridSide, bottom = Dimensions.spacing3XL),
        horizontalArrangement = Arrangement.spacedBy(GridGap),
        verticalArrangement = Arrangement.spacedBy(GridRowGap),
    ) {
        items(ui.items, key = { "t${it.tagId}" }) { item ->
            CompositionLocalProvider(LocalViewConfiguration provides config) {
                ProductCell(
                    item,
                    onClick = { onOpenProduct(item) },
                    onOpenPost = { onOpenPost(item.postId) },
                    onPreview = onPreview,
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(PHOTO_FADE_MS),
                        placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        fadeOutSpec = tween(PHOTO_FADE_MS),
                    ),
                )
            }
        }
        item(key = "footer", span = { GridItemSpan(maxLineSpan) }) {
            CursorListFooter(
                loading = ui.loadingMore,
                error = ui.moreError,
                hasMore = ui.cursor.needsTap || ui.moreError != null,
                onLoadMore = onLoadMore,
            )
        }
    }
}

/**
 * 상품 칸 — 정사각 연회색 칸(모서리 12)에 상품 사진 맞춤(상품 사진 → 브랜드 로고 → 회색 + 태그 아이콘),
 *   오른쪽 아래 착용샷 미리보기 36. 아래 글 세 줄 자리 고정: 브랜드(12 회색 1줄) · 이름(14, 2줄) · 가격(14 굵게).
 *   누르기 = 상품(앱 안 브라우저) · 길게 누르기 = 미리보기 카드.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProductCell(
    item: StyleUserProduct,
    onClick: () -> Unit,
    onOpenPost: () -> Unit,
    onPreview: (StyleProductPreview) -> Unit,
    modifier: Modifier = Modifier,
) {
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val preview = {
        coords[0]?.takeIf { it.isAttached }?.let { onPreview(StyleProductPreview(item, it.boundsInWindow())) }
    }
    val previewLabel = stringResource(R.string.style_preview_a11y)
    Column(
        modifier.combinedClickable(
            onClick = onClick, onLongClick = { preview() }, onLongClickLabel = previewLabel, hapticFeedbackEnabled = true,
        ),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(CellShape).background(CellBg)
                .onGloballyPositioned { coords[0] = it },
        ) {
            val thumb = item.productImage ?: item.brandLogo
            if (thumb != null) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    RemoteImage(
                        styleThumb(thumb), Modifier.fillMaxSize().padding(maxWidth * CELL_INSET_RATIO),
                        contentScale = ContentScale.Fit, crossfadeMillis = PHOTO_FADE_MS,
                    )
                }
            } else {
                Icon(Icons.Filled.LocalOffer, null, tint = AppColors.TextHint, modifier = Modifier.align(Alignment.Center).size(28.dp))
            }
            val wear = item.previewImage
            if (wear != null) {
                val openLabel = stringResource(R.string.style_user_open_post)
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(8.dp).size(WearSize)
                        .shadow(2.dp, WearShape).clip(WearShape).background(AppColors.ImagePlaceholder)
                        .border(1.5.dp, Color.White, WearShape)
                        .combinedClickable(
                            onClick = onOpenPost, onClickLabel = openLabel,
                            onLongClick = { preview() }, onLongClickLabel = previewLabel, hapticFeedbackEnabled = true,
                        ),
                ) { RemoteImage(styleThumb(wear), Modifier.fillMaxSize()) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                item.brand.orEmpty(), style = AppTypography.Caption12.copy(fontWeight = FontWeight.Normal), color = AppColors.TextSub,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
            )
            if (item.sponsored) {
                Spacer(Modifier.width(6.dp))
                StyleSponsoredLabel() // ★ 12-05 제휴 링크
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            item.name ?: domainOf(item.url), style = AppTypography.Body14, color = AppColors.TextHead,
            minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            item.price?.let { stringResource(R.string.style_price_format, formatStylePrice(it)) } ?: " ",
            style = AppTypography.Body14.copy(fontWeight = FontWeight.Bold), color = AppColors.TextHead, maxLines = 1,
        )
    }
}

/** 로딩 — 2열 정사각 회색 칸 + 회색 줄 2개. 스크롤은 막는다. */
@Composable
private fun ProductSkeletonGrid() {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        userScrollEnabled = false,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = GridSide, end = GridSide, top = GridSide),
        horizontalArrangement = Arrangement.spacedBy(GridGap),
        verticalArrangement = Arrangement.spacedBy(GridRowGap),
    ) {
        items(6) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(CellShape).background(AppColors.ImagePlaceholder))
                Box(Modifier.fillMaxWidth(0.4f).height(12.dp).clip(RoundedCornerShape(4.dp)).background(AppColors.Placeholder))
                Box(Modifier.fillMaxWidth(0.85f).height(14.dp).clip(RoundedCornerShape(4.dp)).background(AppColors.Placeholder))
                Box(Modifier.fillMaxWidth(0.5f).height(14.dp).clip(RoundedCornerShape(4.dp)).background(AppColors.Placeholder))
            }
        }
    }
}
